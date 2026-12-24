package com.easycall

import com.easycall.data.Settings
import com.easycall.ui.SplitState
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitStateTest {
    /** How far the contacts are scrolled. */
    private var scrolled = 0

    /** Five calls, the first two on one day. Three of them show. */
    private val calls = listOf(120, 200, 320, 400, 480)
    private val split = SplitState { scrolled }.apply {
        limit = 700
        fit(calls, contentHeight = 480, wanted = 3)
    }

    private fun topAfter(scrolling: Int): Int {
        scrolled = scrolling
        return split.top
    }

    @Test
    fun `opens with as many whole calls as wanted`() {
        assertEquals(320, split.top)
        assertEquals(200, split.normal - split.least)
    }

    @Test
    fun `the contacts go up with the finger until only the newest call is left`() {
        assertEquals(319, topAfter(1))
        assertEquals(270, topAfter(50))
        assertEquals(120, topAfter(200))
        assertEquals(120, topAfter(201))
        assertEquals(120, topAfter(Int.MAX_VALUE))
    }

    @Test
    fun `let go in the middle of a call, they go on to where one ends`() {
        fun restAfter(scrolling: Int, up: Boolean): Int = topAfter(scrolling + (topAfter(scrolling).let { split.toNextStop(up) }))
        assertEquals(200, restAfter(15, up = true))
        assertEquals(320, restAfter(15, up = false))
        assertEquals(120, restAfter(130, up = true))
        assertEquals(200, restAfter(130, up = false))
        assertEquals(200, restAfter(199, up = false))
    }

    @Test
    fun `where a call ends, or once the names scroll, nothing goes on`() {
        for (scrolling in listOf(0, 120, 200, 5000, Int.MAX_VALUE)) for (up in listOf(true, false)) {
            scrolled = scrolling
            assertEquals("$scrolling", 0, split.toNextStop(up))
        }
    }

    @Test
    fun `without a second call there is nothing to cover`() {
        for (few in listOf(emptyList(), listOf(120))) {
            split.fit(few, contentHeight = 120, wanted = 3)
            assertEquals(0, split.normal - split.least)
            assertEquals(120, topAfter(0))
            assertEquals(120, topAfter(50))
        }
    }

    @Test
    fun `shows no more calls than there is room for, but always the newest`() {
        fun heightFor(limit: Int, wanted: Int): Int {
            split.limit = limit
            return split.fit(calls, contentHeight = 480, wanted)
        }
        assertEquals(480, heightFor(limit = 700, wanted = 30))
        assertEquals(400, heightFor(limit = 479, wanted = 5))
        assertEquals(120, heightFor(limit = 700, wanted = 1))
        assertEquals(120, heightFor(limit = 60, wanted = 3))
        assertEquals(120, heightFor(limit = -200, wanted = 3))
    }

    @Test
    fun `the height kept by older versions becomes a number of calls`() {
        assertEquals(3, Settings.callsWithin(280f))
        assertEquals(1, Settings.callsWithin(132f))
        assertEquals(1, Settings.callsWithin(0f))
        assertEquals(Settings.MAX_RECENT, Settings.callsWithin(Float.POSITIVE_INFINITY)) // Dragged all the way down.
    }
}
