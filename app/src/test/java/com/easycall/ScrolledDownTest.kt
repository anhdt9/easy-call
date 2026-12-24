package com.easycall

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.easycall.ui.ScrolledDown
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrolledDownTest {
    private val list = ScrolledDown(distance = 100f)

    /** Positive: towards the end of the list. The finger, and with it the offset, goes the other way. */
    private fun scroll(vararg steps: Int): Boolean {
        for (step in steps) list.onPostScroll(Offset(0f, -step.toFloat()), Offset.Zero, NestedScrollSource.UserInput)
        return list.value
    }

    @Test
    fun `down is noticed after the distance, and up again after the same distance`() {
        assertFalse(scroll(60))
        assertTrue(scroll(40))
        assertTrue(scroll(5000))
        assertTrue(scroll(-60))
        assertFalse(scroll(-40))
        assertFalse(scroll(-5000))
        assertTrue(scroll(100))
    }

    @Test
    fun `a shaky finger changes nothing`() {
        assertFalse(scroll(30, -30, 40, -50, 60, -60, 90, -80))
        assertTrue(scroll(200))
        assertTrue(scroll(-30, 30, -90, 50, -50, 20))
    }

    @Test
    fun `scrolling down with a shaky finger still counts as down`() {
        assertTrue(scroll(30, -10, 30, -10, 30, -10, 30, -10, 30))
    }
}
