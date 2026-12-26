package com.easycall.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.text.TextStyle

/** A name in one or two [lines], and the [size] of its letters in dp. */
data class NameLines(val lines: List<String>, val size: Float)

/** The height of a line, for letters of size 1. */
const val LINE = 1.18f

/** The smallest letters in which a name is written, in dp. */
private const val SMALLEST = 12f

/**
 * Writes [name] in letters as large as the [width] allows: on one line, where they may have the size [one],
 * or on two if they are larger then, up to the size [two]. The end of a name is left out before its letters get
 * any smaller than [SMALLEST]. [widthOf] tells how wide a text is in letters of size 1.
 */
fun fitName(name: String, width: Float, one: Float, two: Float, widthOf: (String) -> Float): NameLines {
    fun fit(lines: List<String>, largest: Float) =
        NameLines(lines, minOf(largest, width / lines.maxOf(widthOf)).coerceAtLeast(SMALLEST))
    val longest = width / SMALLEST
    val oneLine = fit(listOf(name), one)
    val twoLines = fit(inTwo(name, longest, widthOf) ?: return oneLine, two)
    return if (widthOf(name) <= longest && oneLine.size >= twoLines.size) oneLine else twoLines
}

/** Cuts [name] between two words where both lines are short, not longer than [longest] if possible. Null for a single word. */
private fun inTwo(name: String, longest: Float, widthOf: (String) -> Float): List<String>? {
    val words = name.split(' ')
    val halves = (1 until words.size).map { listOf(words.take(it), words.drop(it)).map { half -> half.joinToString(" ") } }
    val shortest = halves.minOfOrNull { half -> half.maxOf(widthOf) } ?: return null
    return if (shortest <= longest) {
        // Rather "Con gái / Lan" than "Con / gái Lan", which is hardly any shorter.
        halves.last { half -> half.maxOf(widthOf) <= minOf(shortest * 1.1f, longest) }
    } else {
        halves.lastOrNull { (start, _) -> widthOf(start) <= longest } ?: halves[0] // The end will be missing.
    }
}

/** For [fitName]: the letters of [typeface], as close together as in that [style]. */
fun widthsIn(typeface: Typeface, style: TextStyle? = null): (String) -> Float {
    val paint = Paint().apply {
        this.typeface = typeface
        textSize = 100f // Not 1, because Android rounds what it measures up to whole pixels.
        style?.letterSpacing?.takeIf { it.isEm }?.let { letterSpacing = it.value }
    }
    return { paint.measureText(it) / paint.textSize }
}
