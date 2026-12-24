package com.easycall.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Sampled from Samsung's Phone app in dark mode; greys are a step lighter so they stay readable. */
object Colors {
    val Background = Color.Black
    val Card = Color(0xFF18171C)
    val Panel = Color(0xFF26252B)
    val Line = Color(0xFF38373C)
    val Text = Color(0xFFFAFAFC)
    val Dim = Color(0xFFB5B4BA)
    val Arrow = Color(0xFF9E9DA3)
    val Outgoing = Color(0xFF44AB5C)
    val Alert = Color(0xFFF06E76)
    val Rejected = Color(0xFFF0A04B)
    val Call = Color(0xFF2E9F4F)
    val Sim1 = Color(0xFF4876F5)
    val Sim2 = Color(0xFFD9771F)
    val Keypad = Color(0xFF336DEB)
    val Divider = Color(0xFF3E78F0)
    val DividerHeld = Color(0xFF8DB1FF)
    val SwitchOn = Color(0xFF3E82F7)
    val SwitchOff = Color(0xFF55545B)
    val Field = Color(0xFF2B2A30)
}

/** Sizes are larger than Samsung's: the app is meant for older eyes. */
object Texts {
    private val base = TextStyle(color = Colors.Text)

    val Title = base.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val Heading = base.copy(color = Colors.Dim, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    val Name = base.copy(fontSize = 21.sp, lineHeight = 26.sp)
    val Detail = base.copy(color = Colors.Dim, fontSize = 16.sp, lineHeight = 21.sp)
    val DetailAlert = Detail.copy(color = Colors.Alert, fontWeight = FontWeight.SemiBold)
    val Badge = base.copy(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    val Initials = base.copy(color = Color.White, fontSize = 19.sp)
    val Body = base.copy(fontSize = 19.sp, lineHeight = 27.sp)
    val Button = base.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    val SmallButton = base.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
    val Count = base.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

object Sizes {
    val CardMargin = 10.dp
    val CardCorner = 26.dp
    val RowHeight = 76.dp
    val RowInset = 16.dp
    val CallCircle = 52.dp
}
