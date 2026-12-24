package com.easycall.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * Where the calls end and the contacts begin. There is no handle: the list of the contacts starts right
 * below the newest call, with an empty space as tall as the other calls that show. Scrolling it moves
 * the contacts up over those. [scrolled] tells how far it is from its start.
 */
@Stable
class SplitState(private val scrolled: () -> Int) {
    /** Most the calls may take. */
    var limit by mutableIntStateOf(0)

    /** The heights of the calls that show whole calls only: the newest, the newest two, and so on. */
    var stops by mutableStateOf(listOf(0))
        private set
    val least: Int get() = stops.first()
    val normal: Int get() = stops.last()

    /** Height of the calls right now. */
    val top: Int get() = maxOf(least, normal - scrolled())

    /**
     * Works out the heights from where each call [ends] and how many of them should show. Returns the
     * normal one.
     */
    fun fit(ends: List<Int>, contentHeight: Int, wanted: Int): Int {
        stops = ends.take(wanted).filter { it <= limit }.ifEmpty { listOf(ends.firstOrNull() ?: contentHeight) }
        return normal
    }

    /** How far the contacts have to scroll, [up] or back down, for no call to be cut in half. */
    fun toNextStop(up: Boolean): Int = top - (if (up) stops.last { it <= top } else stops.first { it >= top })
}

/** The calls above and the contacts below, which always keep [minContacts] of the height. */
@Composable
fun SplitPane(
    state: SplitState,
    minContacts: Dp,
    calls: @Composable () -> Unit,
    contacts: @Composable () -> Unit,
) {
    val shownCalls = @Composable { Box(Modifier.cutOff(state), propagateMinConstraints = true) { calls() } }
    Layout(listOf(shownCalls, contacts)) { (calls, contacts), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        state.limit = height - minContacts.roundToPx()
        val upper = calls.single().measure(constraints.copy(minWidth = width, minHeight = 0))
        val lower = contacts.single().measure(Constraints.fixed(width, (height - state.least).coerceAtLeast(0)))
        layout(width, height) {
            // The calls come on top, because the list of the contacts begins behind them.
            lower.place(0, state.least)
            upper.place(0, 0)
        }
    }
}

/**
 * Cuts the calls off where the contacts begin right now. What is inside keeps the height of the screen, so
 * that it is not measured again and again while the contacts move.
 */
private fun Modifier.cutOff(state: SplitState) = clip(LowerCorners).layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = constraints.maxHeight))
    layout(content.width, state.top.coerceAtMost(content.height)) { content.place(0, 0) }
}

/** The round lower corners of a group: what is cut off with them looks like the end of a card. */
private object LowerCorners : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = with(density) {
        val margin = Sizes.CardMargin.toPx()
        val corner = Sizes.CardCorner.toPx()
        // All four are round, which is quicker to draw than only two, but the upper ones lie above the card.
        Outline.Rounded(RoundRect(margin, -corner, size.width - margin, size.height, CornerRadius(corner)))
    }
}
