package com.easycall.ui

import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.easycall.data.ContactItem.Person

private const val IN_A_ROW = 4
private val Inset = 4.dp

/** The largest letters for a name, on one line and on two. */
private val OneLine = 17.sp
private val TwoLines = 14.sp

/** Leaves room for a name on two lines. */
private fun Density.tileHeight(): Dp = 73.dp + TwoLines.toDp() * (LINE * 2)

/** What the card takes with its title above, and with the button for the keypad below, so that this covers nobody. */
fun Density.roomForOften(people: Int): Dp {
    val title = 24.dp + Texts.Title.fontSize.toDp() * 1.25f
    val rows = (people + IN_A_ROW - 1) / IN_A_ROW
    return title + 10.dp + tileHeight() * rows + 70.dp
}

/** The people this phone talks with most: large pictures, the name below. A touch on either calls. */
@Composable
fun OftenCard(people: List<Person>, onCall: (Person) -> Unit) {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize.width
    val bold = LocalFontFamilyResolver.current.resolve(fontWeight = FontWeight.Bold).value as Typeface
    val names = remember(people, density, window, bold) {
        with(density) {
            val width = (window.toDp() - Sizes.CardMargin * 2 - Inset * 2) / IN_A_ROW - 8.dp
            val widthOf = widthsIn(bold)
            people.map { fitName(it.title, width.value, one = OneLine.toDp().value, two = TwoLines.toDp().value, widthOf) }
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Sizes.CardMargin)
            .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner))
            .padding(start = Inset, end = Inset, top = 10.dp),
    ) {
        for (row in people.indices.chunked(IN_A_ROW)) Row {
            for (i in row) Tile(people[i], names[i], Modifier.weight(1f)) { onCall(people[i]) }
            if (row.size < IN_A_ROW) Spacer(Modifier.weight((IN_A_ROW - row.size).toFloat()))
        }
    }
}

@Composable
private fun Tile(person: Person, name: NameLines, modifier: Modifier, onCall: () -> Unit) {
    val density = LocalDensity.current
    val glyphs = LocalGlyphs.current
    val view = LocalView.current
    val touches = remember { MutableInteractionSource() }
    Column(
        modifier
            .height(density.tileHeight())
            .clickable(touches, indication = null, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onCall()
            }
            .clearAndSetSemantics { contentDescription = "Gọi ${person.title}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val sign = Modifier.drawWithContent {
            drawContent()
            val center = Offset(size.width - 9.dp.toPx(), size.height - 10.dp.toPx())
            drawCircle(Colors.Call, 12.dp.toPx(), center)
            drawImage(glyphs.smallCall, center - Offset(glyphs.smallCall.width / 2f, glyphs.smallCall.height / 2f))
        }
        Avatar(person, glyphs.largeFace, Modifier.indication(touches, PressGlow(glyphs.largeFace.size / 2)).then(sign))
        val size = with(density) { name.size.dp.toSp() }
        // The same for all names on a single line, so that those in a row are level.
        val lineHeight = (if (name.lines.size == 1) OneLine else size) * LINE
        BasicText(
            name.lines.joinToString("\n"),
            Modifier.padding(top = 4.dp),
            style = Texts.TileName.copy(fontSize = size, lineHeight = lineHeight),
            maxLines = name.lines.size,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
