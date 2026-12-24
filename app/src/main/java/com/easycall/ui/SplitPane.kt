package com.easycall.ui

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * How tall the upper card is, in pixels. [home] is where a finger last left the divider: the arrows on
 * it stop there on their way between the two ends.
 *
 * Only the layout pass reads the height, so moving the divider resizes both cards without
 * recomposing either of them.
 */
@Stable
class SplitState(height: Float?, home: Float?, private val minTop: Float, private val minBottom: Float) {
    private var wanted by mutableFloatStateOf(height ?: UNSET)
    private var room by mutableIntStateOf(0)

    var home = home
        private set

    /** The step under way, where it leads, and when it began. */
    private var stepping: Job? = null
    private var goal: Float? = null
    private var steppedAt = Long.MIN_VALUE

    /** Full height of what the upper card holds. The card reports it and never grows past it. */
    var contentHeight by mutableIntStateOf(0)

    /** Height to remember. Infinite when moved all the way down: keep showing every call. */
    val heightToSave: Float
        get() = (goal ?: current()).let { if (it >= limit()) Float.POSITIVE_INFINITY else it }

    val canGoUp get() = shown() > lowest()
    val canGoDown get() = shown() < limit()

    /** Most the upper card may take of [room]; it shrinks by itself when it holds less. */
    fun heightIn(room: Int): Int {
        this.room = room
        return current().coerceIn(minTop, mostRoom()).toInt()
    }

    fun dragBy(delta: Float) {
        stepping?.cancel()
        goal = null
        wanted = (shown() + delta).coerceIn(lowest(), limit())
        home = wanted
    }

    /** Glides to the next stop: one end, [home], or the other end. */
    fun step(down: Boolean, scope: CoroutineScope) {
        val from = goal ?: shown()
        val near = minTop / 4 // A stop this close would hardly look like a movement.
        val between = home?.takeIf { it in lowest() + near..limit() - near } ?: (room * DEFAULT_SHARE)
        val stops = listOf(lowest(), min(between, limit()), limit())
        val target =
            if (down) stops.firstOrNull { it > from + near } ?: limit()
            else stops.lastOrNull { it < from - near } ?: lowest()

        stepping?.cancel()
        goal = target
        steppedAt = System.nanoTime()
        stepping = scope.launch {
            animate(shown(), target) { height, _ -> wanted = height }
            goal = null
        }
    }

    /** True for a moment after a step, while things are moving under the finger. */
    fun hasJustStepped() = System.nanoTime() - steppedAt in 0..500_000_000

    private fun current() = if (wanted == UNSET) room * DEFAULT_SHARE else wanted

    /** The remembered height can be more than there is to show. */
    private fun shown() = min(current(), limit())

    private fun lowest() = min(minTop, limit())

    private fun mostRoom() = max(room - minBottom, minTop)

    private fun limit() = min(contentHeight.toFloat(), mostRoom())

    private companion object {
        const val UNSET = -1f
        const val DEFAULT_SHARE = 0.46f
    }
}

/**
 * Two cards sharing the screen, only [gap] apart. The [divider] lies over both, with its middle in that
 * gap. After a step all of it is deaf for a moment, because the second tap of a shaky hand would now
 * land on something else.
 */
@Composable
fun SplitPane(
    state: SplitState,
    upper: @Composable () -> Unit,
    gap: Dp,
    divider: @Composable () -> Unit,
    lower: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deafAfterStep = Modifier.pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (state.hasJustStepped()) event.changes.forEach { it.consume() }
            }
        }
    }
    Layout(listOf(upper, lower, divider), modifier.then(deafAfterStep)) { (upper, lower, divider), constraints ->
        val width = constraints.maxWidth
        val between = gap.roundToPx()
        val room = constraints.maxHeight - between
        val top = upper.single()
            .measure(Constraints(minWidth = width, maxWidth = width, maxHeight = state.heightIn(room)))
        val bottom = lower.single().measure(Constraints.fixed(width, room - top.height))
        val border = divider.single().measure(Constraints.fixedWidth(width))
        layout(width, constraints.maxHeight) {
            top.place(0, 0)
            bottom.place(0, top.height + between)
            border.place(0, top.height + (between - border.height) / 2) // Last, so that it lies on top.
        }
    }
}
