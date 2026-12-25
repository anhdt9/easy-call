package com.easycall.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

/**
 * Each color in the dark look and in the light one. The dark ones are sampled from Samsung's Phone
 * app; greys that carry a meaning are stronger than there, so they stay readable.
 */
class Palette(private val isDark: Boolean) {
    val Background = pick(0xFF000000, 0xFFF1F1F6) // Also in res/values/look.xml, for the launch picture.
    val Card = pick(0xFF18171C, 0xFFFFFFFF)
    val Panel = pick(0xFF26252B, 0xFFE4E4EB)
    val Line = pick(0xFF38373C, 0xFFE1E1E8)
    val Text = pick(0xFFFAFAFC, 0xFF101014)
    val Dim = pick(0xFFB5B4BA, 0xFF5C5B63)
    val Arrow = pick(0xFF9E9DA3, 0xFF75747C)
    val Outgoing = pick(0xFF44AB5C, 0xFF1E8A3C)
    val Alert = pick(0xFFF06E76, 0xFFC92A36)
    val Rejected = pick(0xFFF0A04B, 0xFFC4640A)
    val Key = pick(0xFF000000, 0xFFFFFFFF)
    val KeyHeld = pick(0xFF38373C, 0xFFC6C6D0)
    val SwitchOff = pick(0xFF55545B, 0xFFB4B4BE)
    val Field = pick(0xFF2B2A30, 0xFFECECF2)

    /** Over a round button while it is held down. */
    val Glow = pick(0x4DFFFFFF, 0x26000000)

    /** Over the screen while the keypad is open. */
    val Shade = pick(0xB3000000, 0x66000000)

    // The same in both looks. What stands on them is white.
    val Call = Color(0xFF2E9F4F)
    val Sim1 = Color(0xFF4876F5)
    val Sim2 = Color(0xFFD9771F)
    val Keypad = Color(0xFF336DEB)
    val SwitchOn = Color(0xFF3E82F7)

    private fun pick(dark: Long, light: Long) = Color(if (isDark) dark else light)
}

/** Behind the initials of people without a photo: Samsung's pastel pairs, a little deeper so that white stands out. */
val avatarColors: List<Pair<Color, Color>> = listOf(
    Color(0xFF8CC46F) to Color(0xFF78B06C),
    Color(0xFF6DBBE8) to Color(0xFF5AA7DC),
    Color(0xFFE08C7A) to Color(0xFFD9806F),
    Color(0xFF8099E2) to Color(0xFF6F8ADB),
    Color(0xFFD8829B) to Color(0xFFB968B4),
    Color(0xFFE084AB) to Color(0xFFD2749E),
    Color(0xFFE0A95C) to Color(0xFFD2963F),
)

/** Sizes are larger than Samsung's: the app is meant for older eyes. */
class TextStyles(colors: Palette) {
    private val base = TextStyle(color = colors.Text)
    private val onColor = TextStyle(color = Color.White)

    val Title = base.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val Heading = base.copy(color = colors.Dim, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    val Name = base.copy(fontSize = 21.sp, lineHeight = 26.sp)
    val TileName = base.copy(
        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    val Detail = base.copy(color = colors.Dim, fontSize = 16.sp, lineHeight = 21.sp)
    val DetailAlert = Detail.copy(color = colors.Alert, fontWeight = FontWeight.SemiBold)
    val Badge = onColor.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)
    val Initials = onColor.copy(fontSize = 19.sp)
    val Body = base.copy(fontSize = 19.sp, lineHeight = 27.sp)
    val Button = onColor.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    val SmallButton = base.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
    val ChoiceName = base.copy(fontSize = 18.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
    val ChosenName = ChoiceName.merge(onColor).copy(fontWeight = FontWeight.Bold)
    val Count = base.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

object Sizes {
    val CardMargin = 10.dp
    val CardCorner = 26.dp
    val RowHeight = 76.dp
    val RowInset = 16.dp
    val CallCircle = 52.dp
}
