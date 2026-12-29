package com.easycall.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import com.easycall.data.RecentCall
import com.easycall.data.Saving
import com.easycall.data.TODAY

/**
 * The newest calls, a card for each day. The very last one looks like the others, but has a ground of its own.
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
        // The calls go on behind the contacts, so the last call needs that much space below it to come into sight.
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
        // Nobody has to be told that the newest calls are from today.
        if (day != days.first() || day.label != TODAY) GroupHeading(day.label, belowTitle = day == days.first())
        for (call in day.calls) key(call.id) {
            CallRow(
                call, call.plain, onCall = { onCall(call) }, onSave = { onSave(call) },
                isFirst = call == day.calls.first(), isLast = call == day.calls.last(), isNewest = call == newest,
            )
        }
    }
}

private const val CallRowId = "call"

/** A number stays on one line with what it counts. */
private val numberBefore = Regex("(\\d) ")

/** While calls are being removed: the whole row can be [chosen], to go together with others, or go alone by the touch of a bin. */
class Removal(val chosen: Boolean, val onChoose: (Boolean) -> Unit, val onRemove: () -> Unit)

/**
 * In front is the sign for what happened, behind the name the time and the SIM. Below the name is [more]: the first of these
 * texts for which there is room. For [removal] the row has a mark in the place of the sign, and a bin in that of the
 * green one. The [isFirst] and the [isLast] of a day are the ends of its card.
 */
@Composable
fun CallRow(
    call: RecentCall,
    vararg more: String?,
    onCall: () -> Unit,
    onSave: () -> Unit,
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    saving: Saving? = call.saving,
    removal: Removal? = null,
    isNewest: Boolean = false,
) {
    val isMissed = call.kind == CallKind.Missed
    val time = if (isMissed) Texts.Detail.copy(color = Colors.Alert) else Texts.Detail
    val timeAside = lettersAcross() >= 300 // Otherwise it would leave too little to the name.
    Row(
        modifier
            .layoutId(CallRowId)
            .then(if (removal == null) Modifier else Modifier.toggles(removal.chosen, Role.Checkbox, removal.onChoose))
            .row()
            .inCard(isFirst, isLast, if (isNewest) Colors.Inset else Colors.Card),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val inFront = Modifier.padding(start = 18.dp, end = 14.dp)
        if (removal == null) KindSign(call, inFront) else Mark(removal.chosen, inFront.size(28.dp), radius = 13.dp)
        val texts = @Composable {
            Column(Modifier.padding(vertical = 8.dp)) {
                BasicText(call.title, style = Texts.Name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val details = if (timeAside) more.filterNotNull() else more.map { listOfNotNull(call.time, it).joinToString(" · ") }
                if (details.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    val style = if (timeAside) Texts.Detail else time
                    FirstToFit(details.map { it.replace(numberBefore, "$1\u00A0") }, style, Modifier.weight(1f, fill = false))
                    if (!timeAside && call.simSlot != null) SimBadge(call.simSlot, Modifier.padding(start = 7.dp))
                }
            }
        }
        if (saving == null) {
            Box(Modifier.weight(1f)) { texts() }
        } else {
            Beside(Modifier.weight(1f), texts) {
                // Both about as wide, so that the number stays as it is.
                if (saving == Saving.Possible) SaveButton(call.who, if (isNewest) Colors.InsetHeld else Colors.Inset, onSave)
                else BasicText("Đã lưu", Modifier.padding(horizontal = 10.dp, vertical = 10.dp), style = Texts.Detail)
            }
        }
        if (timeAside) Column(Modifier.padding(start = 6.dp), Arrangement.spacedBy(3.dp), Alignment.End) {
            BasicText(call.time, style = time)
            if (call.simSlot != null) SimBadge(call.simSlot)
        }
        when {
            removal != null -> RemoveButton("Xoá cuộc gọi của ${call.who}, ${call.moment}", removal.onRemove)
            call.number != null -> CallButton("Gọi ${call.who}", onCall)
            else -> NoCallButton()
        }
    }
}

/** An arrow to this phone or away from it, gray where nobody answered, or what else became of the call. The rarest kinds have none. */
@Composable
private fun KindSign(call: RecentCall, modifier: Modifier) {
    val signs = LocalGlyphs.current
    val sign = when (call.kind) {
        CallKind.Incoming -> signs.incoming to Colors.Incoming
        CallKind.Outgoing -> signs.outgoing to if (call.isAnswered) Colors.Call else Colors.Dim
        CallKind.Missed -> signs.missed to Colors.Alert
        CallKind.Rejected -> signs.rejected to Colors.TurnedAway
        CallKind.Blocked -> signs.blocked to Colors.TurnedAway
        else -> null
    }
    val side = with(LocalDensity.current) { signs.incoming.width.toDp() }
    val said = if (sign == null) Modifier else Modifier.semantics { contentDescription = call.words }
    Spacer(modifier.size(side).then(said).drawBehind { sign?.let { (icon, color) -> drawIcon(icon, color) } })
}

/** Whether a row is chosen: a ring, or a blue circle with a hook. As wide as a picture. */
@Composable
fun Mark(chosen: Boolean, modifier: Modifier, radius: Dp = 15.dp) {
    val hook = LocalGlyphs.current.chosen
    Spacer(
        modifier.size(Sizes.Avatar).drawBehind {
            if (chosen) {
                drawCircle(Colors.Accent, radius.toPx())
                drawIcon(hook, Color.White)
            } else {
                drawCircle(Colors.Hint, (radius - 1.dp).toPx(), style = Stroke(2.dp.toPx()))
            }
        }
    )
}

/** The first of the [texts] that stays on one line here, or else the last one. */
@Composable
private fun FirstToFit(texts: List<String>, style: TextStyle, modifier: Modifier) =
    Layout({ for (text in texts) BasicText(text, style = style) }, modifier) { parts, constraints ->
        val fitting = parts.find { it.maxIntrinsicWidth(Constraints.Infinity) <= constraints.maxWidth } ?: parts.last()
        val text = fitting.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(text.width, text.height) { text.place(0, 0) }
    }

/**
 * Puts [extra] behind the [texts], at the end. Where it is tight for a number the texts shrink a bit, and when that is
 * not enough, as with very large letters, it goes below them.
 */
@Composable
private fun Beside(modifier: Modifier, texts: @Composable () -> Unit, extra: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val longestNumber = remember(measurer, Texts) { measurer.measure("0000 0000 000", Texts.Name).size.width }
    Layout(listOf(texts, extra), modifier) { (textsPart, extraPart), constraints ->
        val behind = extraPart.single().measure(Constraints())
        val room = constraints.maxWidth - behind.width
        val scale = minOf(1f, room.toFloat() / longestNumber)
        if (scale >= 0.8f) {
            val front = textsPart.single().measure(Constraints(maxWidth = maxOf(room, longestNumber)))
            val height = maxOf(front.height, behind.height)
            layout(constraints.maxWidth, height) {
                front.placeWithLayer(0, (height - front.height) / 2) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                behind.place(room, (height - behind.height) / 2)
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
private fun SaveButton(number: String, color: Color, onClick: () -> Unit) {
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
        style = Texts.SmallButton,
    )
}

private val SaveMargin = 6.dp

/** A little SIM card with its number, as in Samsung's call list. */
@Composable
private fun SimBadge(slot: Int, modifier: Modifier = Modifier) {
    val side = with(LocalDensity.current) { 17.sp.toDp() }
    Box(modifier) { SimCard(slot, side, Texts.Badge.copy(color = Color.White)) { drawPath(it, Colors.Accent) } }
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
