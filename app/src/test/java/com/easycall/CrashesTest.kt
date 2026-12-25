package com.easycall

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashesTest {
    private val now = 1_798_000_000_000
    private val minute = 60_000L

    @Test
    fun `a crash now and then is hushed up`() {
        assertFalse(Crashes.isLoop(emptyList(), now))
        assertFalse(Crashes.isLoop(listOf(now - 2 * minute, now - minute), now))
        assertFalse(Crashes.isLoop(listOf(now - 40 * minute, now - 11 * minute, now - minute), now))
    }

    @Test
    fun `the fourth one within ten minutes is not`() {
        assertTrue(Crashes.isLoop(listOf(now - 9 * minute, now - minute, now - 1), now))
    }

    @Test
    fun `crashes after the clock was set back do not count`() = assertFalse(Crashes.isLoop(List(3) { now + minute }, now))
}
