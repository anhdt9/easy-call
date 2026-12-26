package com.easycall.ui

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.easycall.data.Sim
import com.easycall.data.Typed
import com.easycall.data.displayTyped

/** Floats over the contacts and opens the [Keypad]. */
@Composable
fun KeypadButton(visible: Boolean, modifier: Modifier, onClick: () -> Unit) = AnimatedVisibility(
    visible,
    modifier,
    enter = fadeIn() + slideInVertically(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { it * 3 / 2 },
    exit = fadeOut() + slideOutVertically { it * 3 / 2 },
) {
    val keys = LocalGlyphs.current.keys
    Spacer(
        Modifier
            .size(64.dp)
            .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Bàn phím số" }
            .shadow(6.dp, CircleShape)
            .background(Colors.Pill, CircleShape)
            .drawBehind { drawIcon(keys, Colors.OnPill) }
    )
}

/**
 * Tells whether a list was last scrolled down, to get something out of its way. It takes a movement
 * of [distance] to change that: a shaky finger goes a little up and down all the time.
 */
class ScrolledDown(private val distance: Float) : NestedScrollConnection {
    var value by mutableStateOf(false)
        private set
    private var travelled = 0f

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        travelled = (travelled - consumed.y).coerceIn(0f, distance)
        if (travelled == distance) value = true
        if (travelled == 0f) value = false
        return Offset.Zero
    }
}

/**
 * Number keys on a sheet over the home screen, with a call button for each SIM in the phone. When the app cannot
 * tell which these are, [sims] is null and there is one button that leaves the choice to the phone.
 */
@Composable
fun Keypad(
    visible: Boolean,
    sims: List<Sim>?,
    onCall: (String, Sim?) -> Unit,
    onAddContact: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().semantics { paneTitle = "Bàn phím số" }, Alignment.BottomCenter) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .background(Colors.Shade)
                    .clickable(interactionSource = null, indication = null, onClick = onClose)
                    .semantics { contentDescription = "Đóng bàn phím số" }
            )
            Sheet(
                sims, onCall, onAddContact, onClose,
                Modifier.animateEnterExit(
                    slideInVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { it },
                    slideOutVertically { it },
                ),
            )
        }
    }
}

private val typedSaver = Saver<Typed, String>({ it.number }, { Typed(it) })

@Composable
private fun Sheet(
    sims: List<Sim>?,
    onCall: (String, Sim?) -> Unit,
    onAddContact: (String) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier,
) {
    var typed by rememberSaveable(stateSaver = typedSaver) { mutableStateOf(Typed()) }
    val number = typed.number
    Column(
        modifier
            .statusBarsPadding()
            .fillMaxWidth()
            .drawBehind {
                // Goes on below the screen, for when it springs up a little too far.
                val corner = CornerRadius(36.dp.toPx())
                drawRoundRect(Colors.Sheet, size = Size(size.width, size.height + 60.dp.toPx()), cornerRadius = corner)
            }
            .pointerInput(Unit) {} // A tap between two keys must not close the sheet.
            .navigationBarsPadding()
            .padding(horizontal = 14.dp),
    ) {
        HideKey(Modifier.align(Alignment.CenterHorizontally), onHide)
        TypedNumber(
            number,
            onAdd = { onAddContact(number) },
            onDelete = { typed = typed.dropLast() },
            onClear = { typed = Typed() },
        )
        // The buttons that call get their room first. The keys share what is left.
        Keys(Modifier.weight(1f, fill = false), press = { typed = typed.press(it) }, hold = { typed = typed.hold() })
        CallButtons(sims, enabled = number.isNotEmpty()) { onCall(number, it) }
    }
}

/** A flat arrow right below the upper edge of the sheet. Above that edge a tap hides the keypad as well. */
@Composable
private fun HideKey(modifier: Modifier, onClick: () -> Unit) {
    val arrow = LocalGlyphs.current.hide
    Spacer(
        modifier
            .size(width = 140.dp, height = 34.dp)
            .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Ẩn bàn phím số" }
            .drawBehind { drawIcon(arrow, Colors.Text, center + Offset(0f, 3.dp.toPx())) }
    )
}

@Composable
private fun TypedNumber(typed: String, onAdd: () -> Unit, onDelete: () -> Unit, onClear: () -> Unit) {
    val glyphs = LocalGlyphs.current
    Box(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 2.dp), Alignment.Center) {
        if (typed.isEmpty()) return@Box
        val largest = 36.dp.asText()
        BasicText(
            displayTyped(typed),
            Modifier.padding(horizontal = 58.dp),
            style = Texts.Number.copy(fontSize = largest, lineHeight = 1.25.em),
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 18.dp.asText(), maxFontSize = largest),
        )
        SideKey("Thêm vào danh bạ", glyphs.addPerson, Modifier.align(Alignment.CenterStart), onPress = onAdd)
        SideKey("Xoá số cuối", glyphs.delete, Modifier.align(Alignment.CenterEnd), Hold("Xoá hết", onClear), onDelete)
    }
}

@Composable
private fun SideKey(label: String, icon: ImageBitmap, modifier: Modifier, hold: Hold? = null, onPress: () -> Unit) =
    Spacer(modifier.size(54.dp).key(label, hold, onPress) { held ->
        val side = 50.dp.toPx()
        val corner = Offset((size.width - side) / 2, (size.height - side) / 2)
        if (held) drawRoundRect(Colors.InsetHeld, corner, Size(side, side), CornerRadius(side * CORNER))
        drawIcon(icon, Colors.Text)
    })

