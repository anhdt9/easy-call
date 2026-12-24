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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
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
import com.easycall.data.Place
import com.easycall.data.RecentCall
import com.easycall.data.Saving
import com.easycall.data.placeOf

/**
 * First card: the newest calls, one rounded group per day. [shown] of them are in sight, the others
 * have to be scrolled to. The list is short, so all of it is laid out at once; that also tells [split]
 * where each call ends.
 */
@Composable
fun RecentCallsCard(
    days: List<CallDay>,
    shown: Int,
    scroll: ScrollState,
    split: SplitState,
    modifier: Modifier,
    onCall: (RecentCall) -> Unit,
    onSave: (RecentCall) -> Unit,
) {
    val fade = with(LocalDensity.current) { 28.dp.toPx() }
    Layout(
        content = {
            if (days.isEmpty()) EmptyNote("Chưa có cuộc gọi nào")
            for (day in days) key(day.label) {
                GroupHeading(day.label)
                day.calls.forEachIndexed { index, call ->
                    key(call.id) { CallRow(call, placeOf(index, day.calls.size), onCall, onSave) }
                }
            }
        },
        modifier.fadeEdges(top = { scroll.value / fade }).verticalScroll(scroll),
    ) { parts, constraints ->
        val placed = parts.map { it.measure(constraints.copy(minHeight = 0)) }
        val ends = placed.runningFold(0) { end, part -> end + part.height }.drop(1)
        val height = ends.lastOrNull() ?: 0
        val visible = split.fit(ends.filterIndexed { i, _ -> parts[i].layoutId == CallRowId }, height, shown)
        // The card goes on behind the contacts, so the last call needs that much space below it to come into sight.
        layout(constraints.maxWidth, height + constraints.minHeight - visible) {
            // Only what is in sight. The rest would still be found, and called, by a screen reader.
            val from = scroll.value
            val to = from + split.top
            placed.forEachIndexed { i, part ->
                val start = ends[i] - part.height
                if (start < to && ends[i] > from) part.place(0, start)
            }
        }
    }
}

private const val CallRowId = "call"

@Composable
private fun CallRow(
    call: RecentCall,
    place: Place,
    onCall: (RecentCall) -> Unit,
    onSave: (RecentCall) -> Unit,
) {
    val glyph = LocalGlyphs.current.of(call.kind)
    val missed = call.kind == CallKind.Missed
    Row(
        Modifier.layoutId(CallRowId).groupRow(place, lineStart = Sizes.RowInset),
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

/** On a 20 × 20 grid. */
private const val SIM_CARD =
    "M4.5,0H14.5L20,5.5V15.5a4.5,4.5 0 0 1 -4.5,4.5H4.5a4.5,4.5 0 0 1 -4.5,-4.5V4.5a4.5,4.5 0 0 1 4.5,-4.5z"
