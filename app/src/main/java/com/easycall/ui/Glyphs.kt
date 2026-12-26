package com.easycall.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.IntSize
import com.easycall.data.CallKind

/**
 * Every icon, drawn once at its final size and then shared by all rows. Scrolling only ever puts ready-made
 * pictures on screen. They are white: [drawIcon] gives them their color.
 */
@Immutable
class Glyphs(density: Density) {
    /** Pixels per dp: the size they have been drawn in. */
    val scale = density.density

    private val kinds: Map<CallKind, ImageBitmap> = density.run {
        mapOf(
            CallKind.Incoming to line("M18,6L6.5,17.5M15.5,18H6V8.5", 17.dp, 3.2f),
            CallKind.Outgoing to line("M6,18L17.5,6.5M8.5,6H18V15.5", 17.dp, 3.2f),
            CallKind.Missed to line("M3.5,14V7H10.5M4,7.5L12,15.5L20.5,7", 18.dp, 3f),
            CallKind.Rejected to solid(HANG_UP, 20.dp),
            CallKind.Blocked to line("M12,3.5a8.5,8.5 0 1,1 0,17a8.5,8.5 0 1,1 0,-17zM6.2,6.2L17.8,17.8", 18.dp, 3f),
            CallKind.Voicemail to solid(VOICEMAIL, 20.dp),
            CallKind.AnsweredElsewhere to solid(DEVICES, 18.dp),
            CallKind.Unknown to solid(HANDSET, 16.dp),
        )
    }

    /** The green button at the end of a row, all of it. */
    val callButton = density.picture(Sizes.CallButton) {
        drawRoundRect(Colors.Call.brush(size), cornerRadius = CornerRadius(size.width * CORNER))
        icon(HANDSET, 26.dp)
    }
    val largeCall = density.solid(HANDSET, 32.dp)
    val smallCall = density.solid(HANDSET, 17.dp)
    val settings = density.solid(GEAR, 25.dp)
    val back = density.line("M15,5L8,12L15,19", 27.dp, 2.8f)
    val next = density.line("M9.5,6L15.500,12L9.5,18", 22.dp, 2.6f)
    val remove = density.line("M7,7L17,17M17,7L7,17", 22.dp, 3f)
    val toTop = density.line("M5,4.500H19M5.500,15L12,8.500L18.500,15M12,9V20.500", 27.dp, 2.8f)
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
    val star = density.solid(STAR, 18.dp)
    val keys = density.picture(29.dp) {
        val gap = 7.7.dp.toPx()
        for (dot in 0..9) {
            val column = if (dot == 9) 1 else dot % 3 // The tenth one sits alone, in the middle.
            drawCircle(Color.White, 2.5.dp.toPx(), center + Offset((column - 1) * gap, (dot / 3 - 1.5f) * gap))
        }
    }

