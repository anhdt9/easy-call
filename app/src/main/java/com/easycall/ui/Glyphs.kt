package com.easycall.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.IntSize

/**
 * Every icon, drawn once at its final size and then shared by all rows. Scrolling only ever puts ready-made
 * pictures on screen. They are white: [drawIcon] gives them their color.
 */
@Immutable
class Glyphs(density: Density) {
    /** The size they have been drawn in. */
    private val scale = density.density
    private val fontScale = density.fontScale

    fun fit(density: Density): Boolean = scale == density.density && fontScale == density.fontScale

    /** For the rows, and for the button below the number keys. */
    val call = density.solid(HANDSET, 29.dp)

    /** For the corner of a large picture. */
    val callSmall = density.solid(HANDSET, 18.dp)
    val settings = density.solid(GEAR, 26.dp)
    val back = density.line("M15,5L8,12L15,19", 27.dp, 2.8f)
    val next = density.line("M9.5,6L15.500,12L9.5,18", 22.dp, 2.6f)
    val remove = density.line("M7,7L17,17M17,7L7,17", 22.dp, 3f)
    val hide = density.line("M3,9.6L12,14.4L21,9.6", 30.dp, 2.9f)
    val delete = density.line("M8,5.5H21V18.5H8L2.5,12zM11.5,9.5L16.5,14.5M16.5,9.5L11.5,14.5", 27.dp, 2.3f)
    val addPerson = density.line(
        "M15,11.5a3.7,3.7 0 1,0 0,-7.4a3.7,3.7 0 1,0 0,7.4zM8.5,19.5c0,-3 2.8,-4.7 6.5,-4.7s6.5,1.7 6.5,4.7zM5,8v6M2,11h6",
        27.dp, 2.3f,
    )
    val search = density.line("M10.500,4a6.500,6.500 0 1,1 0,13a6.500,6.500 0 1,1 0,-13zM15.300,15.300L20,20", 25.dp, 2.8f)
    val pencil = density.line("M4.500,19.500L5.500,15L15.800,4.700a2.100,2.100 0 0,1 3,0l0.500,0.500a2.100,2.100 0 0,1 0,3L9,18.500zM13.500,7L17,10.500", 25.dp, 2.3f)
    val trash = density.line("M4.500,6.500H19.500M9,6.500V4.500H15V6.500M6.500,6.500L7.300,19.500H16.700L17.500,6.500M10.200,10.500V15.500M13.800,10.500V15.500", 25.dp, 2.2f)
    val check = density.line("M5,12.500L10,17.500L19.500,7", 26.dp, 3f)
    val chosen = density.line("M5,12.500L10,17.500L19.500,7", 19.dp, 3.6f)
    val add = density.line("M12,5V19M5,12H19", 24.dp, 2.8f)
    val clock = density.line("M12,3.5a8.5,8.5 0 1,1 0,17a8.5,8.5 0 1,1 0,-17zM12,7.5V12.3L15.2,14.2", 27.dp, 2.4f)
    val star = density.solid(STAR, 18.dp)

    // What became of a call. They stand among letters and grow with them.
    val incoming = density.sign("M18.5,5.5L6,18M6,8V18H16")
    val outgoing = density.sign("M5.5,18.5L18,6M8,6H18V16")
    val missed = density.sign("M21.5,7L12.500,16.500L3.500,7.500M3,15.500V7H11.500")
    val rejected = density.sign("M6,6L18,18M18,6L6,18")
    val blocked = density.sign("M12,3.5a8.5,8.5 0 1,1 0,17a8.5,8.5 0 1,1 0,-17zM6,6L18,18")
    val keys = density.picture(29.dp) {
        val gap = 7.7.dp.toPx()
        for (dot in 0..9) {
            val column = if (dot == 9) 1 else dot % 3 // The tenth one sits alone, in the middle.
            drawCircle(Color.White, 2.5.dp.toPx(), center + Offset((column - 1) * gap, (dot / 3 - 1.5f) * gap))
        }
    }
}

val LocalGlyphs = staticCompositionLocalOf<Glyphs> { error("No glyphs") }

/** Part of its side by which a square has round corners, as the icons of apps do. */
const val CORNER = 0.36f

private fun Density.line(path: String, size: Dp, stroke: Float = 2.4f) = picture(size) { icon(path, size, stroke) }

private fun Density.sign(path: String) = line(path, 21.sp.toDp(), 3f)

private fun Density.solid(path: String, size: Dp) = picture(size) { icon(path, size) }

/** Draws [data], which is written on a 24 × 24 grid, in the middle: filled, or as a line [stroke] units wide. */
private fun DrawScope.icon(data: String, side: Dp, stroke: Float = 0f) {
    val path = PathParser().parsePathString(data).toPath()
    val factor = side.toPx() / 24
    val corner = Offset((size.width - side.toPx()) / 2, (size.height - side.toPx()) / 2)
    drawContext.transform.translate(corner.x, corner.y)
    scale(factor, pivot = Offset.Zero) {
        drawPath(path, Color.White, style = if (stroke > 0f) Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round) else Fill)
    }
    drawContext.transform.translate(-corner.x, -corner.y)
}

/** A square picture with whatever [draw] puts on it. */
private fun Density.picture(side: Dp, draw: DrawScope.() -> Unit): ImageBitmap {
    val pixels = side.roundToPx()
    val bitmap = ImageBitmap(pixels, pixels)
    CanvasDrawScope().draw(this, LayoutDirection.Ltr, Canvas(bitmap), IntSize(pixels, pixels).toSize(), draw)
    bitmap.prepareToDraw()
    return bitmap
}

fun DrawScope.drawIcon(icon: ImageBitmap, color: Color, center: Offset = this.center) = drawImage(
    icon,
    Offset(center.x - icon.width / 2f, center.y - icon.height / 2f),
    colorFilter = ColorFilter.tint(color),
)

fun DrawScope.drawCentered(image: ImageBitmap) =
    drawImage(image, Offset((size.width - image.width) / 2, (size.height - image.height) / 2))

private const val HANDSET =
    "M6.62,10.79c1.44,2.83 3.76,5.14 6.59,6.59l2.2,-2.2c0.27,-0.27 0.67,-0.36 1.02,-0.24 " +
        "1.12,0.37 2.33,0.57 3.57,0.57 0.55,0 1,0.45 1,1V20c0,0.55 -0.45,1 -1,1 " +
        "-9.39,0 -17,-7.61 -17,-17 0,-0.55 0.45,-1 1,-1h3.5c0.55,0 1,0.45 1,1 " +
        "0,1.25 0.2,2.45 0.57,3.57 0.11,0.35 0.03,0.74 -0.25,1.02l-2.2,2.2z"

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
