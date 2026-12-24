package com.easycall.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easycall.data.CallDay
import com.easycall.data.CallKind
import com.easycall.data.RecentCall
import com.easycall.data.Saving

/**
 * First card: the newest calls, one rounded group per day. The list is short, so all of it is laid
 * out at once; that also tells [split] how tall the card can get.
 */
@Composable
fun RecentCallsCard(
    days: List<CallDay>,
    scroll: ScrollState,
    split: SplitState,
    onCall: (RecentCall) -> Unit,
    onSave: (RecentCall) -> Unit,
) {
    val fade = with(LocalDensity.current) { 28.dp.toPx() }
    Column(
        Modifier
            .fadeEdges(top = { scroll.value / fade })
            .verticalScroll(scroll)
            .layout { measurable, constraints ->
                val content = measurable.measure(constraints)
                split.contentHeight = content.height
                layout(content.width, content.height) { content.place(0, 0) }
            }
            .padding(bottom = 15.dp), // The last row ends above the grip on the divider.
    ) {
        if (days.isEmpty()) EmptyNote("Chưa có cuộc gọi nào")
        for (day in days) key(day.label) {
            GroupHeading(day.label)
            Column(
                Modifier
                    .padding(horizontal = Sizes.CardMargin)
                    .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner))
            ) {
                day.calls.forEachIndexed { index, call ->
                    key(call.id) { CallRow(call, hasLine = index > 0, onCall, onSave) }
                }
            }
        }
    }
}

@Composable
private fun CallRow(
    call: RecentCall,
    hasLine: Boolean,
    onCall: (RecentCall) -> Unit,
    onSave: (RecentCall) -> Unit,
) {
    val glyph = LocalGlyphs.current.of(call.kind)
    val missed = call.kind == CallKind.Missed
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .drawBehind { if (hasLine) drawTopLine(start = Sizes.RowInset) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.padding(start = 14.dp, end = 12.dp).size(28.dp).drawBehind { drawCentered(glyph) })
        val texts = @Composable {
            Column(Modifier.padding(vertical = 10.dp)) {
                BasicText(call.title, style = Texts.Name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                BasicText(call.detail, style = if (missed) Texts.DetailAlert else Texts.Detail)
            }
        }
        when (call.saving) {
            null -> Box(Modifier.weight(1f)) { texts() }
            Saving.Possible -> Beside(Modifier.weight(1f), texts) { SaveButton(call.who) { onSave(call) } }
            Saving.Done -> Beside(Modifier.weight(1f), texts) {
                // As wide as the button it takes the place of, so that the number stays as it is.
                BasicText("Đã lưu", Modifier.padding(horizontal = 11.dp, vertical = 10.dp), style = Texts.Detail)
            }
        }
        Column(
            Modifier.padding(start = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.End,
        ) {
            BasicText(call.time, style = if (missed) Texts.DetailAlert else Texts.Detail)
            if (call.simSlot != null) SimBadge(call.simSlot)
        }
        if (call.number != null) {
            CallButton("Gọi ${call.who}") { onCall(call) }
        } else {
            Spacer(Modifier.width(Sizes.RowHeight))
        }
    }
}

/**
 * Puts [extra] a little behind the [texts], at the same place in every row. Where it is tight the
 * texts shrink a bit, and when that is not enough, as with very large letters, it goes below them.
 */
@Composable
private fun Beside(modifier: Modifier, texts: @Composable () -> Unit, extra: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val longestNumber = remember(measurer) { measurer.measure("0000 0000 000", Texts.Name).size.width }
    Layout(listOf(texts, extra), modifier) { (textsPart, extraPart), constraints ->
        val behind = extraPart.single().measure(Constraints())
        val room = constraints.maxWidth - behind.width
        val wanted = maxOf(textsPart.single().maxIntrinsicWidth(Constraints.Infinity), longestNumber)
        val scale = minOf(1f, room.toFloat() / wanted)
        if (scale >= 0.8f) {
            val front = textsPart.single().measure(Constraints(maxWidth = wanted))
            val height = maxOf(front.height, behind.height)
            val end = minOf(wanted, room)
            layout(constraints.maxWidth, height) {
                front.placeWithLayer(0, (height - front.height) / 2) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                behind.place(end + minOf((room - end) / 2, 12.dp.roundToPx()), (height - behind.height) / 2)
            }
        } else {
            val front = textsPart.single().measure(Constraints(maxWidth = constraints.maxWidth))
            val top = front.height - 10.dp.roundToPx()
            layout(constraints.maxWidth, top + behind.height) {
                front.place(0, 0)
                behind.place(-SaveMargin.roundToPx(), top) // The visible button starts where the texts start.
            }
        }
    }
}

/** Its touch area reaches well beyond the visible button. */
@Composable
private fun SaveButton(number: String, onClick: () -> Unit) {
    val view = LocalView.current
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    BasicText(
        "Lưu",
        Modifier
            .clickable(touches, indication = null, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            }
            .semantics { contentDescription = "Lưu $number vào danh bạ" }
            .padding(horizontal = SaveMargin, vertical = 12.dp)
            .background(if (pressed) Colors.Arrow else Colors.Line, CircleShape)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        style = Texts.SmallButton,
    )
}

private val SaveMargin = 6.dp

/** A little SIM card with its number, as in Samsung's call list. */
@Composable
private fun SimBadge(slot: Int) {
    val side = with(LocalDensity.current) { 20.sp.toDp() }
    SimCard(slot, side, Texts.Badge) { drawPath(it, if (slot == 1) Colors.Sim1 else Colors.Sim2) }
}

/** [draw] gets the outline of the card. */
@Composable
fun SimCard(slot: Int, side: Dp, style: TextStyle, draw: DrawScope.(Path) -> Unit) {
    BasicText(
        slot.toString(),
        Modifier
            .size(side)
            .drawWithCache {
                val card = PathParser().parsePathString(SIM_CARD).toPath()
                card.transform(Matrix().apply { scale(size.width / 20f, size.height / 20f) })
                onDrawBehind { draw(card) }
            }
            .wrapContentSize()
            .clearAndSetSemantics { contentDescription = "SIM $slot" },
        style = style,
    )
}

@Composable
fun EmptyNote(text: String) {
    BasicText(text, Modifier.padding(horizontal = 26.dp, vertical = 24.dp), style = Texts.Body)
}

fun DrawScope.drawTopLine(start: Dp) = drawLine(
    Colors.Line,
    Offset(start.toPx(), 0f),
    Offset(size.width - Sizes.RowInset.toPx(), 0f),
    strokeWidth = 1.dp.toPx(),
)

/** On a 20 × 20 grid. */
private const val SIM_CARD =
    "M4.5,0H14.5L20,5.5V15.5a4.5,4.5 0 0 1 -4.5,4.5H4.5a4.5,4.5 0 0 1 -4.5,-4.5V4.5a4.5,4.5 0 0 1 4.5,-4.5z"