    // On the pages with the settings and the permissions.
    val call = density.solid(HANDSET, 25.dp)
    val clock = density.line("M12,3.5a8.5,8.5 0 1,1 0,17a8.5,8.5 0 1,1 0,-17zM12,7.5V12.3L15.2,14.2", 23.dp)
    val rows = density.line("M4,6.5H20M4,12H20M4,17.500H13", 23.dp)
    val ban = density.line("M12,3.5a8.5,8.5 0 1,1 0,17a8.5,8.5 0 1,1 0,-17zM6.2,6.2L17.8,17.8", 23.dp)
    val sun = density.line(
        "M12,8a4,4 0 1,1 0,8a4,4 0 1,1 0,-8zM12,2.500V4.200M12,19.800V21.500M2.500,12H4.200M19.800,12H21.500" +
            "M5.300,5.300L6.500,6.500M17.500,17.500L18.700,18.700M5.300,18.700L6.500,17.500M17.500,6.500L18.700,5.300", 24.dp,
    )
    val moon = density.line("M20,14.200A8.500,8.500 0 1,1 9.800,4a7,7 0 0,0 10.200,10.200z", 24.dp)
    val phone = density.line("M8.500,2.800H15.500A2,2 0 0,1 17.500,4.800V19.200A2,2 0 0,1 15.500,21.200H8.500A2,2 0 0,1 6.500,19.200V4.800A2,2 0 0,1 8.500,2.800zM10.800,18H13.200", 24.dp)
    val bell = density.line(
        "M12,3.500a6,6 0 0,1 6,6c0,4 1.200,5.500 2,6.500H4c0.800,-1 2,-2.500 2,-6.500a6,6 0 0,1 6,-6zM10,19.500a2.200,2.200 0 0,0 4,0", 23.dp,
    )
    val picture = density.line(
        "M7,3.500H17A3.500,3.500 0 0,1 20.500,7V17A3.500,3.500 0 0,1 17,20.500H7A3.500,3.500 0 0,1 3.500,17V7A3.500,3.500 0 0,1 7,3.500z" +
            "M12,12a2.600,2.600 0 1,0 0,-5.200a2.600,2.600 0 1,0 0,5.200zM6.800,20c0.300,-3 2.300,-4.700 5.200,-4.700s4.900,1.700 5.200,4.700", 23.dp, 2.1f,
    )
    val people = density.line(
        "M9,11.500a3.700,3.700 0 1,0 0,-7.400a3.700,3.700 0 1,0 0,7.400zM2.500,19.800c0,-3.300 2.900,-5 6.500,-5s6.500,1.700 6.500,5" +
            "M15.500,4.400a3.700,3.700 0 0,1 0,6.800M18,15.300c2.200,0.700 3.500,2.200 3.500,4.500", 23.dp,
    )

    fun of(kind: CallKind): ImageBitmap = kinds.getValue(kind)
}

val LocalGlyphs = staticCompositionLocalOf<Glyphs> { error("No glyphs") }

/** Part of its side by which a square has round corners, as the icons of apps do. */
const val CORNER = 0.36f

private fun Density.line(path: String, size: Dp, stroke: Float = 2.4f) = picture(size) { icon(path, size, stroke) }

private fun Density.solid(path: String, size: Dp) = picture(size) { icon(path, size) }

/** Draws [data], which is written on a 24 × 24 grid, in the middle: filled, or as a line [stroke] units wide. */
fun DrawScope.icon(data: String, size: Dp, stroke: Float = 0f, color: Color = Color.White) {
    val path = PathParser().parsePathString(data).toPath()
    drawPathIn(path, size, color, stroke)
}

private fun DrawScope.drawPathIn(path: Path, side: Dp, color: Color, stroke: Float) {
    val factor = side.toPx() / 24
    val corner = Offset((size.width - side.toPx()) / 2, (size.height - side.toPx()) / 2)
    drawContext.transform.translate(corner.x, corner.y)
    scale(factor, pivot = Offset.Zero) {
        drawPath(path, color, style = if (stroke > 0f) Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round) else Fill)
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

/** The bright side is above on the left, where the light comes from. */
fun Blend.brush(size: Size): Brush =
    Brush.linearGradient(listOf(bright, deep), start = Offset(size.width * 0.1f, 0f), end = Offset(size.width * 0.9f, size.height))

fun DrawScope.drawIcon(icon: ImageBitmap, color: Color, center: Offset = this.center, alpha: Float = 1f) = drawImage(
    icon,
    Offset(center.x - icon.width / 2f, center.y - icon.height / 2f),
    alpha,
    colorFilter = ColorFilter.tint(color),
)

fun DrawScope.drawCentered(image: ImageBitmap, alpha: Float = 1f) =
    drawImage(image, Offset((size.width - image.width) / 2, (size.height - image.height) / 2), alpha)

const val HANDSET =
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

/** Somebody of whom nothing is known. */
const val PERSON =
    "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 " +
        "-8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z"
