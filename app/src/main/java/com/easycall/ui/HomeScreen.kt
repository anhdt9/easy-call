package com.easycall.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.easycall.HomeData
import com.easycall.data.ContactItem
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [onSave] puts a number into the contacts at once, [onAddContact] opens the phone's own page for that. */
@Composable
fun HomeScreen(
    data: HomeData,
    canBlock: Boolean,
    onAllowBlocking: () -> Unit,
    onSave: (String) -> Unit,
    onAddContact: (String) -> Unit,
    onShown: () -> Unit,
) {
    // Collected even while the app is hidden, so that it comes back with its first frame up to date.
    val recents by data.recents.collectAsState()
    val contacts by data.contacts.collectAsState()
    val days = recents
    val people = contacts
    if (days == null || people == null) {
        // Only a very slow start gets here: until then the launch picture is still up.
        Box(Modifier.fillMaxSize(), Alignment.Center) { BasicText("Đang mở danh bạ…", style = Texts.Body) }
        return
    }
    SideEffect(onShown)

    val density = LocalDensity.current
    val split = remember(density) {
        with(density) {
            val height = data.settings.splitHeight?.dp?.toPx()
            val letters = max(1f, fontScale) // One row of each card always fits, however large they are.
            SplitState(
                height, home = data.settings.splitHome?.dp?.toPx() ?: height, // Version 1.0 only kept the height.
                minTop = 132.dp.toPx() * letters, minBottom = 180.dp.toPx() * letters,
            )
        }
    }
    // Not saved across restarts: a fresh start always opens on the latest calls and the favorites.
    val callScroll = remember { ScrollState(0) }
    val contactList = remember { LazyListState() }
    val scrolledDown = remember(density) { ScrolledDown(with(density) { 32.dp.toPx() }) }
    val keypadButtonShown by remember(scrolledDown) {
        derivedStateOf { !scrolledDown.value || !contactList.canScrollBackward }
    }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var keypadOpen by rememberSaveable { mutableStateOf(false) }
    val sims by data.sims.collectAsState()

    // A new call is always worth seeing, wherever the card was scrolled to.
    val newestCall = days.firstOrNull()?.calls?.first()?.id
    LaunchedEffect(newestCall) { callScroll.scrollTo(0) }

    // Back after a while: start from the top again, with the latest calls and the favorites.
    val scope = rememberCoroutineScope()
    var leftAt by remember { mutableLongStateOf(Long.MAX_VALUE) }
    LifecycleStartEffect(Unit) {
        if (SystemClock.elapsedRealtime() > leftAt + AWAY_MS) {
            settingsOpen = false
            keypadOpen = false
            scope.launch {
                callScroll.scrollTo(0)
                contactList.scrollToItem(0)
            }
        }
        onStopOrDispose { leftAt = SystemClock.elapsedRealtime() }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.systemBarsPadding()) {
            RecentCallsHeader(onSettings = { settingsOpen = true })
            SplitPane(
                split,
                upper = {
                    RecentCallsCard(
                        days, callScroll, split,
                        onCall = { call -> call.number?.let { data.caller.call(it, call.account) } },
                        onSave = { call -> call.number?.let(onSave) },
                    )
                },
                gap = LineWidth,
                divider = {
                    Divider(split, onMoved = {
                        with(density) {
                            data.settings.splitHeight = split.heightToSave.toDp().value
                            data.settings.splitHome = split.home?.toDp()?.value
                        }
                    })
                },
                lower = {
                    Column {
                        ContactsHeader(size = people.count { it is ContactItem.Person })
                        ContactsCard(people, contactList, Modifier.nestedScroll(scrolledDown)) {
                            data.caller.call(it.number, account = null)
                        }
                    }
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
        SettingsPage(settingsOpen, data.settings, canBlock, onAllowBlocking, onClose = { settingsOpen = false })
    }
}

private const val AWAY_MS = 60_000L

@Composable
private fun RecentCallsHeader(onSettings: () -> Unit) {
    val gear = LocalGlyphs.current.settings
    Row(
        Modifier.fillMaxWidth().padding(start = 26.dp, end = 12.dp, top = 6.dp),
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

@Composable
private fun ContactsHeader(size: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText("Danh bạ", Modifier.weight(1f).semantics { heading() }, style = Texts.Title)
        BasicText("$size số", style = Texts.Detail)
    }
}

/**
 * The border between the two cards: a thin line with a small grip in its middle. The grip can be dragged.
 * It shows an arrow on either side when it is touched and for a few seconds after that; a tap on one of
 * them goes to the next stop that way. The line itself does nothing, so that a hand touching it moves
 * nothing by accident.
 */
@Composable
private fun Divider(split: SplitState, onMoved: () -> Unit) {
    var held by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    var arrowsShown by remember { mutableStateOf(false) }
    if (arrowsShown && !held) LaunchedEffect(touches) { // Every touch starts the time anew.
        delay(ARROWS_STAY_MS)
        arrowsShown = false
    }
    val arrows = animateFloatAsState(if (arrowsShown) 1f else 0f)
    val arrow = LocalGlyphs.current.arrowUp

    val view = LocalView.current
    val scope = rememberCoroutineScope()
    fun step(down: Boolean): Boolean {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        split.step(down, scope)
        onMoved()
        return true
    }

    Box(Modifier.fillMaxWidth().drawBehind { drawDivider(split, held, arrow, arrows.value) }, Alignment.Center) {
        Spacer(
            Modifier
                .size(width = 56.dp, height = 48.dp) // For a finger, much larger than what is drawn.
                .semantics {
                    contentDescription = "Thanh kéo giữa hai thẻ"
                    customActions = listOf(
                        CustomAccessibilityAction("Mở rộng danh bạ") { step(down = false) },
                        CustomAccessibilityAction("Mở rộng cuộc gọi gần đây") { step(down = true) },
                    )
                }
                .draggable(
                    rememberDraggableState(split::dragBy),
                    Orientation.Vertical,
                    onDragStopped = { onMoved() },
                )
                .pointerInput(split) {
                    var shownAt = 0L
                    awaitEachGesture {
                        val touch = awaitFirstDown()
                        if (!arrowsShown) shownAt = touch.uptimeMillis
                        // The touch that brings the arrows up must not use them, nor its shaky repetition.
                        val canStep = touch.uptimeMillis > shownAt + 500
                        arrowsShown = true
                        touches++
                        held = true
                        try {
                            val tap = waitForUpOrCancellation()
                            if (tap != null && canStep) step(down = tap.position.y > size.height / 2)
                            while (currentEvent.changes.any { it.pressed }) awaitPointerEvent()
                        } finally {
                            held = false
                        }
                    }
                }
        )
    }
}

private const val ARROWS_STAY_MS = 4_000L
private val LineWidth = 2.dp

/**
 * The line, the grip on it, and as much of the two [arrows] as is out, from 0 to 1. A black rim sets them
 * apart from what they lie on. An arrow that leads nowhere is dim.
 */
private fun DrawScope.drawDivider(split: SplitState, held: Boolean, arrow: ImageBitmap, arrows: Float) {
    if (arrows > 0f) {
        val away = (5.dp + 4.dp * arrows).toPx()
        translate(top = -away) { drawCentered(arrow, if (split.canGoUp) arrows else arrows * 0.35f) }
        rotate(180f) {
            translate(top = -away) { drawCentered(arrow, if (split.canGoDown) arrows else arrows * 0.35f) }
        }
    }
    fun grip(color: Color, rim: Dp) {
        val size = Size((34.dp + rim * 2).toPx(), (6.dp + rim * 2).toPx())
        drawRoundRect(color, center - size.center, size, CornerRadius((2.5.dp + rim).toPx()))
    }
    grip(Color.Black, rim = 2.dp)
    grip(Color.White, rim = 0.dp)
    drawLine(
        if (held) Colors.DividerHeld else Colors.Divider,
        Offset(0f, center.y), Offset(size.width, center.y),
        strokeWidth = (if (held) LineWidth * 1.5f else LineWidth).toPx(),
    )
}
