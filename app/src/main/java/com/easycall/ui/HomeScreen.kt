package com.easycall.ui

import android.os.SystemClock
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Velocity
import androidx.lifecycle.compose.LifecycleStartEffect
import com.easycall.HomeData
import com.easycall.Part
import com.easycall.data.Caller
import com.easycall.data.ContactItem.Person
import com.easycall.data.displayNumber
import com.easycall.phoneCaller
import com.easycall.value
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the home screen leaves to others: the questions that Android asks, and the pages of the phone. */
interface HomeActions {
    fun allowCallLog()
    fun allowContacts()
    fun allowCalling()
    val missingRingPermissions: List<String>
    fun allowLoudRing()
    fun chooseVoice()
    val mayAnswerOnSpeaker: Boolean
    val mayNotify: Boolean
    fun allowNotifying()

    /** Of the service that keeps the app running. */
    val isNoticeShown: Boolean
    fun hideNotice()
    fun allowBlocking()
    fun openBlockedNumbers()
    fun addWidget()

    /** Puts a number into the contacts at once. */
    fun save(number: String)

    /** Does [then] if the app may write into the contacts, and otherwise [openPhonePage]. */
    fun whenMayWrite(person: Person?, number: String, then: () -> Unit)

    /** The phone's own page for changing [person], or for somebody new with that [number]. */
    fun openPhonePage(person: Person?, number: String)
    fun whenMayRemoveCalls(then: () -> Unit)
}

/**
 * Always there, whatever the app may see or not: each part says for itself what it is missing, and numbers can be
 * dialled in any case. [onShown] is told when all lists have been loaded.
 */
@Composable
fun HomeScreen(data: HomeData, blocker: Blocker, mayCall: Boolean, actions: HomeActions, onShown: () -> Unit) {
    // Collected even while the app is hidden, so that it comes back with its first frame up to date.
    val days by data.recents.collectAsState()
    val contacts by data.contacts.collectAsState()
    val oftenCalled by data.often.collectAsState()
    val often = oftenCalled.value.orEmpty()
    if (days != Part.Loading && contacts != Part.Loading && oftenCalled != Part.Loading) SideEffect(onShown)

    val caller = LocalContext.current.phoneCaller
    val density = LocalDensity.current
    // Not saved across restarts: a fresh start always opens on the latest calls and the favorites.
    val callScroll = remember { ScrollState(0) }
    val contactList = remember { LazyListState() }
    val split = remember { SplitState { contactList.above } }
    val scope = rememberCoroutineScope()
    val glide = remember(density) { Glide(contactList, split, scope, distance = with(density) { 10.dp.toPx() }) }
    val scrolledDown = remember(density) { ScrolledDown(with(density) { 32.dp.toPx() }) }
    val keypadButtonShown by remember(scrolledDown) {
        derivedStateOf { !scrolledDown.value || !contactList.canScrollBackward }
    }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var keypadOpen by rememberSaveable { mutableStateOf(false) }
    val pages = rememberPages(data, actions)
    val sims by data.sims.collectAsState()
    val shownCount by data.settings.shownCount.collectAsState()

    // The newest call is always worth seeing: when it comes in, and as the one the contacts leave uncovered.
    val newestCall = days.value?.firstOrNull()?.calls?.first()?.id
    LaunchedEffect(newestCall) { callScroll.scrollTo(0) }
    LaunchedEffect(Unit) {
        snapshotFlow { contactList.canScrollBackward }.collect { if (it) launch { callScroll.animateScrollTo(0) } }
    }
    // When the calls change while some are covered, still none of them is cut in half.
    LaunchedEffect(Unit) {
        snapshotFlow { split.stops }.collect { launch { contactList.scrollBy(split.toNextStop(up = false).toFloat()) } }
    }

    // Back after a while: start from the top again, with the latest calls and the favorites.
    var leftAt by rememberSaveable { mutableStateOf<Long?>(null) }
    LifecycleStartEffect(Unit) {
        data.isSeen.value = true
        if (leftAt?.let { SystemClock.elapsedRealtime() - it in 0..AWAY_MS } == false) {
            settingsOpen = false
            keypadOpen = false
            pages.closeLists()
            scope.launch {
                callScroll.scrollTo(0)
                contactList.scrollToItem(0)
            }
        }
        onStopOrDispose {
            data.isSeen.value = false
            leftAt = SystemClock.elapsedRealtime()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.systemBarsPadding()) {
            // Touching the calls anywhere but on a button brings those back that are covered.
            val touchable = Modifier.pointerInput(glide) { detectTapGestures { glide.toStart() } }
            RecentCallsHeader(touchable, onHistory = { pages.history = true }, onSettings = { settingsOpen = true })
            if (!mayCall) {
                Notice("Mỗi lần gọi phải bấm thêm một lần nữa.", "Cho phép gọi ngay", actions::allowCalling)
                Spacer(Modifier.height(8.dp))
            }
            SplitPane(
                split,
                minContacts = if (often.isEmpty()) {
                    190.dp * max(1f, density.fontScale) // Room for one person, however large the letters.
                } else {
                    density.roomForOften(often.size)
                },
                calls = {
                    RecentCallsCard(
                        days, shownCount, callScroll, split, touchable.nestedScroll(glide.bySwipingCalls),
                        onAllow = actions::allowCallLog,
                        onCall = { call -> call.number?.let { caller.call(it, call.account) } },
                        onSave = { call -> call.number?.let(actions::save) },
                    )
                },
                contacts = {
                    ContactsCard(
                        often, contacts, contactList, behind = { split.normal - split.least },
                        Modifier.nestedScroll(scrolledDown).nestedScroll(glide),
                        onAllow = actions::allowContacts,
                        onSearch = { pages.search = true },
                        onAdd = { pages.add() },
                    ) { caller.call(it.number, account = null) }
                },
            )
        }
        // In the middle, because at the side it would cover one of the call buttons.
        KeypadButton(
            keypadButtonShown,
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 4.dp),
        ) { keypadOpen = true }
        Keypad(
            keypadOpen, sims,
            onCall = { number, sim ->
                caller.call(number, sim?.account)
                keypadOpen = false
            },
            onAddContact = { pages.add(number = it) }, onClose = { keypadOpen = false },
        )
        SettingsPage(settingsOpen, data.settings, blocker, actions, onClose = { settingsOpen = false })
        HomePages(pages, data, contacts, actions)
        DoubtfulCall(data, caller)
    }
}

