package com.easycall.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import android.view.HapticFeedbackConstants
import com.easycall.data.Place
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** The top of a page that lies over another one. */
@Composable
fun PageHeader(title: String, onClose: () -> Unit) {
    val back = LocalGlyphs.current.back
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 26.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier
                .size(56.dp)
                .clickable(interactionSource = null, indication = PressGlow(26.dp), role = Role.Button, onClick = onClose)
                .semantics { contentDescription = "Quay lại" }
                .drawBehind { drawCentered(back) }
        )
        BasicText(title, Modifier.semantics { heading() }, style = Texts.Title)
    }
}

/** Grey line above a group: a day, a letter, or the favorites. */
@Composable
fun GroupHeading(text: String, modifier: Modifier = Modifier, icon: ImageBitmap? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = Sizes.CardMargin + Sizes.RowInset, top = 14.dp, bottom = 8.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Spacer(Modifier.padding(end = 8.dp).size(20.dp).drawBehind { drawCentered(icon) })
        BasicText(text, style = Texts.Heading)
    }
}

/** A row of a rounded group. [lineStart] is where the line that parts it from the row above begins. */
fun Modifier.groupRow(place: Place, lineStart: Dp, color: Color = Colors.Card): Modifier = this
    .fillMaxWidth()
    .padding(horizontal = Sizes.CardMargin)
    .heightIn(min = Sizes.RowHeight)
    .background(color, groupShapes.getValue(place))
    .drawBehind { if (place == Place.Middle || place == Place.Last) drawTopLine(lineStart) }

private val groupShapes: Map<Place, Shape> = Sizes.CardCorner.let { r ->
    mapOf(
        Place.Only to RoundedCornerShape(r),
        Place.First to RoundedCornerShape(topStart = r, topEnd = r),
        Place.Middle to RoundedCornerShape(0.dp),
        Place.Last to RoundedCornerShape(bottomStart = r, bottomEnd = r),
    )
}

fun DrawScope.drawTopLine(start: Dp) = drawLine(
    Colors.Line,
    Offset(start.toPx(), 0f),
    Offset(size.width - Sizes.RowInset.toPx(), 0f),
    strokeWidth = 1.dp.toPx(),
)

/** The green button. Its touch area is the whole end of the row, well beyond the circle. */
@Composable
fun CallButton(label: String, onClick: () -> Unit) {
    val glyph = LocalGlyphs.current.call
    val view = LocalView.current
    Spacer(
        Modifier
            .size(Sizes.RowHeight)
            .clickable(
                interactionSource = null,
                indication = PressGlow(Sizes.CallCircle / 2),
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    onClick()
                },
            )
            .semantics { contentDescription = label }
            .drawBehind {
                drawCircle(Colors.Call, radius = Sizes.CallCircle.toPx() / 2)
                drawCentered(glyph)
            }
    )
}

/** Full-width green button for the main action of a page. */
@Composable
fun WideButton(text: String, onClick: () -> Unit) {
    BasicText(
        text,
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .background(Colors.Call)
            .padding(vertical = 17.dp),
        style = Texts.Button,
    )
}

fun DrawScope.drawCentered(image: ImageBitmap, alpha: Float = 1f) =
    drawImage(image, Offset((size.width - image.width) / 2, (size.height - image.height) / 2), alpha)

/** Fades a scrolling card into the background where more content is hidden. Values run from 0 to 1. */
fun Modifier.fadeEdges(top: () -> Float = { 0f }, bottom: () -> Float = { 0f }): Modifier = drawWithCache {
    val height = 28.dp.toPx()
    val area = Size(size.width, height)
    val clear = Colors.Background.copy(alpha = 0f)
    val fromTop = Brush.verticalGradient(listOf(Colors.Background, clear), 0f, height)
    val toBottom = Brush.verticalGradient(listOf(clear, Colors.Background), 0f, height)
    onDrawWithContent {
        drawContent()
        drawRect(fromTop, size = area, alpha = top().coerceIn(0f, 1f))
        translate(top = size.height - height) {
            drawRect(toBottom, size = area, alpha = bottom().coerceIn(0f, 1f))
        }
    }
}

/** Marks a round button while it is held down. */
data class PressGlow(private val radius: Dp) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressGlowNode(interactionSource, radius)
}

private class PressGlowNode(
    private val source: InteractionSource,
    private val radius: Dp,
) : Modifier.Node(), DrawModifierNode {
    private val glow = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collectLatest {
                when (it) {
                    is PressInteraction.Press -> glow.animateTo(1f, tween(60))
                    is PressInteraction.Release, is PressInteraction.Cancel -> glow.animateTo(0f, tween(300))
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (glow.value > 0f) drawCircle(Colors.Glow, radius.toPx(), alpha = glow.value)
    }
}
