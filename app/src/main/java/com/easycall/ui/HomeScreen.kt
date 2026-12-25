package com.easycall.ui

import android.os.SystemClock
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Velocity
import androidx.lifecycle.compose.LifecycleStartEffect
import com.easycall.HomeData
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** [onSave] puts a number into the contacts at once, [onAddContact] opens the phone's own page for that. */
@Composable
fun HomeScreen(
    data: HomeData,
    canBlock: Boolean,
    onAllowBlocking: () -> Unit,
    onAddWidget: () -> Unit,
    onSave: (String) -> Unit,
    onAddContact: (String) -> Unit,
    onShown: () -> Unit,
) {
    // Collected even while the app is hidden, so that it comes back with its first frame up to date.
    val recents by data.recents.collectAsState()
    val contacts by data.contacts.collectAsState()
    val oftenCalled by data.often.collectAsState()
    val days = recents
    val people = contacts
    val often = oftenCalled
    if (days == null || people == null || often == null) {
        // Only a very slow start gets here: until then the launch picture is still up.
        Box(Modifier.fillMaxSize(), Alignment.Center) { BasicText("Đang mở danh bạ…", style = Texts.Body) }
        return
    }
    SideEffect(onShown)

    val density = LocalDensity.current
    // Not saved across restarts: a fresh start always opens on the latest calls and the favorites.
    val callScroll = remember { ScrollState(0) }
    val contactList = remember { LazyListState() }
    val split = remember {
        SplitState { if (contactList.firstVisibleItemIndex > 0) Int.MAX_VALUE else contactList.firstVisibleItemScrollOffset }
    }
    val scope = rememberCoroutineScope()
    val glide = remember(density) { Glide(contactList, split, scope, distance = with(density) { 10.dp.toPx() }) }
    val scrolledDown = remember(density) { ScrolledDown(with(density) { 32.dp.toPx() }) }
    val keypadButtonShown by remember(scrolledDown) {
        derivedStateOf { !scrolledDown.value || !contactList.canScrollBackward }
    }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var keypadOpen by rememberSaveable { mutableStateOf(false) }
    val sims by data.sims.collectAsState()
    val shownCount by data.settings.shownCount.collectAsState()

    // The newest call is always worth seeing: when it comes in, and as the one the contacts leave uncovered.
    val newestCall = days.firstOrNull()?.calls?.first()?.id
    LaunchedEffect(newestCall) { callScroll.scrollTo(0) }
    LaunchedEffect(Unit) {
        snapshotFlow { contactList.canScrollBackward }.collect { if (it) launch { callScroll.animateScrollTo(0) } }
    }
    // When the calls change while some are covered, still none of them is cut in half.
    LaunchedEffect(Unit) {
        snapshotFlow { split.stops }.collect { launch { contactList.scrollBy(split.toNextStop(up = false).toFloat()) } }
    }

    // Back after a while: start from the top again, with the latest calls and the favorites.
    var leftAt by remember { mutableLongStateOf(Long.MAX_VALUE) }
    LifecycleStartEffect(Unit) {
        data.isSeen.value = true
        if (SystemClock.elapsedRealtime() > leftAt + AWAY_MS) {
            settingsOpen = false
            keypadOpen = false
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
            RecentCallsHeader(touchable, onSettings = { settingsOpen = true })
            SplitPane(
                split,
                minContacts = if (often.isEmpty()) {
                    180.dp * max(1f, density.fontScale) // Room for one person, however large the letters.
                } else {
                    density.roomForOften(often.size)
                },
                calls = {
                    RecentCallsCard(
                        days, shownCount, callScroll, split, touchable.nestedScroll(glide.bySwipingCalls),
                        onCall = { call -> call.number?.let { data.caller.call(it, call.account) } },
                        onSave = { call -> call.number?.let(onSave) },
                    )
                },
                contacts = {
                    ContactsCard(
                        often, people, contactList, behind = { split.normal - split.least },
                        Modifier.nestedScroll(scrolledDown).nestedScroll(glide),
                    ) { data.caller.call(it.number, account = null) }
                },
            )
        }
        // In the middle, because at the side it would cover one of the call buttons.
        KeypadButton(
            keypadButtonShown,
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 16.dp),
        ) { keypadOpen = true }
        Keypad(
            keypadOpen, sims,
            onCall = { number, sim ->
                data.caller.call(number, sim.account)
                keypadOpen = false
            },
            onAddContact, onClose = { keypadOpen = false },
        )
        SettingsPage(settingsOpen, data.settings, canBlock, onAllowBlocking, onAddWidget, onClose = { settingsOpen = false })
    }
}

private const val AWAY_MS = 60_000L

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
private fun RecentCallsHeader(modifier: Modifier, onSettings: () -> Unit) {
    val gear = LocalGlyphs.current.settings
    Row(
        modifier.fillMaxWidth().padding(start = 26.dp, end = 12.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText("Cuộc gọi gần đây", Modifier.weight(1f).semantics { heading() }, style = Texts.Title)
        Spacer(
            Modifier
                .size(56.dp)
                .clickable(
                    interactionSource = null,
                    indication = PressGlow(26.dp),
                    role = Role.Button,
                    onClick = onSettings,
                )
                .semantics { contentDescription = "Cài đặt" }
                .drawBehind { drawCentered(gear) }
        )
    }
}
