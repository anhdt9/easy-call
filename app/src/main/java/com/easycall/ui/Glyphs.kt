package com.easycall.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.easycall.data.CallKind

/**
 * Every icon, drawn once at its final size and then shared by all rows. Scrolling only ever puts
 * ready-made pictures on screen.
 */
@Immutable
class Glyphs(density: Density) {
    private val kinds: Map<CallKind, ImageBitmap> = density.run {
        mapOf(
            CallKind.Incoming to line("M18.5,5.5L6,18M15.5,18H6V8.5", Colors.Arrow),
            CallKind.Outgoing to line("M5.5,18.5L18,6M8.5,6H18V15.5", Colors.Outgoing),
            CallKind.Missed to line("M4,14V7.5H10.5M4,7.5L12,15.5L20.5,7", Colors.Alert),
            CallKind.Rejected to solid(HANG_UP, 28.dp, Colors.Rejected),
            CallKind.Blocked to
                line("M12,3.5a8.5,8.5 0 1,1 0,17a8.5,8.5 0 1,1 0,-17zM6.2,6.2L17.8,17.8", Colors.Alert),
            CallKind.Voicemail to solid(VOICEMAIL, 28.dp, Colors.Arrow),
            CallKind.AnsweredElsewhere to solid(DEVICES, 28.dp, Colors.Arrow),
            CallKind.Unknown to solid(HANDSET, 26.dp, Colors.Arrow),
        )
    }

    val call = density.solid(HANDSET, 28.dp, Color.White)
    val settings = density.solid(GEAR, 28.dp, Colors.Text)
    val back = density.line("M15,5L8,12L15,19", Colors.Text)
    val remove = density.line("M7.5,7.5L16.5,16.5M16.5,7.5L7.5,16.5", Colors.Dim)
    val arrowUp = density.rimmed(
        "M11.05,8.23Q12,7.2 12.95,8.23L19.85,15.77Q20.8,16.8 19.2,16.8H4.8Q3.2,16.8 4.15,15.77z",
        19.dp,
    )
    val hide = density.line("M3,9.9L12,14.1L21,9.9", Colors.Text)
    val delete = density.line("M8,5.5H21V18.5H8L2.5,12zM11.5,9.5L16.5,14.5M16.5,9.5L11.5,14.5", Colors.Text)
    val addPerson = density.line(
        "M15,11.5a3.7,3.7 0 1,0 0,-7.4a3.7,3.7 0 1,0 0,7.4zM8.5,19.5c0,-3 2.8,-4.7 6.5,-4.7s6.5,1.7 6.5,4.7zM5,8v6M2,11h6",
        Colors.Text,
    )
    val star = density.solid(STAR, 20.dp, Colors.Dim)
    val person = density.solid(PERSON, 28.dp, Color.White)

    /** Sized for the circle, not for the reader: two letters always have to fit in it. */
    val initials = Texts.Initials.copy(fontSize = density.run { 19.dp.toSp() })

    fun of(kind: CallKind): ImageBitmap = kinds.getValue(kind)

    companion object {
        val AvatarSize = 48.dp
    }
}

val LocalGlyphs = staticCompositionLocalOf<Glyphs> { error("No glyphs") }

@Composable
fun rememberGlyphs(): Glyphs {
    val density = LocalDensity.current
    return remember(density) { Glyphs(density) }
}

private fun Density.line(path: String, color: Color, stroke: Float = 2.5f) = draw(path, 28.dp, color, stroke)

private fun Density.solid(path: String, size: Dp, color: Color) = draw(path, size, color, stroke = 0f)

/** White with a black rim, which sets it apart from whatever it lies on. */
private fun Density.rimmed(path: String, size: Dp) = draw(path, size, Color.White, stroke = 0f, rim = 2.5f)

