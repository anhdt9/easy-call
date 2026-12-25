package com.easycall.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.easycall.R

/** What the app looks like. There are only these two: [Dark] and [Light]. */
class Look private constructor(val isDark: Boolean) {
    val colors = Palette(isDark)
    val texts = TextStyles(colors)

    companion object {
        val Dark = Look(isDark = true)
        val Light = Look(isDark = false)

        /** The one in use. Everything drawn with [Colors] or [Texts] is drawn again when it changes. */
        var current by mutableStateOf(Dark)
    }
}

val Colors: Palette get() = Look.current.colors
val Texts: TextStyles get() = Look.current.texts

/** Each color in the dark look and in the light one. LookTest checks that old eyes can tell them apart. */
class Palette(private val isDark: Boolean) {
    val Background = pick(0xFF050507, 0xFFF0F1F6) // Also in res/values/look.xml, for the launch picture.
    val Card = pick(0xFF17181D, 0xFFFFFFFF)

    /** The sheet with the number keys. */
    val Sheet = pick(0xFF121317, 0xFFFFFFFF)

    /** What lies within a card or on the sheet: a key, a field, a round button. */
    val Inset = pick(0xFF25272F, 0xFFECEEF4)
    val InsetHeld = pick(0xFF41444F, 0xFFCDD1DE)
    val Line = pick(0xFF2A2C34, 0xFFE9EAF0)
    val Text = pick(0xFFFFFFFF, 0xFF0C0D12)
    val Dim = pick(0xFFAEB1BE, 0xFF575A69)
    val Hint = pick(0xFF9296A5, 0xFF6C7080)
    val Alert = pick(0xFFFF7F94, 0xFFCB1A3E)
    val Incoming = pick(0xFF8AABFF, 0xFF3463EE)
    val Outgoing = pick(0xFF3FD27F, 0xFF0D8440)
    val Rejected = pick(0xFFF2A45A, 0xFFC2570C)
    val Star = pick(0xFFFFB938, 0xFFE58A00)

    /** The button that floats over the lists. */
    val Pill = pick(0xFFFFFFFF, 0xFF0C0D12)
    val OnPill = pick(0xFF0C0D12, 0xFFFFFFFF)
    val SwitchOff = pick(0xFF555965, 0xFFB3B7C4)

    /** Over the screen while the keypad is open. */
    val Shade = pick(0xB3000000, 0x80000000)

    // The same in both looks. What stands on them is white.
    val Call = Blend(Color(0xFF0B7F3F), Color(0xFF17A34F))
    val Accent = Blend(Color(0xFF3557E6), Color(0xFF5B7DFF))
    val Sim1 = Color(0xFF3463EE)
    val Sim2 = Color(0xFFC9640F)

    /** On white: the sign for calling, also in both looks. */
    val CallSign = Color(0xFF0C8F47)

    private fun pick(dark: Long, light: Long) = Color(if (isDark) dark else light)
}

/** Runs over a surface from its [bright] side to its [deep] one, on which white letters are easy to read. */
data class Blend(val deep: Color, val bright: Color)

/** For the people. In the order of [com.easycall.data.Face], so that a mother is always orange. */
val vivid: List<Blend> = listOf(
    Blend(Color(0xFFCF3A5B), Color(0xFFFF9A5A)),
    Blend(Color(0xFF1F56DB), Color(0xFF4AA8FF)),
    Blend(Color(0xFF6D34E0), Color(0xFFB27BFF)),
    Blend(Color(0xFF0B7C78), Color(0xFF25CDB4)),
    Blend(Color(0xFF0F6CC4), Color(0xFF4FC1F8)),
    Blend(Color(0xFFC2510A), Color(0xFFFFB03A)),
    Blend(Color(0xFF1C7D3C), Color(0xFF68CB5C)),
    Blend(Color(0xFFC7276D), Color(0xFFFF7BA5)),
)

/** Behind a missed call, and behind somebody of whom there is only a number. */
val alarming = Blend(Color(0xFFC81E45), Color(0xFFFF6F86))
val neutral = Blend(Color(0xFF4A5164), Color(0xFF7D8699))

/** Behind the drawn faces where they are small. In the same order as [vivid]. */
val soft: List<Blend> = listOf(
    Blend(Color(0xFFF6906F), Color(0xFFFFCE96)),
    Blend(Color(0xFF6097F4), Color(0xFFA8D2FF)),
    Blend(Color(0xFFA57BF2), Color(0xFFDCC6FF)),
    Blend(Color(0xFF57C5AE), Color(0xFFB5F0DE)),
    Blend(Color(0xFF6DB6E8), Color(0xFFC4E9FF)),
    Blend(Color(0xFFF6B24B), Color(0xFFFFE3A1)),
    Blend(Color(0xFF88C45C), Color(0xFFD2F0AC)),
    Blend(Color(0xFFF08BB0), Color(0xFFFFC6DA)),
)

/** Plus Jakarta Sans, see licenses. Only the letters of Vietnamese and Western names; the phone's font has all others. */
@OptIn(ExperimentalTextApi::class)
val Jakarta = FontFamily(
    listOf(FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map {
        Font(R.font.jakarta, it, variationSettings = FontVariation.Settings(it, FontStyle.Normal))
    }
)

/** Large: the app is meant for older eyes. */
class TextStyles(colors: Palette) {
    private val base = TextStyle(color = colors.Text, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold)

    val Title = base.copy(fontSize = 27.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.025).em)
    val Section = Title.copy(fontSize = 23.sp, lineHeight = 31.sp)
    val Heading = base.copy(color = colors.Dim, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
    val Name = base.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em)
    val Detail = base.copy(color = colors.Dim, fontSize = 15.5.sp, lineHeight = 21.sp)

    // Broken into lines that are about as long, not with a single word on the last one.
    val Setting = Name.copy(fontSize = 18.sp, lineHeight = 24.sp, lineBreak = LineBreak.Heading)
    val SettingDetail = Detail.copy(lineBreak = LineBreak.Heading)
    val Body = base.copy(fontSize = 18.sp, lineHeight = 26.sp)
    val Number = base.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em)
    val SmallButton = base.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold)
    val Count = base.copy(fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    val Choice = base.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)

    // On a color.
    val Button = base.copy(color = Color.White, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    val Badge = base.copy(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    val Initials = base.copy(color = Color.White, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.03).em)
    val HeroName = Title.copy(color = Color.White, fontSize = 24.sp, lineHeight = 30.sp)
    val HeroDetail = base.copy(color = Color.White, fontSize = 15.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
    val TileName = base.copy(
        color = Color.White, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.025).em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

object Sizes {
    val Margin = 12.dp
    val CardCorner = 30.dp
    val RowHeight = 68.dp

    /** From the edge of a card to what is in it. */
    val Inset = 12.dp

    /** A picture in a row, and the button at its other end. */
    val Avatar = 48.dp
    val CallButton = 50.dp

    /** From the edge of a card to the names, next to the pictures. */
    val NameStart = 74.dp
}
