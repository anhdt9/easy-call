package com.easycall.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.easycall.data.LetterIndex
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** As wide as the field in it. */
private val Track = 38.dp

/** What the rows leave free at the right for the [LetterBar], so that it never lies on a button that calls. */
val LetterBarWidth = Track + Sizes.Margin

/**
 * All letters of the contacts from top to bottom on a ground of their own, the one that the list has got to in a blue
 * field. A touch on a letter goes there. Drawn along, the field moves through everybody, and the letter stands next to
 * the finger, large. [title] is where in the [list] the title of the contacts is, from which this hangs, and [covered]
 * how many pixels of the list lie under that.
 */
@Composable
fun LetterBar(index: LetterIndex, list: LazyListState, title: Int, covered: Int, modifier: Modifier) {
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val slide = remember(index, list, title, covered, density) {
        with(density) { LetterSlide(index, list, title + 1, covered, Sizes.RowHeight.toPx(), 40.dp.toPx(), view, scope) }
    }
    val section by remember(slide) { derivedStateOf { index.sectionAt(slide.position) } }
    val measurer = rememberTextMeasurer(cacheSize = 0) // The letters are kept below.
    val star = LocalGlyphs.current.star
    Spacer(
        modifier
            .width(LetterBarWidth)
            .fillMaxHeight()
            .semantics {
                contentDescription = "Cuộn nhanh theo chữ cái"
                stateDescription = index.sections[section].letter ?: "Yêu thích"
                progressBarRangeInfo = ProgressBarRangeInfo(section.toFloat(), 0f..index.sections.lastIndex.toFloat())
                setProgress { slide.goTo(it); true }
            }
            .pointerInput(slide) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val pitch = pitch(size.height.toFloat(), index)
                    val from = down.position.y + slide.titleTop
                    slide.take((down.position.y - End.toPx()) / pitch, reach = Track.toPx() / 2 / pitch)
                    try {
                        while (true) {
                            val finger = awaitPointerEvent().changes.find { it.id == down.id }
                            if (finger == null || !finger.pressed) break
                            // This may have gone up with the title since then, from under the finger.
                            val way = finger.position.y + slide.titleTop - from
                            // A finger that only touches a letter trembles, too.
                            val free = maxOf(0f, abs(way) - viewConfiguration.touchSlop) * sign(way)
                            if (free != 0f || slide.isMoving) slide.move(free / pitch)
                            finger.consume()
                        }
                    } finally {
                        slide.letGo()
                    }
                }
            }
            .drawWithCache {
                val pitch = pitch(size.height, index)
                // In low windows only every second letter, or third, with dots between them.
                val step = ceil(13.dp.toPx() / pitch).toInt().coerceAtLeast(1)
                val small = letters(measurer, index, minOf(pitch * step * 0.8f, 17.dp.toPx()).toDp(), Colors.Text)
                val large = letters(measurer, index, 25.dp, Color.White)
                val huge = letters(measurer, index, 54.dp, Color.White)
                val middle = Track.toPx() / 2
                val round = CornerRadius(Track.toPx() * CORNER)
                onDrawBehind {
                    drawRoundRect(Colors.Inset, size = Size(Track.toPx(), size.height), cornerRadius = round)
                    val at = End.toPx() + (slide.position.coerceAtMost(index.sections.lastIndex.toFloat()) + 0.5f) * pitch
                    val field = Track.toPx()
                    for (i in index.sections.indices) {
                        val center = Offset(middle, End.toPx() + (i + 0.5f) * pitch)
                        if (abs(center.y - at) < field / 2 + 5.dp.toPx()) continue // Behind the field, or half of it.
                        val letter = small[i]
                        when {
                            i % step != 0 -> drawCircle(Colors.Hint, 1.7.dp.toPx(), center)
                            letter != null -> drawCentered(letter, center)
                            else -> drawIcon(star, Colors.Text, center)
                        }
                    }
                    fun field(center: Offset, side: Float, letter: TextLayoutResult?) {
                        val corner = center - Offset(side / 2, side / 2)
                        drawRoundRect(Colors.Accent, corner, Size(side, side), CornerRadius(side * CORNER))
                        if (letter != null) drawCentered(letter, center) else drawIcon(star, Color.White, center)
                    }
                    field(Offset(middle, at), field, large[section])
                    if (slide.isHeld) {
                        val side = 92.dp.toPx()
                        val y = if (size.height > side) at.coerceIn(side / 2, size.height - side / 2) else at
                        field(Offset(-side / 2 - 14.dp.toPx(), y), side, huge[section])
                    }
                }
            }
    )
}