private const val AWAY_MS = 60_000L

/** Asks about a call that may have been touched off in a pocket. Without an answer nobody is called. */
@Composable
private fun DoubtfulCall(data: HomeData, caller: Caller) {
    val call by caller.doubtful.collectAsState()
    LaunchedEffect(call) {
        delay(20_000)
        caller.forgetDoubtful()
    }
    val question = remember(call) {
        call?.let {
            val who = data.personWith(it.number)?.title ?: displayNumber(it.number)
            Question("Gọi $who?", "Phía trên màn hình đang bị che.", yes = "Gọi", no = "Không gọi", Colors.CallButton) {
                caller.callNow(it.number, it.account)
            }
        }
    }
    QuestionSheet(question, onClose = caller::forgetDoubtful)
}

/**
 * The contacts moving by themselves. When the finger lets go of them, they glide on to where a call ends,
 * so that none stays cut in half; it takes a movement of [distance] to turn them around. And they glide
 * back to the start when the calls are touched.
 */
private class Glide(
    private val list: LazyListState,
    private val split: SplitState,
    private val scope: CoroutineScope,
    distance: Float,
) : NestedScrollConnection {
    private val goingUp = ScrolledDown(distance)
    private var returning: Job? = null

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        goingUp.onPostScroll(consumed, available, source)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        glideBy(split.toNextStop(goingUp.value))
        return Velocity.Zero
    }

    fun toStart() {
        if (!list.canScrollBackward || returning?.isActive == true) return
        returning = scope.launch {
            if (list.firstVisibleItemIndex > 0) list.scrollToItem(1) // Not all the way back through the names.
            glideBy(split.top - split.normal)
            list.scrollToItem(0)
        }
    }

    private suspend fun glideBy(way: Int) {
        if (way != 0) list.animateScrollBy(way.toFloat(), tween(250))
    }

    /** While some of the calls are covered, a swipe over the others does not scroll them. */
    val bySwipingCalls = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (!list.canScrollBackward || source != NestedScrollSource.UserInput) return Offset.Zero
            toStart()
            return available
        }
    }
}

@Composable
private fun RecentCallsHeader(modifier: Modifier, onHistory: () -> Unit, onSettings: () -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(start = Sizes.Edge, end = HeaderEnd, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageTitle("Gần đây", Modifier.weight(1f))
        HeaderButton("Tất cả cuộc gọi", LocalGlyphs.current.clock, onClick = onHistory)
        HeaderButton("Cài đặt", LocalGlyphs.current.settings, onClick = onSettings)
    }
}