/** Paths are written on a 24 × 24 grid. */
private fun Density.draw(data: String, size: Dp, color: Color, stroke: Float, rim: Float = 0f): ImageBitmap {
    val px = size.roundToPx()
    val scale = px / 24f
    val path = PathParser().parsePathString(data).toPath()
    path.transform(Matrix().apply { scale(scale, scale) })
    fun paint(color: Color, stroke: Float) = Paint().apply {
        this.color = color
        isAntiAlias = true
        if (stroke > 0f) {
            style = PaintingStyle.Stroke
            strokeWidth = stroke * scale
            strokeCap = StrokeCap.Round
            strokeJoin = StrokeJoin.Round
        }
    }
    val bitmap = ImageBitmap(px, px)
    val canvas = Canvas(bitmap)
    if (rim > 0f) canvas.drawPath(path, paint(Color.Black, stroke = rim * 2))
    canvas.drawPath(path, paint(color, stroke))
    bitmap.prepareToDraw()
    return bitmap
}

private const val HANDSET =
    "M6.62,10.79c1.44,2.83 3.76,5.14 6.59,6.59l2.2,-2.2c0.27,-0.27 0.67,-0.36 1.02,-0.24 " +
        "1.12,0.37 2.33,0.57 3.57,0.57 0.55,0 1,0.45 1,1V20c0,0.55 -0.45,1 -1,1 " +
        "-9.39,0 -17,-7.61 -17,-17 0,-0.55 0.45,-1 1,-1h3.5c0.55,0 1,0.45 1,1 " +
        "0,1.25 0.2,2.45 0.57,3.57 0.11,0.35 0.03,0.74 -0.25,1.02l-2.2,2.2z"

private const val HANG_UP =
    "M12,9c-1.6,0 -3.15,0.25 -4.6,0.72v3.1c0,0.39 -0.23,0.74 -0.56,0.9 -0.98,0.49 -1.87,1.12 " +
        "-2.66,1.85 -0.18,0.18 -0.43,0.28 -0.7,0.28 -0.28,0 -0.53,-0.11 -0.71,-0.29L0.29,13.08" +
        "c-0.18,-0.17 -0.29,-0.42 -0.29,-0.7 0,-0.28 0.11,-0.53 0.29,-0.71C3.34,8.78 7.46,7 12,7" +
        "s8.66,1.78 11.71,4.67c0.18,0.18 0.29,0.43 0.29,0.71 0,0.28 -0.11,0.53 -0.29,0.71" +
        "l-2.48,2.48c-0.18,0.18 -0.43,0.29 -0.71,0.29 -0.27,0 -0.52,-0.11 -0.7,-0.28 " +
        "-0.79,-0.74 -1.69,-1.36 -2.67,-1.85 -0.33,-0.16 -0.56,-0.5 -0.56,-0.9v-3.1" +
        "C15.15,9.25 13.6,9 12,9z"

private const val VOICEMAIL =
    "M18.5,6C15.46,6 13,8.46 13,11.5c0,1.33 0.47,2.55 1.26,3.5H9.74c0.79,-0.95 1.26,-2.17 " +
        "1.26,-3.5C11,8.46 8.54,6 5.5,6S0,8.46 0,11.5 2.46,17 5.5,17h13c3.04,0 5.5,-2.46 " +
        "5.5,-5.5S21.54,6 18.5,6zM5.5,15C3.57,15 2,13.43 2,11.5S3.57,8 5.5,8 9,9.57 9,11.5 " +
        "7.43,15 5.5,15zM18.5,15c-1.93,0 -3.5,-1.57 -3.5,-3.5S16.57,8 18.5,8 22,9.57 " +
        "22,11.5 20.43,15 18.5,15z"

private const val DEVICES =
    "M4,6h18V4H4c-1.1,0 -2,0.9 -2,2v11H0v3h14v-3H4V6zM23,8h-6c-0.55,0 -1,0.45 -1,1v10" +
        "c0,0.55 0.45,1 1,1h6c0.55,0 1,-0.45 1,-1V9c0,-0.55 -0.45,-1 -1,-1zM22,17h-4v-7h4v7z"

private const val GEAR =
    "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94 0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58" +
        "c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22" +
        "l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 " +
        "-0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 " +
        "7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 " +
        "2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58" +
        "c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96" +
        "c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84" +
        "c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96" +
        "c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94z" +
        "M12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6 3.6,1.62 3.6,3.6S13.98,15.6 " +
        "12,15.6z"

private const val STAR =
    "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z"

private const val PERSON =
    "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 " +
        "-8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z"
