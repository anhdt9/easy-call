package com.easycall

import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.CancellationSignal
import android.os.Process
import android.os.SystemClock
import android.provider.CallLog
import android.provider.ContactsContract
import android.util.Log
import com.easycall.data.BlockRule
import com.easycall.data.CallDay
import com.easycall.data.CallKind
import com.easycall.data.ContactBook
import com.easycall.data.ContactItem
import com.easycall.data.ContactItem.Person
import com.easycall.data.HelpCalls
import com.easycall.data.LoggedCall
import com.easycall.data.OftenCalled
import com.easycall.data.Sim
import com.easycall.data.StoredNumber
import com.easycall.data.StoredPerson
import com.easycall.data.StrangerCalls
import com.easycall.data.TypedNumber
import com.easycall.data.addPerson
import com.easycall.data.buildContactBook
import com.easycall.data.changePerson
import com.easycall.data.displayNumber
import com.easycall.data.groupByDay
import com.easycall.data.mayBeCallingBack
import com.easycall.data.mayBeInContacts
import com.easycall.data.readCallLog
import com.easycall.data.readCalledLately
import com.easycall.data.readContacts
import com.easycall.data.readPerson
import com.easycall.data.readSims
import com.easycall.data.readTalks
import com.easycall.data.removeCalls
import com.easycall.data.removePerson
import com.easycall.data.ruleAgainst
import com.easycall.data.saveContact
import com.easycall.data.withoutStarts
import com.easycall.ui.readJpeg
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The calls of the page with all of them, and only the missed ones. */
data class History(val all: List<CallDay>, val missed: List<CallDay>)

/** Something the app reads from the phone, as far as it has got with it. */
sealed interface Part<out T> {
    data object Loading : Part<Nothing>

    /** The user has not allowed it. */
    data object NotAllowed : Part<Nothing>

    /** The phone does not hand it out at the moment. The app keeps trying. */
    data object Failed : Part<Nothing>

    data class Ready<T>(val value: T) : Part<T>
}

val <T> Part<T>.value: T? get() = (this as? Part.Ready)?.value

/**
 * Everything the screen shows, loaded once and then kept current for as long as the process lives.
 * With [ReadyService] running that is always, so opening the app finds its lists ready. Each list is
 * loaded on its own: one that is missing does not keep the others off the screen.
 */