/** From each end of the bar to the first and the last letter. */
private val End = 10.dp

private fun Density.pitch(height: Float, index: LetterIndex): Float =
    ((height - 2 * End.toPx()) / index.sections.size).coerceAtLeast(1f)

private fun Density.letters(measurer: TextMeasurer, index: LetterIndex, size: Dp, color: Color) =
    index.sections.map { section ->
        section.letter?.let { measurer.measure(it, Texts.Button.copy(color = color, fontSize = size.toSp(), lineHeight = size.toSp())) }
    }

private fun DrawScope.drawCentered(letter: TextLayoutResult, center: Offset) =
    drawText(letter, topLeft = center - Offset(letter.size.width / 2f, letter.size.height / 2f))

/** Where the [LetterBar] is, which is where the [list] is, unless a finger holds it. */
@Stable
private class LetterSlide(
    private val index: LetterIndex,
    private val list: LazyListState,
    private val first: Int,
    private val covered: Int,
    private val rowHeight: Float,
    private val headingHeight: Float,
    private val view: View,
    private val scope: CoroutineScope,
) {
    private var held by mutableStateOf<Float?>(null)
    private var takenAt = 0f

    /** From where the finger has let go, back to where the list is. */
    private val settling = Animatable(0f)
    private var returning: Job? = null
    val isHeld: Boolean get() = held != null

    /** How far the title of the contacts is from the top of the list. */
    val titleTop: Int get() = list.layoutInfo.visibleItemsInfo.find { it.index == first - 1 }?.offset ?: 0
    val position: Float get() = held ?: (listPosition() + settling.value)
    var isMoving = false
        private set

    /** With the finger on the field, no further from its middle than the [reach], this just holds it. */
    fun take(finger: Float, reach: Float) {
        returning?.cancel()
        isMoving = false
        takenAt = position
        val isOnField = abs(finger - 0.5f - takenAt.coerceAtMost(index.sections.lastIndex.toFloat())) <= reach
        if (isOnField) held = takenAt else hold(index.sectionAt(finger).toFloat())
        takenAt = position
    }

    /** By so many letters from where it has been taken. */
    fun move(way: Float) {
        isMoving = true
        hold(takenAt + way)
    }

    private fun hold(wanted: Float) {
        val to = wanted.coerceIn(0f, index.sections.size.toFloat())
        if (index.sectionAt(to) != index.sectionAt(position)) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        held = to
        goTo(to)
    }

    fun letGo() {
        val from = held ?: return
        returning = scope.launch {
            withFrameNanos {} // The list has got there by then.
            settling.snapTo(from - listPosition())
            held = null
            settling.animateTo(0f, tween(180))
        }
    }

    fun goTo(wanted: Float) {
        val row = index.rowAt(wanted)
        val whole = row.toInt().coerceIn(0, index.rows - 1)
        val height = if (index.isHeading(whole)) headingHeight else rowHeight
        list.requestScrollToItem(first + whole, ((row - whole) * height).toInt() - covered)
    }

    private fun listPosition(): Float {
        val rows = list.layoutInfo.visibleItemsInfo
        val top = rows.firstOrNull { it.index >= first && it.offset + it.size > covered } ?: return 0f
        val here = index.positionOf(top.index - first + ((covered - top.offset).toFloat() / top.size).coerceIn(0f, 1f))
        // The last letters never get up to the title. So the field hurries ahead as the end comes into sight.
        val end = rows.last()
        val lastLetter = index.sections.lastIndex.toFloat()
        if (end.index < first + index.rows - 1 || here > lastLetter) return here
        val space = list.layoutInfo.afterContentPadding
        val left = end.offset + end.size + space - list.layoutInfo.viewportEndOffset
        return lerp(lastLetter, here, (left.toFloat() / (end.size + space)).coerceIn(0f, 1f))
    }
}
