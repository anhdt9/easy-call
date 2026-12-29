package com.easycall.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The title of a page. Large letters take less of their size here, so that it stays on one line. */
@Composable
fun PageTitle(text: String, modifier: Modifier) = BasicText(
    text,
    modifier.semantics { heading() },
    style = Texts.Title,
    maxLines = 1,
    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = Texts.Title.fontSize),
)

/** The top of a page that lies over another one. */
@Composable
fun PageHeader(title: String, onClose: () -> Unit, end: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = HeaderEnd, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderButton("Quay lại", LocalGlyphs.current.back, onClick = onClose)
        PageTitle(title, Modifier.weight(1f).padding(horizontal = 4.dp))
        end()
    }
}

/** Itself, and once it is null what it was before: for what is still to be seen while it leaves the screen. */
@Composable
fun <T : Any> lastOf(value: T?): T? {
    val last = remember { arrayOfNulls<Any>(1) }
    if (value != null) last[0] = value
    @Suppress("UNCHECKED_CAST")
    return last[0] as T?
}

/** An icon next to a title. */
@Composable
fun HeaderButton(label: String, icon: ImageBitmap, ink: Color = Colors.Text, onClick: () -> Unit) = Spacer(
    Modifier
        .size(HeaderButtonSide)
        .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
        .drawBehind { drawIcon(icon, ink) }
)

private val HeaderButtonSide = 56.dp

/** Behind the last [HeaderButton]: puts it right above the signs for calling in the rows. */
val HeaderEnd = Sizes.Margin + (Sizes.RowEnd - HeaderButtonSide) / 2

/** The words above a group: a day, a letter, or the favorites. Closer to what is above if that is only a title. */
@Composable
fun GroupHeading(text: String, belowTitle: Boolean = false, above: Dp = if (belowTitle) 2.dp else 18.dp) = BasicText(
    text,
    Modifier
        .padding(start = Sizes.Edge, end = Sizes.Edge, top = above, bottom = 6.dp)
        .semantics { heading() },
    style = Texts.Heading,
)

/** The place of a row, which leaves [end] free at the right. */
fun Modifier.row(end: Dp = Sizes.Margin): Modifier =
    fillMaxWidth().padding(start = Sizes.Margin, end = end).heightIn(min = Sizes.RowHeight)

/**
 * One row of a card, which is only put together from its rows, because most of a long list is never there. The
 * [first] and the [last] one bring its round corners. The line is above a row, not below it: so it is gone together with
 * whatever is cut off there.
 */
fun Modifier.inCard(first: Boolean, last: Boolean, ground: Color = Colors.Card): Modifier = drawBehind {
    val corner = Sizes.Corner.toPx()
    val above = if (first) 0f else corner
    val below = if (last) 0f else corner
    clipRect {
        drawRoundRect(ground, Offset(0f, -above), Size(size.width, size.height + above + below), CornerRadius(corner))
    }
    val inside = (Sizes.Edge - Sizes.Margin).toPx() + 4.dp.toPx()
    if (!first) drawLine(Colors.Line, Offset(inside, 0f), Offset(size.width - inside, 0f), 1.dp.toPx())
}

/** The green sign for calling. Its touch area is the whole end of the row, well beyond what can be seen of it. */
@Composable
fun CallButton(label: String, onClick: () -> Unit) {
    val icon = LocalGlyphs.current.call
    Spacer(
        Modifier
            .size(Sizes.RowEnd, Sizes.RowHeight)
            .onCall(onClick)
            .semantics { contentDescription = label }
            .drawBehind { drawIcon(icon, Colors.Call) }
    )
}

/** In the place of the green sign, and as large. */
@Composable
fun RemoveButton(label: String, onClick: () -> Unit) {
    val icon = LocalGlyphs.current.trash
    val view = LocalView.current
    Spacer(
        Modifier
            .size(Sizes.RowEnd, Sizes.RowHeight)
            .clickable(interactionSource = null, indication = Springy, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            }
            .semantics { contentDescription = label }
            .drawBehind { drawIcon(icon, Colors.Alert) }
    )
}

/** Where there is nobody to call back. */
@Composable
fun NoCallButton() = Spacer(Modifier.width(Sizes.RowEnd))

/** A touch that calls. It can be felt, because the phone may take a moment to show the call. */
@Composable
fun Modifier.onCall(onClick: () -> Unit): Modifier {
    val view = LocalView.current
    return clickable(interactionSource = null, indication = Springy, role = Role.Button) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onClick()
    }
}

/** Full-width button for the main action of a page. Not green, because that means calling. */
@Composable
fun WideButton(text: String, color: Color = Colors.Accent, onClick: () -> Unit) {
    BasicText(
        text,
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
            .background(color, RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 16.dp),
        style = Texts.Button,
    )
}

/** What there is to say in the place of a list, with a button if the user can do something about it. */
@Composable
fun Notice(text: String, button: String? = null, onClick: () -> Unit = {}) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Sizes.Edge, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BasicText(text, style = Texts.Body)
        if (button != null) WideButton(button, onClick = onClick)
    }
}

/** The pixels of a list that are hidden above what is in sight, and below it. Where they cannot be counted: very many. */
val LazyListState.above: Int get() = if (firstVisibleItemIndex > 0) Int.MAX_VALUE else firstVisibleItemScrollOffset
val LazyListState.below: Int get() = if (canScrollForward) Int.MAX_VALUE else 0

/** Lets what scrolls fade into the background where it goes on, [above] and [below] being the pixels hidden there. */
fun Modifier.fadeEdges(above: () -> Int = { 0 }, below: () -> Int = { 0 }): Modifier = drawWithCache {
    val height = 28.dp.toPx()
    val area = Size(size.width, height)
    val clear = Colors.Background.copy(alpha = 0f)
    val fromTop = Brush.verticalGradient(listOf(Colors.Background, clear), 0f, height)
    val toBottom = Brush.verticalGradient(listOf(clear, Colors.Background), 0f, height)
    onDrawWithContent {
        drawContent()
        drawRect(fromTop, size = area, alpha = (above() / height).coerceIn(0f, 1f))
        translate(top = size.height - height) {
            drawRect(toBottom, size = area, alpha = (below() / height).coerceIn(0f, 1f))
        }
    }
}

/** What is touched gives way a little and then springs back. Only drawn that way: nothing has to be laid out again. */
object Springy : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = SpringyNode(interactionSource)
    override fun hashCode() = 1
    override fun equals(other: Any?) = other === this
}

private class SpringyNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val depth = Animatable(0f)
    private var moving: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> move { depth.animateTo(1f, tween(70)) }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val down = moving
                        moving = coroutineScope.launch {
                            down?.join() // Even the quickest tap can be seen.
                            depth.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 600f))
                        }
                    }
                }
            }
        }
    }

    private fun move(how: suspend () -> Unit) {
        moving?.cancel()
        moving = coroutineScope.launch { how() }
    }

    override fun ContentDrawScope.draw() {
        if (depth.value == 0f) drawContent() else scale(1 - 0.09f * depth.value) { this@draw.drawContent() }
    }
}