private val KeyGap = 8.dp
private val LowestKey = 44.dp
private val HighestKey = 76.dp

/** As high as there is room for. In a window that is not even high enough for the lowest ones they scroll. */
@Composable
private fun Keys(modifier: Modifier, press: (Char) -> Unit, hold: () -> Unit) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val rows = KEYS.chunked(3)
    val height = ((maxHeight + KeyGap) / rows.size - KeyGap).coerceIn(LowestKey, HighestKey)
    Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(KeyGap)) {
        for (row in rows) Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            for (digit in row) {
                val plus = if (digit == '0') Hold("Dấu cộng", hold) else null
                Key(digit, height, Modifier.weight(1f), plus) { press(digit) }
            }
        }
    }
}

/** The digit keeps its size when the phone's text is made larger: it is big, and has to fit the key. */
@Composable
private fun Key(digit: Char, height: Dp, modifier: Modifier, hold: Hold?, onPress: () -> Unit) {
    val large = (height * 0.5f).coerceAtMost(37.dp).asText()
    val corner = (height * 0.33f).coerceAtMost(25.dp)
    Box(
        modifier.height(height).key(digit.toString(), hold, onPress) { held ->
            if (held) drawRoundRect(Colors.InsetHeld, cornerRadius = CornerRadius(corner.toPx()))
        },
        Alignment.Center,
    ) {
        BasicText(digit.toString(), style = Texts.Number.copy(fontSize = large, lineHeight = 1.1.em))
        // Says that holding the 0 writes a plus.
        if (hold != null) BasicText("+", Modifier.padding(start = 54.dp), style = Texts.Number.copy(color = Colors.Hint, fontSize = 20.dp.asText()))
    }
}

/** What a key does when the finger stays on it. A screen reader offers it by the name in [label]. */
private class Hold(val label: String, val action: () -> Unit)

/**
 * A key that acts when the finger lands and not when it leaves, so that quick and shaky taps count
 * too. [draw] gets whether it is held down; [hold] runs once if it stays down.
 */
@Composable
private fun Modifier.key(label: String, hold: Hold?, onPress: () -> Unit, draw: DrawScope.(Boolean) -> Unit): Modifier {
    val view = LocalView.current
    var held by remember { mutableStateOf(false) }
    val depth = animateFloatAsState(if (held) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
    val press by rememberUpdatedState {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        view.playSoundEffect(SoundEffectConstants.CLICK)
        onPress()
    }
    val holding by rememberUpdatedState(hold)
    return this
        .clearAndSetSemantics {
            contentDescription = label
            role = Role.Button
            onClick { press(); true }
            // A finger on the screen has pressed the key before it holds it. So does this.
            if (hold != null) onLongClick(hold.label) { press(); holding?.action?.invoke(); true }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                held = true
                press()
                try {
                    withTimeout(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                } catch (_: PointerEventTimeoutCancellationException) {
                    holding?.let {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        it.action()
                    }
                    waitForUpOrCancellation()
                } finally {
                    held = false
                }
            }
        }
        .drawWithContent {
            if (depth.value == 0f) {
                draw(held)
                drawContent()
            } else scale(1 - 0.06f * depth.value) {
                draw(held)
                this@drawWithContent.drawContent()
            }
        }
}

/** One for each SIM. A phone without any still reaches the ambulance, so there is always a button. */
@Composable
private fun CallButtons(sims: List<Sim>?, enabled: Boolean, onCall: (Sim?) -> Unit) = Column(
    Modifier.padding(top = 12.dp, bottom = 5.dp),
    Arrangement.spacedBy(6.dp),
    Alignment.CenterHorizontally,
) {
    if (sims != null && sims.isEmpty()) {
        BasicText("Máy chưa có SIM, chỉ gọi được số khẩn cấp", style = Texts.Detail.copy(fontSize = 15.dp.asText()))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
        if (sims.isNullOrEmpty()) {
            CallWith(null, enabled, Modifier.weight(1f)) { onCall(null) }
        } else {
            for (sim in sims) CallWith(sim.takeIf { sims.size > 1 }, enabled, Modifier.weight(1f)) { onCall(sim) }
        }
    }
}

@Composable
private fun CallWith(sim: Sim?, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val view = LocalView.current
    val call = LocalGlyphs.current.call
    Row(
        modifier
            .heightIn(min = 60.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(interactionSource = null, indication = Springy, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            }
            .semantics { contentDescription = if (sim != null) "Gọi bằng" else "Gọi" } // The card and the name say with which SIM.
            .background(Colors.CallButton, RoundedCornerShape(24.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        val largest = minOf(20.dp.asText(), Texts.Button.fontSize, compareBy(TextUnit::value))
        val style = Texts.Button.copy(fontSize = largest)
        if (sim != null) {
            SimCard(sim.slot, 26.dp, Texts.Badge.copy(color = Colors.CallButton, fontSize = 17.dp.asText())) { drawPath(it, Color.White) }
        } else {
            Spacer(Modifier.size(32.dp).drawBehind { drawIcon(call, Color.White) })
        }
        BasicText(
            sim?.name ?: "Gọi",
            Modifier.weight(1f, fill = false).then(if (sim == null) Modifier.clearAndSetSemantics {} else Modifier),
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.dp.asText(), maxFontSize = largest),
        )
    }
}

/** This size as a text size, whatever text size the phone is set to. */
@Composable
private fun Dp.asText() = with(LocalDensity.current) { toSp() }

private const val KEYS = "123456789*0#"
