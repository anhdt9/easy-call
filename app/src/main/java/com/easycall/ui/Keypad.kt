package com.easycall.ui

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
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
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.easycall.data.Sim
import com.easycall.data.displayTyped

/** Floats over the contacts and opens the [Keypad]. */
@Composable
fun KeypadButton(visible: Boolean, modifier: Modifier, onClick: () -> Unit) = AnimatedVisibility(
    visible,
    modifier,
    enter = fadeIn() + slideInVertically { it * 3 / 2 },
    exit = fadeOut() + slideOutVertically { it * 3 / 2 },
) {
    Spacer(
        Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(percent = 30))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Bàn phím số" }
            .drawBehind {
                drawRect(Colors.Keypad)
                val gap = 8.dp.toPx()
                for (dot in 0..9) {
                    val column = if (dot == 9) 1 else dot % 3 // The tenth one sits alone, in the middle.
                    drawCircle(Color.White, 2.7.dp.toPx(), center + Offset((column - 1) * gap, (dot / 3 - 1.5f) * gap))
                }
            }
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

/** Number keys on a sheet over the home screen, with a call button for each SIM in the phone. */
@Composable
fun Keypad(
    visible: Boolean,
    sims: List<Sim>,
    onCall: (String, Sim) -> Unit,
    onAddContact: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().semantics { paneTitle = "Bàn phím số" }, Alignment.BottomCenter) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .clickable(interactionSource = null, indication = null, onClick = onClose)
                    .semantics { contentDescription = "Đóng bàn phím số" }
            )
            Sheet(
                sims, onCall, onAddContact, onClose,
                Modifier.animateEnterExit(slideInVertically { it }, slideOutVertically { it }),
            )
        }
    }
}

@Composable
private fun Sheet(
    sims: List<Sim>,
    onCall: (String, Sim) -> Unit,
    onAddContact: (String) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    Column(
        modifier
            .fillMaxWidth()
            .background(Colors.Panel, RoundedCornerShape(topStart = Sizes.CardCorner, topEnd = Sizes.CardCorner))
            .pointerInput(Unit) {} // A tap between two keys must not close the sheet.
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box {
            TypedNumber(
                typed, Modifier.padding(top = 8.dp),
                onAdd = { onAddContact(typed) },
                onDelete = { typed = typed.dropLast(1) },
                onClear = { typed = "" },
            )
            HideKey(Modifier.align(Alignment.TopCenter), onHide)
        }
        for (row in keys.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((digit, letters) in row) Key(
                    digit, letters, Modifier.weight(1f),
                    onHold = if (digit == '0') ({ typed = typed.dropLast(1) + '+' }) else null,
                    onPress = { if (typed.length < MAX_TYPED) typed += digit },
                )
            }
        }
        if (sims.isEmpty()) {
            BasicText("Máy chưa có SIM", Modifier.align(Alignment.CenterHorizontally).padding(20.dp), style = Texts.Body)
        } else {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (sim in sims) SimButton(sim, enabled = typed.isNotEmpty(), Modifier.weight(1f)) { onCall(typed, sim) }
            }
        }
    }
}

/** A flat arrow right below the upper edge of the sheet. Above that edge a tap hides the keypad as well. */
@Composable
private fun HideKey(modifier: Modifier, onClick: () -> Unit) {
    val arrow = LocalGlyphs.current.hide
    Spacer(
        modifier
            .size(width = 120.dp, height = 36.dp)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Ẩn bàn phím số" }
            .drawBehind { translate(top = 10.dp.toPx() - center.y) { drawCentered(arrow) } }
    )
}

@Composable
private fun TypedNumber(
    typed: String,
    modifier: Modifier,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
) {
    val glyphs = LocalGlyphs.current
    Box(modifier.fillMaxWidth().height(74.dp), Alignment.Center) {
        if (typed.isEmpty()) {
            BasicText("Nhập số cần gọi", style = Texts.Body.copy(color = Colors.Dim))
        } else {
            val largest = 38.dp.asText()
            BasicText(
                displayTyped(typed),
                Modifier.padding(horizontal = 58.dp),
                style = Texts.Name.copy(fontSize = largest, lineHeight = 1.2.em),
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 18.dp.asText(), maxFontSize = largest),
            )
            SideKey("Thêm vào danh bạ", glyphs.addPerson, Modifier.align(Alignment.CenterStart), onPress = onAdd)
            SideKey("Xoá số cuối", glyphs.delete, Modifier.align(Alignment.CenterEnd), onHold = onClear, onPress = onDelete)
        }
    }
}

