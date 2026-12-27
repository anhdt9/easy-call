package com.easycall

import com.easycall.data.Pocket.Companion.isNear
import com.easycall.data.Pocket.Companion.isPocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallingTest {
    private val day = 24 * 60 * 60_000L

    @Test
    fun `sensors that measure and those that only know near and far`() {
        assertTrue(isNear(0f, range = 5f))
        assertFalse(isNear(5f, range = 5f))
        assertTrue(isNear(0f, range = 1f))
        assertFalse(isNear(1f, range = 1f))
        assertTrue(isNear(3f, range = 100f))
        assertFalse(isNear(8f, range = 100f))
    }

    @Test
    fun `a sensor that is always covered does not get in the way`() {
        val now = 100 * day
        assertTrue(isPocket(isNear = true, freeAt = now - 1_000, now))
        assertFalse(isPocket(isNear = false, freeAt = now, now))
        assertFalse("never free", isPocket(isNear = true, freeAt = 0, now))
        assertFalse("not for days", isPocket(isNear = true, freeAt = now - 4 * day, now))
        assertFalse("the clock was wrong", isPocket(isNear = true, freeAt = now + day, now))
    }

    @Test
    fun `only what can be spoken is said`() {
        assertEquals("Con gái Lan gọi", Voice.announcement("Con gái Lan"))
        assertEquals("Mẹ gọi", Voice.announcement("❤️ Mẹ ❤️"))
        assertEquals("Nguyễn Thị Phương Thảo gọi", Voice.announcement("Nguyễn Thị Phương Thảo (Công ty Điện lực)"))
        assertEquals("Lan gọi", Voice.announcement("(Lan)"))
        assertNull("just a number", Voice.announcement("0912 345 678"))
        assertNull(Voice.announcement("❤️"))
        assertNull(Voice.announcement(null))
    }
}
