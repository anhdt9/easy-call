package com.easycall.ui

import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easycall.data.ContactItem.Person
import com.easycall.data.phoneKey

private const val IN_A_ROW = 4
private val Gap = 8.dp
private val RowGap = 10.dp

/** Around all of them, on their own ground. */
private val Inside = 10.dp
private val Above = 8.dp
private val TitleInside = 8.dp
private val BelowTitle = 12.dp

/** A picture. */
val TileFace = 72.dp
private val NameGap = 5.dp

/** The sign for calling, which stands out a bit at the lower right of the picture, with a [Ring] around it. */
private val Sign = 27.dp
private val SignOut = 4.dp
private val Ring = 2.5.dp

/** The largest letters for a name. */
private val Letters = 16.sp

/** Their height: enough for what hangs below the line, because each is cut off at its own edge. */
private const val LETTERS_LINE = 1.28f

/** Leaves room for a name on two lines. */
private fun Density.tileHeight(): Dp = TileFace + NameGap + Letters.toDp() * (LETTERS_LINE * 2)

/** What they take with the title above, and below with that of the contacts and the button for the keypad, so that this covers nothing. */
fun Density.roomForOften(people: Int): Dp {
    val title = Above + TitleInside * 2 + Texts.Section.lineHeight.toDp() + BelowTitle
    val rows = (people + IN_A_ROW - 1) / IN_A_ROW
    return title + (tileHeight() + RowGap) * rows + 72.dp + 66.dp
}

/** The people this phone talks with most: a large picture with the sign for calling, and the name. All of it is one button that calls. */
@Composable
fun OftenCard(people: List<Person>, onCall: (Person) -> Unit) {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize.width
    val width = with(density) { (window.toDp() - (Sizes.Margin + Inside) * 2 - Gap * (IN_A_ROW - 1)) / IN_A_ROW }
    val style = Texts.TileName
    val letters = LocalFontFamilyResolver.current.resolve(style.fontFamily, style.fontWeight!!).value as Typeface
    val widthOf = remember(letters) { widthsIn(letters, style) }
    val endings = remember(people) { endingsOf(people) }
    val names = remember(people, density, width, letters) {
        val largest = with(density) { Letters.toDp().value }
        people.zip(endings) { person, ending ->
            // Of two people with one name even the drawn figure is the same. Only the number tells them apart.
            if (ending != null) NameLines(listOf(person.title, "…$ending"), largest)
            else fitName(person.title, width.value - 2, one = largest, two = largest, widthOf)
        }
    }
    Column(
        Modifier
            .padding(start = Sizes.Margin, top = Above, end = Sizes.Margin)
            .fillMaxWidth()
            .clip(RoundedCornerShape(Sizes.Corner))
            .background(Colors.Often)
    ) {
        BasicText(
            "Hay gọi",
            Modifier
                .fillMaxWidth()
                .background(Colors.Accent)
                .padding(horizontal = Sizes.Edge - Sizes.Margin, vertical = TitleInside)
                .semantics { heading() },
            style = Texts.Section.copy(color = Color.White),
        )
        Column(Modifier.padding(start = Inside, top = BelowTitle, end = Inside, bottom = RowGap), Arrangement.spacedBy(RowGap)) {
            for (row in people.indices.chunked(IN_A_ROW)) Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                for (i in row) Tile(people[i], names[i], endings[i], width) { onCall(people[i]) }
            }
        }
    }
}

/** The last digits of the number, for those who share their name with somebody else here. Null for all others. */
fun endingsOf(people: List<Person>): List<String?> {
    val names = people.groupingBy { it.title.lowercase() }.eachCount()
    return people.map { phoneKey(it.number).takeLast(3).takeIf { _ -> names.getValue(it.title.lowercase()) > 1 } }
}

@Composable
private fun Tile(person: Person, name: NameLines, ending: String?, width: Dp, onCall: () -> Unit) {
    val density = LocalDensity.current
    Column(
        Modifier
            .width(width)
            .height(density.tileHeight())
            .onCall(onCall)
            .clearAndSetSemantics { contentDescription = "Gọi ${person.title}" + if (ending != null) ", số cuối $ending" else "" },
        Arrangement.spacedBy(NameGap),
        Alignment.CenterHorizontally,
    ) {
        Avatar(person.portrait, Modifier.callSign(), TileFace, Colors.OftenFace)
        val size = with(density) { name.size.dp.toSp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            for (line in name.lines) BasicText(
                line,
                style = Texts.TileName.copy(fontSize = size, lineHeight = size * LETTERS_LINE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** As on the widget: a touch calls at once. */
@Composable
private fun Modifier.callSign(): Modifier {
    val handset = LocalGlyphs.current.callSmall
    return drawWithContent {
        drawContent()
        val side = Sign.toPx()
        val ring = Ring.toPx()
        val corner = Offset(size.width + SignOut.toPx() - side, size.height + SignOut.toPx() / 2 - side)
        val outer = side + ring * 2
        drawRoundRect(Colors.Often, corner - Offset(ring, ring), Size(outer, outer), CornerRadius(outer * CORNER))
        drawRoundRect(Colors.CallButton, corner, Size(side, side), CornerRadius(side * CORNER))
        drawIcon(handset, Color.White, corner + Offset(side / 2, side / 2))
    }
}