@Composable
private fun SideKey(label: String, glyph: ImageBitmap, modifier: Modifier, onHold: (() -> Unit)? = null, onPress: () -> Unit) =
    Spacer(modifier.size(56.dp).key(label, onHold, onPress) { held ->
        if (held) drawCircle(Colors.Line, 26.dp.toPx())
        drawCentered(glyph)
    })

/** The texts keep their size when the phone's text is made larger: they are big, and have to fit the key. */
@Composable
private fun Key(digit: Char, letters: String?, modifier: Modifier, onHold: (() -> Unit)?, onPress: () -> Unit) {
    Column(
        modifier.height(70.dp).key(digit.toString(), onHold, onPress) { held ->
            drawRoundRect(if (held) Colors.Line else Color.Black, cornerRadius = CornerRadius(18.dp.toPx()))
        },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        BasicText(digit.toString(), style = Texts.Name.copy(fontSize = 34.dp.asText(), lineHeight = 1.1.em))
        if (letters != null) BasicText(
            letters,
            style = Texts.Name.copy(
                fontSize = 12.dp.asText(), lineHeight = 1.2.em, fontWeight = FontWeight.Bold, letterSpacing = 0.15.em,
            ),
        )
    }
}

/**
 * A key that acts when the finger lands and not when it leaves, so that quick and shaky taps count
 * too. [draw] gets whether it is held down; [onHold] runs once if it stays down.
 */
@Composable
private fun Modifier.key(label: String, onHold: (() -> Unit)?, onPress: () -> Unit, draw: DrawScope.(Boolean) -> Unit): Modifier {
    val view = LocalView.current
    var held by remember { mutableStateOf(false) }
    val press by rememberUpdatedState {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        view.playSoundEffect(SoundEffectConstants.CLICK)
        onPress()
    }
    val hold by rememberUpdatedState(onHold)
    return this
        .clearAndSetSemantics {
            contentDescription = label
            role = Role.Button
            onClick { press(); true }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                held = true
                press()
                try {
                    withTimeout(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                } catch (_: PointerEventTimeoutCancellationException) {
                    hold?.let {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        it()
                    }
                    waitForUpOrCancellation()
                } finally {
                    held = false
                }
            }
        }
        .drawBehind { draw(held) }
}

@Composable
private fun SimButton(sim: Sim, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val view = LocalView.current
    Row(
        modifier
            .heightIn(min = 60.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(30.dp))
            .clickable(enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            }
            .background(Colors.Call)
            .semantics { contentDescription = "Gọi bằng" } // The card and the name say with which SIM.
            .padding(horizontal = 16.dp, vertical = 8.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        SimCard(sim.slot, 26.dp, Texts.Badge.copy(color = Color.Black, fontSize = 17.dp.asText(), fontWeight = FontWeight.Black)) {
            drawPath(it, Color.Black, style = Stroke(2.2.dp.toPx()))
        }
        BasicText(
            sim.name,
            Modifier.weight(1f, fill = false),
            style = Texts.Button.copy(color = Color.Black),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.dp.asText(), maxFontSize = Texts.Button.fontSize),
        )
    }
}

/** This size as a text size, whatever text size the phone is set to. */
@Composable
private fun Dp.asText() = with(LocalDensity.current) { toSp() }

private const val MAX_TYPED = 30

/** Null: no second line at all. Empty: an empty one, which keeps the digit in line with its neighbours. */
private val keys: List<Pair<Char, String?>> = listOf(
    '1' to "", '2' to "ABC", '3' to "DEF",
    '4' to "GHI", '5' to "JKL", '6' to "MNO",
    '7' to "PQRS", '8' to "TUV", '9' to "WXYZ",
    '*' to null, '0' to "+", '#' to null,
)
