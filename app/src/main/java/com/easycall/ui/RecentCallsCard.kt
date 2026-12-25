package com.easycall.ui

import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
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
import com.easycall.data.Face
import com.easycall.data.Place
import com.easycall.data.Portrait
import com.easycall.data.RecentCall
import com.easycall.data.Saving
import com.easycall.data.placeOf
import kotlin.math.max

/**
 * The newest calls: the very last one on a large card in color, the others below, one rounded group per day.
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
    key(newest.id) { NewestCall(newest, onCall = { onCall(newest) }, onSave = { onSave(newest) }) }
    for (day in days) key(day.label) {
        val calls = day.calls - newest
        when {
            calls.isEmpty() -> {}
            day == days.first() -> Spacer(Modifier.height(8.dp)) // The card above already says which day it is.
            else -> GroupHeading(day.label)
        }
        calls.forEachIndexed { index, call ->
            key(call.id) { CallRow(call, placeOf(index, calls.size), onCall = { onCall(call) }, onSave = { onSave(call) }) }
        }
    }
}

private const val CallRowId = "call"

private val HeroButton = 60.dp

/** The head of a drawn figure may look out of the large card by as much as this. */
private val HeadRoom = 12.dp

/** How large a drawn figure is, whose shoulders end where the words begin. Hers is the tallest, because of her bun. */
private fun Face.heroSize(width: Dp) = width * if (this == Face.Mother) 1.02f else 1.1f

@Composable
private fun NewestCall(call: RecentCall, onCall: () -> Unit, onSave: () -> Unit) {
    val density = LocalDensity.current
    val glyphs = LocalGlyphs.current
    val portrait = call.portrait
    val drawn = portrait.photo == null && portrait.face != null
    // Large letters need the room of the picture.
    val card = with(density) { LocalWindowInfo.current.containerSize.width.toDp() } - Sizes.Margin * 2
    val pictureWidth = minOf(card * 0.32f, 124.dp) * (if (drawn) 1f else 0.78f) / max(1f, density.fontScale)
    val blend = if (call.kind == CallKind.Missed) Colors.NewestMissed else Colors.Newest
    Row(
        Modifier
            .layoutId(CallRowId)
            .padding(horizontal = Sizes.Margin)
            .fillMaxWidth()
            .heroCard(blend, figure = portrait.face?.takeIf { drawn }, pictureWidth)
            .padding(top = HeadRoom)
            .heightIn(min = 110.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (drawn) Spacer(Modifier.width(pictureWidth)) else HeroPicture(portrait, pictureWidth)
        Column(Modifier.weight(1f).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(call.moment, Modifier.weight(1f, fill = false), style = Texts.HeroDetail)
                if (call.simSlot != null) SimBadge(call.simSlot, Color.White, ink = blend.deep)
            }
            HeroName(call.title, width = card - pictureWidth - HeroButton - 24.dp)
            FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KindIcon(call.kind, Color.White)
                    DetailText(call, Texts.HeroDetail)
                }
                when (call.saving) {
                    Saving.Possible -> SaveButton(call.who, Color.White, blend.deep, onSave)
                    Saving.Done -> BasicText("Đã lưu", Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = Texts.HeroDetail)
                    null -> {}
                }
            }
        }
        if (call.number != null) {
            Spacer(
                Modifier
                    .padding(start = 4.dp)
                    .size(HeroButton + 20.dp)
                    .onCall(onCall)
                    .semantics { contentDescription = "Gọi ${call.who}" }
                    .drawBehind {
                        val side = HeroButton.toPx()
                        drawRoundRect(Color.White, Offset((size.width - side) / 2, (size.height - side) / 2), Size(side, side), CornerRadius(side * CORNER))
                        drawIcon(glyphs.largeCall, Colors.CallSign)
                    }
            )
        } else {
            Spacer(Modifier.width(16.dp))
        }
    }
}

/** The colored card, with the drawn [figure] standing in its left corner and looking out at the top. */
@Composable
private fun Modifier.heroCard(blend: Blend, figure: Face?, width: Dp): Modifier {
    val pictures = LocalPictures.current
    val density = LocalDensity.current
    val somebody = figure?.let { pictures.face(it, with(density) { it.heroSize(width).roundToPx() }) }
    return drawWithCache {
        val top = HeadRoom.toPx()
        val corner = CornerRadius(Sizes.CardCorner.toPx())
        val card = Path().apply { addRoundRect(RoundRect(Rect(0f, top, size.width, size.height), corner)) }
        // The same corners below, but nothing to stop the head above.
        val room = Path().apply { addRoundRect(RoundRect(Rect(0f, -size.height, size.width, size.height), corner)) }
        // Deep from where the words begin, so that these are easy to read.
        val color = Brush.linearGradient(
            0f to blend.bright, 0.42f to blend.deep, 1f to blend.deep,
            start = Offset(0f, top), end = Offset(size.width, size.height),
        )
        val light = Color.White.copy(alpha = 0.13f)
        onDrawBehind {
            clipPath(card) {
                drawRect(color)
                drawCircle(light, 96.dp.toPx(), Offset(64.dp.toPx(), top + 56.dp.toPx()))
                drawCircle(light.copy(alpha = 0.07f), 112.dp.toPx(), Offset(size.width - 60.dp.toPx(), size.height + 34.dp.toPx()))
            }
            if (somebody != null) clipPath(room) { drawImage(somebody, Offset(-3.dp.toPx(), size.height - somebody.height)) }
        }
    }
}

