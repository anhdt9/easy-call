package com.easycall

import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import android.provider.CallLog
import android.provider.ContactsContract
import android.util.Log
import com.easycall.data.BlockRule
import com.easycall.data.CallDay
import com.easycall.data.Caller
import com.easycall.data.ContactItem
import com.easycall.data.ContactItem.Person
import com.easycall.data.HelpCalls
import com.easycall.data.OftenCalled
import com.easycall.data.Sim
import com.easycall.data.StrangerCalls
import com.easycall.data.buildContactBook
import com.easycall.data.displayNumber
import com.easycall.data.groupByDay
import com.easycall.data.mayBeInContacts
import com.easycall.data.readCallLog
import com.easycall.data.readContacts
import com.easycall.data.readSims
import com.easycall.data.readTalks
import com.easycall.data.ruleAgainst
import com.easycall.data.saveContact
import com.easycall.data.wasCalledLately
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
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

/**
 * Everything the screen shows, loaded once and then kept current for as long as the process lives.
 * With [ReadyService] running that is always, so opening the app finds its lists ready.
 */
class HomeData(app: EasyCallApp) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val resolver = app.contentResolver
    val settings = app.settings
    val caller = Caller(app)
    private val helpCalls = HelpCalls(app)
    private val strangerCalls = StrangerCalls(app)
    private val oftenCalled = OftenCalled(app)
    private val saving = Mutex()
    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val book = keepCurrent(ContactsContract.AUTHORITY_URI) {
        buildContactBook(readContacts(resolver), ::displayNumber)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    // Many more than are shown: several calls can share a row, and changing the setting needs no new query.
    private val log = keepCurrent(CallLog.Calls.CONTENT_URI, settings.showBlocked.drop(1)) {
        readCallLog(resolver, limit = 200, settings.showBlocked.value) to readSims(app)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** The SIMs in the phone right now. Read together with the calls, and each time the app is opened. */
    val sims: StateFlow<List<Sim>> =
        log.map { it?.second.orEmpty() }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Null until loaded. */
    val contacts: StateFlow<List<ContactItem>?> =
        book.map { it?.items }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Null until loaded. Waits for the contacts, so a number never turns into a name on screen. */
    val recents: StateFlow<List<CallDay>?> =
        combine(log.filterNotNull(), book.filterNotNull(), settings.recentCount, app.clockChanges()) { (calls, sims), book, count, _ ->
            groupByDay(calls, count, sims, book, ::displayNumber)
        }.stateIn(scope, SharingStarted.Eagerly, null)

    /** The people this phone talks with most. Null until loaded, which takes longer only the very first time. */
    val often: StateFlow<List<Person>?> =
        combine(oftenCalled.order.filterNotNull(), book.filterNotNull(), oftenCalled::inPlaces)
            .stateIn(scope, SharingStarted.Eagerly, null)

    /** Whether the lists are on the screen. */
    val isSeen = MutableStateFlow(false)

    val photos = FamilyPhotos(app)
    private val photoChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    init {
        scope.launch {
            recents.first { it != null }
            often.first { it != null }
            Log.i("EasyCall", "Lists ready ${SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()} ms after process start")
        }
        scope.launch(Dispatchers.IO) {
            combine(book.filterNotNull(), photoChanges.onStart { emit(Unit) }) { book, _ -> book }.collect(photos::draw)
        }
        scope.launch {
            if (oftenCalled.isCounted) delay(5_000) // Not urgent then. Opening the app comes first.
            keepCurrent(CallLog.Calls.CONTENT_URI, merge(book, app.clockChanges(), isSeen)) {
                val contacts = book.value
                // Nobody gets another place while the user looks: the finger may already be on its way there.
                val mayChange = !isSeen.value || !oftenCalled.isCounted
                if (contacts != null && mayChange) oftenCalled.update(readTalks(resolver), contacts)
            }.collect()
        }
    }

    /** After a [FamilyWidget] has been added, or got a new size or another person. */
    fun redrawPhotos() {
        photoChanges.tryEmit(Unit)
    }

    /**
     * Whether the user does not want the call that came in [at] that time; [number] is null when the
     * caller hides it. Not for the main thread: it looks into the phone's contacts and call log.
     */
    fun isUnwanted(number: String?, at: Long): Boolean {
        if (helpCalls.mayCallBack()) return false
        val isKnown = number != null && isKnown(number)
        val rule = ruleAgainst(number, isKnown, settings.blockRules.value, settings.blockedStarts.value)
        if (rule == BlockRule.Strangers && number != null && settings.secondCallRings.value) {
            return !strangerCalls.isRepeated(number, at)
        }
        return rule != null
    }

    /** Somebody in the contacts, or whom this phone has called: a taxi, say, that now calls back. */
    private fun isKnown(number: String) =
        book.value?.contains(number) == true || mayBeInContacts(resolver, number) || wasCalledLately(resolver, number)

    /**
     * Puts a number into the phone's contacts, under a name that is the number again. From then on it
     * is not blocked any more. False when that did not work.
     */
    suspend fun save(number: String): Boolean = withContext(Dispatchers.IO) {
        try {
            // One at a time, so that a shaky double tap finds the contact the first tap has made.
            saving.withLock { saveContact(resolver, displayNumber(number)) }
            true
        } catch (trouble: Exception) {
            Log.w("EasyCall", "Could not save a contact", trouble)
            false
        }
    }

    /** Reads again in case something changed unnoticed, such as a SIM that was slow to start. */
    fun refresh() {
        refreshes.tryEmit(Unit)
    }

    /** Reads now and after every change, at most four times a second while a sync is running. */
    private fun <T> keepCurrent(uri: Uri, alsoAfter: Flow<*> = emptyFlow<Unit>(), read: () -> T): Flow<T> =
        merge(resolver.changes(uri), refreshes, alsoAfter)
            .conflate()
            .transform {
                emit(read())
                delay(250)
            }
            .retryWhen { error, attempt ->
                Log.w("EasyCall", "Could not read $uri, will try again", error)
                delay(minOf(60_000L, 2_000L shl attempt.toInt().coerceAtMost(5)))
                true
            }
            .flowOn(Dispatchers.IO)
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