class HomeData(private val app: EasyCallApp) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val resolver = app.contentResolver
    val settings = app.settings
    private val helpCalls = HelpCalls(app)
    private val strangerCalls = StrangerCalls(app)
    private val oftenCalled = OftenCalled(app)
    private val missedCalls = MissedCalls(app)
    private val saving = Mutex()
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val mayReadContacts = MutableStateFlow(app.may(READ_CONTACTS))
    private val mayReadCalls = MutableStateFlow(app.may(READ_CALL_LOG))

    private var lastRead: Pair<List<StoredNumber>, ContactBook>? = null

    /** Everybody in the contacts. */
    private val book: StateFlow<Part<ContactBook>> =
        keepCurrent(ContactsContract.AUTHORITY_URI, mayReadContacts, read = ::readBook).stateIn(scope, SharingStarted.Eagerly, Part.Loading)

    /** Mostly nothing has changed, as each time the app is opened. Then nobody has to be sorted again. */
    private fun readBook(): ContactBook {
        val stored = readContacts(resolver)
        lastRead?.let { (before, book) -> if (stored == before) return book }
        return buildContactBook(stored, ::displayNumber).also { lastRead = stored to it }
    }

    private val _sims = MutableStateFlow<List<Sim>?>(null)

    /** The SIMs in the phone right now. Null when the app cannot tell. Read together with the calls, and each time the app is opened. */
    val sims: StateFlow<List<Sim>?> = _sims.asStateFlow()

    /** The first card leaves out who calls from a number that begins like this. */
    private val hiddenStarts: Flow<List<String>> = with(settings) {
        combine(showBlocked, showBlockedStarts, blockRules, blockedStarts) { _, _, _, _ -> startsToHide() }.distinctUntilChanged()
    }

    private fun startsToHide(): List<String> = with(settings) {
        val areBlocked = BlockRule.Starts in blockRules.value
        if (areBlocked && !(showBlocked.value && showBlockedStarts.value)) blockedStarts.value else emptyList()
    }

    // Many more than are shown: several calls can share a row, and changing the setting needs no new query.
    private val log =
        keepCurrent(CallLog.Calls.CONTENT_URI, mayReadCalls, merge(settings.showBlocked.drop(1), hiddenStarts.drop(1))) {
            _sims.value = readSims(app)
            readCallLog(resolver, limit = 200, settings.showBlocked.value, startsToHide(), app.packageName)
        }.stateIn(scope, SharingStarted.Eagerly, Part.Loading)

    /** The people this phone talks with most. Nobody, as long as that cannot be known. */
    val often: StateFlow<Part<List<Person>>> =
        combine(oftenCalled.order, book, log) { order, book, log ->
            when {
                book is Part.Ready && order != null -> Part.Ready(oftenCalled.inPlaces(order, book.value))
                book is Part.Loading || log is Part.Loading -> Part.Loading
                book is Part.Ready && log is Part.Ready -> Part.Loading // About to be counted for the first time.
                else -> Part.Ready(emptyList())
            }
        }.stateIn(scope, SharingStarted.Eagerly, Part.Loading)

    val contacts: StateFlow<Part<List<ContactItem>>> =
        book.map { it.map(ContactBook::items) }.stateIn(scope, SharingStarted.Eagerly, Part.Loading)

    /** Waits for the contacts, so a number never turns into a name on screen. Does without when they cannot be read. */
    val recents: StateFlow<Part<List<CallDay>>> = run {
        val wanted = combine(settings.recentCount, hiddenStarts) { count, starts -> count to starts }
        combine(log, sims, book, wanted, app.clockChanges()) { log, sims, book, (count, starts), _ ->
            if (log is Part.Ready && book is Part.Loading) return@combine Part.Loading
            val contacts = book.value ?: ContactBook(emptyList())
            val hidden = if (book is Part.Ready) starts else emptyList() // Otherwise nobody can tell who is a stranger.
            log.map { groupByDay(it.withoutStarts(hidden, contacts), count, sims.orEmpty(), contacts, ::displayNumber) }
        }.stateIn(scope, SharingStarted.Eagerly, Part.Loading)
    }

    /** Every call the phone remembers, each on its own. Only read while somebody looks; begins with the newest ones. */
    fun history(): Flow<Part<History>> {
        val all = keepCurrent(CallLog.Calls.CONTENT_URI, mayReadCalls, merge(settings.showBlocked.drop(1), hiddenStarts.drop(1))) {
            readCallLog(resolver, limit = 5_000, settings.showBlocked.value, startsToHide(), app.packageName)
        }.onStart { emit(log.value) }
        return combine(all, sims, book, app.clockChanges()) { all, sims, book, _ ->
            val contacts = book.value ?: ContactBook(emptyList())
            all.map {
                val calls = if (book is Part.Ready) it.withoutStarts(startsToHide(), contacts) else it
                fun days(calls: List<LoggedCall>) =
                    groupByDay(calls, rows = calls.size, sims.orEmpty(), contacts, ::displayNumber, each = true)
                History(days(calls), days(calls.filter { call -> call.kind == CallKind.Missed }))
            }
        }.flowOn(Dispatchers.Default)
    }

    /** Who in the contacts has that number. Waits for these if the app has only just been started, by that very call. */
    suspend fun contactWith(number: String): ContactItem.Person? =
        withTimeoutOrNull(5_000) { book.first { it !is Part.Loading } }?.value?.personWith(number)

    /** Whether the lists are on the screen. */
    val isSeen = MutableStateFlow(false)

    val photos = FamilyPhotos(app)
    private val photoChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    init {
        scope.launch { app.pictures.prepare() }
        scope.launch {
            recents.first { it !is Part.Loading }
            contacts.first { it !is Part.Loading }
            often.first { it !is Part.Loading }
            Log.i("EasyCall", "Lists ready ${SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()} ms after process start")
            val called = recents.value.value.orEmpty().flatMap { it.calls }.map { it.portrait }
            val people = often.value.value.orEmpty() + contacts.value.value.orEmpty().filterIsInstance<Person>().take(20)
            app.pictures.prepare(called + people.map { it.portrait })
        }
        scope.launch(Dispatchers.IO) {
            combine(book, photoChanges.onStart { emit(Unit) }) { book, _ -> book }.collect {
                // While they load, the pictures drawn before are still the best there is.
                if (it !is Part.Loading) photos.draw(it.value)
            }
        }
        scope.launch(Dispatchers.IO) {
            combine(log, book, hiddenStarts, isSeen) { log, book, starts, isSeen ->
                if (log !is Part.Ready || book is Part.Loading) return@combine
                val contacts = book.value ?: ContactBook(emptyList())
                missedCalls.update(log.value.withoutStarts(if (book is Part.Ready) starts else emptyList(), contacts), contacts, isSeen)
            }.collect()
        }
        scope.launch {
            if (oftenCalled.isCounted) delay(5_000) // Not urgent then. Opening the app comes first.
            keepCurrent(CallLog.Calls.CONTENT_URI, mayReadCalls, merge(book, app.clockChanges(), isSeen)) {
                val contacts = book.value.value
                // Nobody gets another place while the user looks: the finger may already be on its way there.
                val mayChange = !isSeen.value || !oftenCalled.isCounted
                if (contacts != null && mayChange) oftenCalled.update(contacts) { readTalks(resolver) }
            }.collect()
        }
        scope.launch(Dispatchers.IO) {
            combine(settings.blockRules, settings.secondCallRings, app.clockChanges()) { rules, secondCallRings, _ ->
                BlockRule.Strangers in rules && secondCallRings
            }.collect { isUsed ->
                if (isUsed) strangerCalls.forgetBefore(System.currentTimeMillis()) else strangerCalls.forgetAll()
            }
        }
    }

    /** After a [FamilyWidget] has been added, or got a new size or another person. */
    fun redrawPhotos() {
        photoChanges.tryEmit(Unit)
    }

    /**
     * Whether the user does not want the call that came in [at] that time; [number] is null when the
     * caller hides it. Not for the main thread: it looks into the phone's contacts and call log, but only
     * if there is a rule against the number at all. [stop] ends that.
     */
    fun isUnwanted(number: String?, at: Long, stop: CancellationSignal): Boolean {
        val rule = ruleAgainst(number, settings.blockRules.value, settings.blockedStarts.value) ?: return false
        if (helpCalls.mayCallBack() || (number != null && isKnown(number, stop))) return false
        if (rule == BlockRule.Strangers && number != null && settings.secondCallRings.value) {
            return !strangerCalls.isRepeated(number, at)
        }
        return true
    }

    /** Somebody in the contacts, or whom this phone has called: a taxi, say, that now calls back. When in doubt, yes. */
    private fun isKnown(number: String, stop: CancellationSignal): Boolean {
        if (!app.may(READ_CONTACTS) || !app.may(READ_CALL_LOG)) return true
        if (book.value.value?.contains(number) == true || mayBeInContacts(resolver, number, stop)) return true
        val now = System.currentTimeMillis()
        return mayBeCallingBack(number, readCalledLately(resolver, now, stop), now)
    }

    /**
     * Puts a number into the phone's contacts, under a name that is the number again. From then on it
     * is not blocked any more. False when that did not work.
     */
    suspend fun save(number: String): Boolean = change { saveContact(resolver, displayNumber(number)) }

    /** Whoever has this number by now, or null. */
    fun personWith(number: String): Person? = book.value.value?.personWith(number)

    /** Everything that can be changed about somebody. Null when they are gone, or cannot be read. */
    suspend fun read(person: Person): StoredPerson? = withContext(Dispatchers.IO) {
        runCatching { readPerson(resolver, person) }.onFailure { Log.w("EasyCall", "Could not read a contact", it) }.getOrNull()
    }

    /** Changes the [person], or adds somebody when that is null. [photo] is a picture to be read, or null for no new one. */
    suspend fun save(person: StoredPerson?, name: String, numbers: List<TypedNumber>, photo: Uri?): Boolean = change {
        val jpeg = photo?.let { resolver.readJpeg(it) ?: throw IOException("Could not read the picture") }
        if (person == null) addPerson(resolver, name, numbers.map { it.text }, jpeg) else changePerson(resolver, person, name, numbers, jpeg)
    }

    suspend fun remove(person: StoredPerson): Boolean = change { removePerson(resolver, person) }

    suspend fun removeCalls(ids: Collection<Long>): Boolean = change { removeCalls(resolver, ids) }

    /** One at a time, so that a shaky double tap finds what the first tap has done. False when it did not work. */
    private suspend fun change(what: () -> Unit): Boolean = withContext(Dispatchers.IO) {
        try {
            saving.withLock { what() }
            true
        } catch (trouble: Exception) {
            Log.w("EasyCall", "Could not change the phone's lists", trouble)
            false
        }
    }

    /** Reads again in case something changed unnoticed, such as what the user allows, or a SIM that was slow to start. */
    fun refresh() {
        mayReadContacts.value = app.may(READ_CONTACTS)
        mayReadCalls.value = app.may(READ_CALL_LOG)
        if (!mayReadCalls.value) scope.launch { _sims.value = readSims(app) }
        refreshes.tryEmit(Unit)
    }

    /** Reads as soon as it is [allowed], and then after every change, at most four times a second while a sync is running. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> keepCurrent(
        uri: Uri,
        allowed: Flow<Boolean>,
        alsoAfter: Flow<*> = emptyFlow<Unit>(),
        read: () -> T,
    ): Flow<Part<T>> = allowed.distinctUntilChanged().flatMapLatest { isAllowed ->
        if (!isAllowed) return@flatMapLatest flowOf(Part.NotAllowed)
        var failures = 0
        var hasRead = false
        merge(resolver.changes(uri), refreshes, alsoAfter)
            .conflate()
            .transform<Any?, Part<T>> {
                emit(Part.Ready(read()))
                hasRead = true
                failures = 0
                delay(250)
            }
            .retryWhen { error, _ ->
                Log.w("EasyCall", "Could not read $uri, will try again", error)
                if (!hasRead) emit(Part.Failed) // Otherwise what has been read before is better than nothing.
                delay(minOf(60_000L, 2_000L shl minOf(failures++, 5)))
                true
            }
            .flowOn(Dispatchers.IO)
    }
}

private inline fun <T, R> Part<T>.map(change: (T) -> R): Part<R> = when (this) {
    is Part.Ready -> Part.Ready(change(value))
    Part.Loading -> Part.Loading
    Part.NotAllowed -> Part.NotAllowed
    Part.Failed -> Part.Failed
}

/** Emits once when it starts watching, then after each change. */
private fun ContentResolver.changes(uri: Uri): Flow<Unit> = callbackFlow {
    val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) {
            trySend(Unit)
        }
    }
    registerContentObserver(uri, true, observer)
    send(Unit)
    awaitClose { unregisterContentObserver(observer) }
}

/** Emits once, then at midnight and when the clock is changed: "Hôm nay" must not go stale. */
private fun Context.clockChanges(): Flow<Unit> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_DATE_CHANGED)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }
    registerReceiver(receiver, filter)
    send(Unit)
    awaitClose { unregisterReceiver(receiver) }
}