/** For everybody who is not a drawn figure: the photo, the initials, or a sign for a stranger. */
@Composable
private fun HeroPicture(portrait: Portrait, width: Dp) {
    val density = LocalDensity.current
    val side = minOf(76.dp, width - 8.dp)
    val pixels = with(density) { side.roundToPx() }
    val photo = photoOf(portrait.photo, pixels, pixels, corner = (pixels * CORNER).toInt())
    Box(
        Modifier
            .width(width)
            .padding(start = 6.dp)
            .clearAndSetSemantics {}
            .drawBehind {
                val corner = Offset((size.width - pixels) / 2, (size.height - pixels) / 2)
                val radius = CornerRadius(pixels * CORNER)
                val picture = photo?.value
                val shape = Size(pixels.toFloat(), pixels.toFloat())
                if (picture != null) drawImage(picture, corner) else drawRoundRect(Color.White.copy(alpha = 0.22f), corner, shape, radius)
                if (picture != null) drawRoundRect(Color.White, corner, shape, radius, style = Stroke(2.5.dp.toPx()))
                if (picture == null && portrait.initials == null) icon(PERSON, side * 0.6f)
            },
        Alignment.Center,
    ) {
        // Not in the way of a photo, which may take a moment to be read.
        if (portrait.initials != null && photo?.value == null) {
            val letters = Texts.Initials.copy(fontSize = with(density) { (side * 0.4f).toSp() })
            BasicText(portrait.initials, style = letters, maxLines = 1, softWrap = false)
        }
    }
}

/** Written as large as it can be, on two lines if they are needed. */
@Composable
private fun HeroName(name: String, width: Dp) {
    val density = LocalDensity.current
    val style = Texts.HeroName
    val letters = LocalFontFamilyResolver.current.resolve(style.fontFamily, style.fontWeight!!).value as Typeface
    val (lines, size) = remember(name, density, width, letters) {
        val largest = with(density) { style.fontSize.toDp().value }
        fitName(name, width.value, one = largest, two = largest * 0.94f, widthsIn(letters, style), smallest = 16f)
    }
    val fontSize = with(density) { size.dp.toSp() }
    BasicText(
        lines.joinToString("\n"),
        style = style.copy(fontSize = fontSize, lineHeight = fontSize * 1.24f),
        maxLines = lines.size,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Ends with a bin instead of the green button when [onRemove] is given. */
@Composable
fun CallRow(
    call: RecentCall,
    place: Place,
    onCall: () -> Unit,
    onSave: () -> Unit,
    saving: Saving? = call.saving,
    onRemove: (() -> Unit)? = null,
) {
    val missed = call.kind == CallKind.Missed
    val detail = if (missed) Texts.Detail.copy(color = Colors.Alert) else Texts.Detail
    Row(
        Modifier.layoutId(CallRowId).groupRow(place, lineStart = Sizes.NameStart),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(call.portrait, Modifier.padding(start = Sizes.Inset, end = Sizes.NameStart - Sizes.Inset - Sizes.Avatar))
        val title = @Composable { modifier: Modifier ->
            BasicText(
                call.title, modifier,
                style = if (missed) Texts.Name.copy(color = Colors.Alert) else Texts.Name,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        val what = @Composable { modifier: Modifier ->
            Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                KindIcon(call.kind, colorOf(call.kind))
                DetailText(call, detail)
            }
        }
        val sim = @Composable {
            if (call.simSlot != null) SimBadge(call.simSlot, if (call.simSlot == 1) Colors.Sim1 else Colors.Sim2, ink = Color.White)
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
                        SaveButton(call.who, Colors.Inset, Colors.Text, onSave)
                    } else {
                        // About as wide as the button it takes the place of, so that the number stays as it is.
                        BasicText("Đã lưu", Modifier.padding(horizontal = 10.dp, vertical = 10.dp), style = Texts.Detail)
                    }
                },
            )
            Column(Modifier.padding(start = 8.dp), Arrangement.spacedBy(4.dp), Alignment.End) {
                BasicText(call.time, style = detail)
                sim()
            }
        }
        when {
            onRemove != null -> RemoveButton("Xoá cuộc gọi của ${call.who}, ${call.moment}", onRemove)
            call.number != null -> CallButton("Gọi ${call.who}", onCall)
            else -> NoCallButton()
        }
    }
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
