package com.easycall.ui

import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easycall.data.ContactItem.Person
import com.easycall.data.phoneKey

private const val IN_A_ROW = 4
private val Gap = 7.dp
private val TileCorner = 25.dp

/** A drawn figure on a tile. */
val TileFace = 67.dp

/** The sign for calling, in its corner. */
private val CallSignSide = 28.dp

/** The largest letters for a name. */
private val Letters = 16.5.sp

/** Leaves room for a name on two lines. */
private fun Density.tileHeight(): Dp = 70.dp + Letters.toDp() * (LINE * 2)

/** What they take with the title above, and with the button for the keypad below, so that this covers nobody. */
fun Density.roomForOften(people: Int): Dp {
    val title = 18.dp + Texts.Section.lineHeight.toDp()
    val rows = (people + IN_A_ROW - 1) / IN_A_ROW
    return title + (tileHeight() + Gap) * rows + 78.dp
}

/** The people this phone talks with most, each on a colored tile. All of it is one button that calls. */
@Composable
fun OftenCard(people: List<Person>, onCall: (Person) -> Unit) {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize.width
    val width = with(density) { (window.toDp() - Sizes.Margin * 2 - Gap * (IN_A_ROW - 1)) / IN_A_ROW }
    val style = Texts.TileName
    val letters = LocalFontFamilyResolver.current.resolve(style.fontFamily, style.fontWeight!!).value as Typeface
    val widthOf = remember(letters) { widthsIn(letters, style) }
    val names = remember(people, density, width, letters) {
        val largest = with(density) { Letters.toDp().value }
        people.map { fitName(it.title, (width - 17.dp).value, one = largest, two = largest, widthOf) }
    }
    val endings = remember(people) { endingsOf(people) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Sizes.Margin), Arrangement.spacedBy(Gap)) {
        for (row in people.indices.chunked(IN_A_ROW)) Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
            for (i in row) Tile(people[i], names[i], endings[i], width, widthOf) { onCall(people[i]) }
        }
    }
}

/** The last digits of the number, for those who share their name with somebody else here. Null for all others. */
fun endingsOf(people: List<Person>): List<String?> {
    val names = people.groupingBy { it.title.lowercase() }.eachCount()
    return people.map { phoneKey(it.number).takeLast(3).takeIf { _ -> names.getValue(it.title.lowercase()) > 1 } }
}

@Composable
private fun Tile(
    person: Person,
    name: NameLines,
    ending: String?,
    width: Dp,
    widthOf: (String) -> Float,
    onCall: () -> Unit,
) {
    val density = LocalDensity.current
    val glyphs = LocalGlyphs.current
    val pictures = LocalPictures.current
    val portrait = person.portrait
    val blend = vivid[portrait.color.mod(vivid.size)]
    val height = density.tileHeight()
    val photo = with(density) { photoOf(portrait.photo, width.roundToPx(), height.roundToPx(), corner = 0) }
    val figure = portrait.face?.let { pictures.face(it, with(density) { TileFace.roundToPx() }) }
    Box(
        Modifier
            .width(width)
            .height(height)
            .onCall(onCall)
            .clearAndSetSemantics { contentDescription = "Gọi ${person.title}" + if (ending != null) ", số cuối $ending" else "" }
            .clip(RoundedCornerShape(TileCorner))
            .drawWithCache {
                // Deep behind the name, bright behind the person.
                val color = Brush.linearGradient(
                    0f to blend.deep, 0.3f to blend.deep, 1f to blend.bright,
                    start = Offset(size.width * 0.7f, 0f), end = Offset(size.width * 0.3f, size.height),
                )
                val shade = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.72f), 0.62f to Color.Transparent)
                val sign = CallSignSide.toPx()
                val corner = Offset(size.width - sign - 7.dp.toPx(), size.height - sign - 7.dp.toPx())
                onDrawBehind {
                    val picture = photo?.value
                    if (picture != null) {
                        drawImage(picture)
                        drawRect(shade)
                    } else {
                        drawRect(color)
                        drawCircle(Color.White.copy(alpha = 0.16f), 52.dp.toPx(), Offset(38.dp.toPx(), size.height - 18.dp.toPx()))
                        if (figure != null) drawImage(figure, Offset(3.dp.toPx(), size.height - figure.height))
                    }
                    drawRoundRect(Color.White, corner, Size(sign, sign), CornerRadius(sign * CORNER))
                    drawIcon(glyphs.smallCall, Colors.CallSign, corner + Offset(sign / 2, sign / 2))
                }
            },
    ) {
        val size = with(density) { name.size.dp.toSp() }
        BasicText(
            name.lines.joinToString("\n"),
            Modifier.padding(start = 11.dp, end = 2.dp, top = 8.dp),
            style = Texts.TileName.copy(fontSize = size, lineHeight = size * LINE),
            maxLines = name.lines.size,
            overflow = TextOverflow.Ellipsis,
        )
        val below = Modifier.align(Alignment.BottomStart)
        if (ending != null) {
            // Of two people with one name even the drawn figure is the same. Only the number tells them apart.
            BasicText(
                "…$ending",
                below.padding(7.dp).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(9.dp)).padding(horizontal = 6.dp, vertical = 3.dp),
                style = Texts.TileName.copy(fontSize = with(density) { 14.dp.toSp() }),
            )
        } else if (portrait.face == null && portrait.initials != null && photo?.value == null) {
            // As large as they can be next to the sign for calling.
            val room = width - 11.dp - CallSignSide - 13.dp
            val large = with(density) { minOf(27.dp, room / widthOf(portrait.initials)).toSp() }
            BasicText(
                portrait.initials, below.padding(start = 11.dp, bottom = 7.dp),
                style = Texts.Initials.copy(fontSize = large), maxLines = 1, softWrap = false,
            )
        }
    }
}
