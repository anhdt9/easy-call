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

/**
 * What the app looks like. There are only these two: [Dark] and [Light], each a plain ground with cards on it, one for each day or letter. A color
 * always means something: green calls, red was missed or is lost, blue is chosen. Everything else is black, white and grey.
 */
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
    val Background = pick(0xFF000000, 0xFFF0F1F5) // Also in res/values/look.xml, for the launch picture.

    /** What belongs together lies on one of these, with a thin [Line] between its rows. */
    val Card = pick(0xFF17181B, 0xFFFFFFFF)
    val Line = pick(0xFF303238, 0xFFE2E4EA)

    /** What comes up from below: the number keys, or a question. */
    val Sheet = pick(0xFF17181D, 0xFFFFFFFF)

    /** Behind the newest call, a field, or a button that is not the main one. */
    val Inset = pick(0xFF292B33, 0xFFE6E8EE)
    val InsetHeld = pick(0xFF41444F, 0xFFD3D7E0)

    /** Behind everybody without a photo, and what is written or drawn there. */
    val Quiet = pick(0xFF33363F, 0xFFE4E6EC)
    val OnQuiet = pick(0xFFD0D3DD, 0xFF4A4D5A)

    /** Behind the people called most, so that they are the first to be seen, and behind each of their pictures. */
    val Often = pick(0xFF1B2856, 0xFFDAE5FF)
    val OftenFace = pick(0xFF39487F, 0xFFFFFFFF)
    val Text = pick(0xFFFFFFFF, 0xFF0C0D12)
    val Dim = pick(0xFFAEB1BE, 0xFF575A69)
    val Hint = pick(0xFF9296A5, 0xFF6C7080)
    val Alert = pick(0xFFFF7F94, 0xFFCB1A3E)

    /** The sign for calling, and for a call from here. */
    val Call = pick(0xFF3FD27F, 0xFF0C8A45)

    /** The signs for a call to here, and for one that was rejected or blocked. */
    val Incoming = pick(0xFF82A4FF, 0xFF3557E6)
    val TurnedAway = pick(0xFFFFB04D, 0xFFB45A00)

    /** The button that floats over the lists. */
    val Pill = pick(0xFFFFFFFF, 0xFF0C0D12)
    val OnPill = pick(0xFF0C0D12, 0xFFFFFFFF)

    /** Over the screen while something has come up from below. */
    val Shade = pick(0xB3000000, 0x80000000)

    // Whole buttons, the same in both looks. What stands on them is white.
    val CallButton = Color(0xFF0B7F3F)
    val Accent = Color(0xFF3557E6)
    val Remove = Color(0xFFBE2B49)

    private fun pick(dark: Long, light: Long) = Color(if (isDark) dark else light)
}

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

    // On a color, or on what stands for somebody.
    val Button = base.copy(color = Color.White, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    val Badge = base.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    val Initials = base.copy(color = colors.OnQuiet, fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em)
    val TileName = base.copy(
        fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em, textAlign = TextAlign.Center,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

object Sizes {
    /** From the edge of the screen to what lies on a ground of its own. */
    val Margin = 12.dp

    /** And to all that lies on the page itself. */
    val Edge = 24.dp
    val Corner = 26.dp
    val RowHeight = 66.dp

    /** A picture in a row. */
    val Avatar = 48.dp
    val AvatarGap = 14.dp

    /** The end of a row, all of which can be touched. */
    val RowEnd = 74.dp
}
