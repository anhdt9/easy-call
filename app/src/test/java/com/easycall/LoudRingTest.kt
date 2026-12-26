package com.easycall

import com.easycall.LoudRing.Companion.helpFor
import com.easycall.data.mostUsed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoudRingTest {
    @Test
    fun `a phone that rings as loud as it can needs no help`() = assertEquals(Help.None, helpFor(isMuted = false, rings = true, volume = 7, max = 7))

    @Test
    fun `any other gets louder`() = assertEquals(Help.Louder, helpFor(isMuted = false, rings = true, volume = 6, max = 7))

    @Test
    fun `one that stays silent, for whatever reason, is replaced`() {
        assertEquals(Help.OwnRing, helpFor(isMuted = true, rings = true, volume = 7, max = 7))
        assertEquals(Help.OwnRing, helpFor(isMuted = false, rings = false, volume = 7, max = 7))
        assertEquals(Help.OwnRing, helpFor(isMuted = false, rings = true, volume = 0, max = 7))
    }

    @Test
    fun `new people go where most of the others are`() {
        assertEquals("b", mostUsed(listOf("a", "b", "b")))
        assertNull(mostUsed(emptyList()))
    }
}
