package com.easycall.ui

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.easycall.data.Sim
import com.easycall.data.Typed
import com.easycall.data.displayTyped

/** What floats over the contacts comes from below, and goes there again. */
@Composable
private fun Floating(visible: Boolean, modifier: Modifier, content: @Composable AnimatedVisibilityScope.() -> Unit) = AnimatedVisibility(
    visible,
    modifier,
    enter = fadeIn() + slideInVertically(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { it * 3 / 2 },
    exit = fadeOut() + slideOutVertically { it * 3 / 2 },
    content = content,
)

/** Goes back to the start of the lists. As high as the [KeypadButton], and in the same colors. */
@Composable
fun ToTopButton(visible: Boolean, modifier: Modifier, onClick: () -> Unit) = Floating(visible, modifier) {
    val arrow = LocalGlyphs.current.toTop
    Spacer(
        Modifier
            .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Lên đầu danh sách" }
            .shadow(10.dp, RoundedCornerShape(29.dp))
            .background(Colors.Pill, RoundedCornerShape(29.dp))
            .size(58.dp)
            .drawBehind { drawIcon(arrow, Colors.OnPill) }
    )
}

/** Floats over the contacts and opens the [Keypad]. */
@Composable
fun KeypadButton(visible: Boolean, modifier: Modifier, onClick: () -> Unit) = Floating(visible, modifier) {
    val keys = LocalGlyphs.current.keys
    val density = LocalDensity.current
    val shape = RoundedCornerShape(29.dp)
    Row(
        Modifier
            .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Bàn phím số" }
            .shadow(10.dp, shape)
            .background(Colors.Pill, shape)
            .height(58.dp)
            .padding(start = 21.dp, end = 25.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(26.dp).drawBehind { drawIcon(keys, Colors.OnPill) })
        // Does not grow as much as other texts, because it covers what is below.
        val size = with(density) { Texts.Name.fontSize.toDp().coerceIn(17.dp, 23.dp).toSp() }
        BasicText(
            "Bàn phím",
            Modifier.clearAndSetSemantics {},
            style = Texts.Name.copy(color = Colors.OnPill, fontSize = size, fontWeight = FontWeight.ExtraBold),
        )
    }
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
        if (typed.isEmpty()) {
            BasicText("Nhập số cần gọi", style = Texts.Body.copy(color = Colors.Dim, fontSize = 19.dp.asText()))
        } else {
            val largest = 34.dp.asText()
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
}

@Composable
private fun SideKey(label: String, icon: ImageBitmap, modifier: Modifier, hold: Hold? = null, onPress: () -> Unit) =
    Spacer(modifier.size(54.dp).key(label, hold, onPress) { held ->
        val side = 50.dp.toPx()
        val corner = Offset((size.width - side) / 2, (size.height - side) / 2)
        drawRoundRect(if (held) Colors.InsetHeld else Colors.Inset, corner, Size(side, side), CornerRadius(side * CORNER))
        drawIcon(icon, Colors.Text)
    })

private val KeyGap = 8.dp
private val LowestKey = 44.dp
private val HighestKey = 76.dp

/** As high as there is room for. In a window that is not even high enough for the lowest ones they scroll. */
@Composable
private fun Keys(modifier: Modifier, press: (Char) -> Unit, hold: () -> Unit) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val rows = keys.chunked(3)
    val height = ((maxHeight + KeyGap) / rows.size - KeyGap).coerceIn(LowestKey, HighestKey)
    Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(KeyGap)) {
        for (row in rows) Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            for ((digit, letters) in row) {
                val plus = if (digit == '0') Hold("Dấu cộng", hold) else null
                Key(digit, letters, height, Modifier.weight(1f), plus) { press(digit) }
            }
        }
    }
}

/** The texts keep their size when the phone's text is made larger: they are big, and have to fit the key. */
@Composable
private fun Key(digit: Char, letters: String?, height: Dp, modifier: Modifier, hold: Hold?, onPress: () -> Unit) {
    // Low keys have no room for the letters. The plus goes with them, but holding the 0 still writes it.
    val hasLetters = height >= 58.dp
    val large = (height * 0.46f).coerceAtMost(34.dp).asText()
    val corner = (height * 0.33f).coerceAtMost(25.dp)
    Column(
        modifier.height(height).key(digit.toString(), hold, onPress) { held ->
            drawRoundRect(if (held) Colors.InsetHeld else Colors.Inset, cornerRadius = CornerRadius(corner.toPx()))
        },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        BasicText(digit.toString(), style = Texts.Number.copy(fontSize = large, lineHeight = 1.1.em))
        if (letters != null && hasLetters) BasicText(
            letters,
            style = Texts.Number.copy(
                color = Colors.Dim, fontSize = 12.dp.asText(), lineHeight = 1.25.em,
                fontWeight = FontWeight.ExtraBold, letterSpacing = 0.13.em,
            ),
        )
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
            for (sim in sims) CallWith(sim, enabled, Modifier.weight(1f)) { onCall(sim) }
        }
    }
}

@Composable
private fun CallWith(sim: Sim?, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val view = LocalView.current
    val call = LocalGlyphs.current.largeCall
    Row(
        modifier
            .heightIn(min = 60.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(interactionSource = null, indication = Springy, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            }
            .semantics { contentDescription = if (sim != null) "Gọi bằng" else "Gọi" } // The card and the name say with which SIM.
            .blend(Colors.Call, corner = 24.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        val largest = minOf(20.dp.asText(), Texts.Button.fontSize, compareBy(TextUnit::value))
        val style = Texts.Button.copy(fontSize = largest)
        if (sim != null) {
            SimCard(sim.slot, 26.dp, Texts.Badge.copy(color = Colors.CallSign, fontSize = 17.dp.asText())) { drawPath(it, Color.White) }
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

/** Null: no second line at all. Empty: an empty one, which keeps the digit in line with its neighbours. */
private val keys: List<Pair<Char, String?>> = listOf(
    '1' to "", '2' to "ABC", '3' to "DEF",
    '4' to "GHI", '5' to "JKL", '6' to "MNO",
    '7' to "PQRS", '8' to "TUV", '9' to "WXYZ",
    '*' to null, '0' to "+", '#' to null,
)
