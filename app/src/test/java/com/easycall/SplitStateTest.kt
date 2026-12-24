package com.easycall

import androidx.compose.runtime.BroadcastFrameClock
import com.easycall.ui.SplitState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitStateTest {
    private fun split(saved: Float? = null, content: Int = 600) =
        SplitState(saved, home = null, minTop = 100f, minBottom = 150f).apply { contentHeight = content }

    @Test
    fun `starts a little under half until the user chooses`() = assertEquals(460, split().heightIn(1000))

    @Test
    fun `follows the finger`() {
        val split = split(saved = 300f)
        split.heightIn(1000)
        split.dragBy(50f)
        split.dragBy(-20f)
        assertEquals(330, split.heightIn(1000))
        assertEquals(330f, split.heightToSave)
    }

    @Test
    fun `stops at the content and turns back at once`() {
        val split = split(saved = 300f)
        split.heightIn(1000)
        split.dragBy(5000f)
        assertEquals(600, split.heightIn(1000))
        split.dragBy(-10f)
        assertEquals(590, split.heightIn(1000))
    }

    @Test
    fun `leaves room for the contacts and for at least one call`() {
        val split = split(saved = 300f, content = 5000)
        split.heightIn(1000)
        split.dragBy(5000f)
        assertEquals(850, split.heightIn(1000))
        split.dragBy(-5000f)
        assertEquals(100, split.heightIn(1000))
    }

    @Test
    fun `dragged all the way down it keeps showing every call as the list grows`() {
        val split = split(saved = 300f)
        split.heightIn(1000)
        split.dragBy(5000f)
        assertTrue(split.heightToSave.isInfinite())
        assertEquals(850, split(saved = split.heightToSave, content = 5000).heightIn(1000))
    }

    @Test
    fun `a card shorter than the minimum can still be dragged without a crash`() {
        val split = split(saved = 300f, content = 60)
        split.heightIn(1000)
        split.dragBy(40f)
        split.dragBy(-40f)
        assertEquals(100, split.heightIn(1000))
    }

    /** Presses the arrows and gives the height after each, once the divider has arrived. */
    private fun SplitState.press(arrows: String): List<Int> {
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        var frame = 0L
        return arrows.map { arrow ->
            step(down = arrow == '↓', scope)
            repeat(200) { clock.sendFrame(frame++ * 16_000_000) }
            heightIn(1000)
        }.also { scope.cancel() }
    }

    @Test
    fun `the arrows go from one end to the other, with a stop where the finger left the divider`() {
        val split = split(saved = 300f)
        split.heightIn(1000)
        split.dragBy(20f)
        assertEquals(listOf(600, 600, 320, 100, 100, 320, 600), split.press("↓↓↑↑↑↓↓"))
        assertEquals(320f, split.home)
        assertTrue(split.heightToSave.isInfinite())
    }

    @Test
    fun `until it has been dragged, or when it was dragged to an end, they stop a little under half`() {
        val split = split()
        split.heightIn(1000)
        assertEquals(listOf(100, 460, 600), split.press("↑↓↓"))
        split.dragBy(-5000f)
        assertEquals(listOf(460, 600, 460, 100), split.press("↓↓↑↑"))
    }

    @Test
    fun `with few calls there is only the way back`() {
        val split = split(content = 130)
        split.heightIn(1000)
        assertEquals(listOf(100, 130, 100), split.press("↑↓↑"))
    }

    @Test
    fun `where an arrow leads is remembered at once, and a finger on the bar ends it`() {
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Unconfined + clock)
        val split = split(saved = 300f)
        split.heightIn(1000)
        assertFalse(split.hasJustStepped())
        split.step(down = false, scope)
        assertEquals(100f, split.heightToSave)
        assertEquals(300, split.heightIn(1000))
        assertTrue(split.hasJustStepped())

        split.dragBy(-10f)
        repeat(100) { clock.sendFrame(it * 16_000_000L) }
        assertEquals(290, split.heightIn(1000))
        scope.cancel()
    }

    @Test
    fun `knows when it cannot go any further`() {
        val split = split(saved = 300f)
        split.heightIn(1000)
        assertTrue(split.canGoUp && split.canGoDown)
        split.dragBy(5000f)
        assertTrue(split.canGoUp && !split.canGoDown)
        split.dragBy(-5000f)
        assertTrue(!split.canGoUp && split.canGoDown)
    }

    @Test
    fun `a tiny screen does not crash`() = assertEquals(100, split(saved = 300f).heightIn(120))
}
