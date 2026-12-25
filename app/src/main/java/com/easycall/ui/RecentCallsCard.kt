package com.easycall.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.easycall.Part
import com.easycall.data.CallDay
import com.easycall.data.CallKind
import com.easycall.data.Place
import com.easycall.data.RecentCall
import com.easycall.data.Saving
import com.easycall.data.placeOf

/**
 * The newest calls, one rounded group per day. The very last one looks like the others, but on a card in color.
 * [shown] of them are in sight, the rest has to be scrolled to. The list is short, so all of it is laid out at
 * once; that also tells [split] where each call ends.
 */
@Composable
fun RecentCallsCard(
    days: Part<List<CallDay>>,
    shown: Int,
    scroll: ScrollState,
    split: SplitState,
    modifier: Modifier,
    onAllow: () -> Unit,
    onCall: (RecentCall) -> Unit,
    onSave: (RecentCall) -> Unit,
) {
    Layout(
        content = {
            if (days is Part.Ready && days.value.isNotEmpty()) Calls(days.value, onCall, onSave) else CallsMissing(days, onAllow)
        },
        modifier.fadeEdges(above = { scroll.value }).verticalScroll(scroll),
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

/** Says why there are none. */
@Composable
fun CallsMissing(calls: Part<*>, onAllow: () -> Unit) = when (calls) {
    Part.Loading -> Notice("Đang mở…")
    Part.NotAllowed -> Notice("Easy Call chưa được xem các cuộc gọi gần đây.", "Cho phép", onAllow)
    Part.Failed -> Notice("Chưa đọc được các cuộc gọi. Đang thử lại…")
    is Part.Ready -> Notice("Chưa có cuộc gọi nào")
}

@Composable
private fun Calls(days: List<CallDay>, onCall: (RecentCall) -> Unit, onSave: (RecentCall) -> Unit) {
    val newest = days.first().calls.first()
    for (day in days) key(day.label) {
        val calls = day.calls - newest
        GroupHeading(day.label, belowTitle = day == days.first())
        if (day == days.first()) {
            val blend = if (newest.kind == CallKind.Missed) Colors.NewestMissed else Colors.Newest
            key(newest.id) { CallRow(newest, Place.Only, onCall = { onCall(newest) }, onSave = { onSave(newest) }, blend = blend) }
            if (calls.isNotEmpty()) Spacer(Modifier.height(8.dp))
        }
        calls.forEachIndexed { index, call ->
            key(call.id) { CallRow(call, placeOf(index, calls.size), onCall = { onCall(call) }, onSave = { onSave(call) }) }
        }
    }
}

private const val CallRowId = "call"

/** While calls are being removed: the whole row can be [chosen], to go together with others, or go alone by the touch of a bin. */
class Removal(val chosen: Boolean, val onChoose: (Boolean) -> Unit, val onRemove: () -> Unit)

/**
 * For [removal] it has a mark in the place of the picture, and a bin in that of the green button. With a [blend] it is
 * a card in that color, and everything on it white.
 */
@Composable
fun CallRow(
    call: RecentCall,
    place: Place,
    onCall: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saving: Saving? = call.saving,
    removal: Removal? = null,
    blend: Blend? = null,
) {
    val ink = if (blend != null) Color.White else if (call.kind == CallKind.Missed) Colors.Alert else null
    val name = if (ink != null) Texts.Name.copy(color = ink) else Texts.Name
    val detail = if (ink != null) Texts.Detail.copy(color = ink) else Texts.Detail
    Row(
        modifier
            .layoutId(CallRowId)
            .then(if (removal == null) Modifier else Modifier.toggles(removal.chosen, Role.Checkbox, removal.onChoose))
            .then(if (blend == null) Modifier.groupRow(place, lineStart = Sizes.NameStart) else Modifier.cardIn(blend)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val beforeName = Modifier.padding(start = Sizes.Inset, end = Sizes.NameStart - Sizes.Inset - Sizes.Avatar)
        if (removal == null) Avatar(call.portrait, beforeName) else Mark(removal.chosen, beforeName)
        val title = @Composable { modifier: Modifier ->
            BasicText(
                call.title, modifier,
                style = name,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        val what = @Composable { modifier: Modifier ->
            Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                KindIcon(call.kind, if (blend != null) Color.White else colorOf(call.kind))
                DetailText(call, detail)
            }
        }
        val sim = @Composable {
            when {
                call.simSlot == null -> {}
                blend != null -> SimBadge(call.simSlot, Color.White, ink = blend.deep)
                else -> SimBadge(call.simSlot, if (call.simSlot == 1) Colors.Sim1 else Colors.Sim2, ink = Color.White)
            }
        }
        if (saving == null) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Row {
                    title(Modifier.weight(1f).alignByBaseline())
                    BasicText(call.time, Modifier.padding(start = 8.dp).alignByBaseline(), style = detail)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    what(Modifier.weight(1f).padding(end = 7.dp))
                    sim()
                }
            }
        } else {
            Beside(
                Modifier.weight(1f),
                texts = {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        title(Modifier)
                        what(Modifier)
                    }
                },
                extra = {
                    if (saving == Saving.Possible) {
                        SaveButton(call.who, if (blend != null) Color.White else Colors.Inset, blend?.deep ?: Colors.Text, onSave)
                    } else {
                        // About as wide as the button it takes the place of, so that the number stays as it is.
                        BasicText("Đã lưu", Modifier.padding(horizontal = 10.dp, vertical = 10.dp), style = if (blend != null) detail else Texts.Detail)
                    }
                },
            )
            Column(Modifier.padding(start = 8.dp), Arrangement.spacedBy(4.dp), Alignment.End) {
                BasicText(call.time, style = detail)
                sim()
            }
        }
        when {
            removal != null -> RemoveButton("Xoá cuộc gọi của ${call.who}, ${call.moment}", removal.onRemove)
            call.number != null -> CallButton("Gọi ${call.who}", inWhite = blend != null, onCall)
            else -> NoCallButton()
        }
    }
}

/** As large as a row of a group, but a card of its own. Deep from where the words begin, so that these are easy to read. */
private fun Modifier.cardIn(blend: Blend): Modifier = this
    .fillMaxWidth()
    .padding(horizontal = Sizes.Margin)
    .heightIn(min = Sizes.RowHeight)
    .drawWithCache {
        val color = Brush.horizontalGradient(0f to blend.bright, 0.3f to blend.deep, 1f to blend.deep)
        val corner = CornerRadius(Sizes.CardCorner.toPx())
        onDrawBehind { drawRoundRect(color, cornerRadius = corner) }
    }

/** Whether a row is chosen: a ring, or a blue circle with a hook. As wide as a picture. */
@Composable
private fun Mark(chosen: Boolean, modifier: Modifier) {
    val hook = LocalGlyphs.current.chosen
    Spacer(
        modifier.size(Sizes.Avatar).drawBehind {
            if (chosen) {
                drawCircle(Colors.Accent.deep, 15.dp.toPx())
                drawIcon(hook, Color.White)
            } else {
                drawCircle(Colors.Hint, 14.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
        }
    )
}

/** On one line if possible, and if need be in fewer words. */
@Composable
private fun DetailText(call: RecentCall, style: TextStyle) = Layout({
    BasicText(call.detail, style = style)
    BasicText(call.brief, style = style)
}) { (detail, brief), constraints ->
    val fits = detail.maxIntrinsicWidth(Constraints.Infinity) <= constraints.maxWidth
    val text = (if (fits) detail else brief).measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(text.width, text.height) { text.place(0, 0) }
}

private fun colorOf(kind: CallKind): Color = when (kind) {
    CallKind.Incoming -> Colors.Incoming
    CallKind.Outgoing -> Colors.Outgoing
    CallKind.Missed, CallKind.Blocked -> Colors.Alert
    CallKind.Rejected -> Colors.Rejected
    CallKind.Voicemail, CallKind.AnsweredElsewhere, CallKind.Unknown -> Colors.Dim
}

/** In front of the words that say the same. */
@Composable
private fun KindIcon(kind: CallKind, color: Color) {
    val icon = LocalGlyphs.current.of(kind)
    Spacer(Modifier.padding(end = 5.dp).size(18.dp).drawBehind { drawIcon(icon, color) })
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
private fun SaveButton(number: String, color: Color, ink: Color, onClick: () -> Unit) {
    val view = LocalView.current
    BasicText(
        "Lưu",
        Modifier
            .clickable(interactionSource = null, indication = Springy, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            }
            .semantics { contentDescription = "Lưu $number vào danh bạ" }
            .padding(horizontal = SaveMargin, vertical = 10.dp)
            .background(color, CircleShape)
            .padding(horizontal = 13.dp, vertical = 6.dp),
        style = Texts.SmallButton.copy(color = ink),
    )
}

private val SaveMargin = 6.dp

/** A little SIM card with its number, as in Samsung's call list. */
@Composable
private fun SimBadge(slot: Int, color: Color, ink: Color) {
    val side = with(LocalDensity.current) { 18.sp.toDp() }
    SimCard(slot, side, Texts.Badge.copy(color = ink)) { drawPath(it, color) }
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

/** On a 20 × 20 grid. */
private const val SIM_CARD =
    "M4.5,0H14.5L20,5.5V15.5a4.5,4.5 0 0 1 -4.5,4.5H4.5a4.5,4.5 0 0 1 -4.5,-4.5V4.5a4.5,4.5 0 0 1 4.5,-4.5z"
