package com.easycall

import com.easycall.data.Typed
import org.junit.Assert.assertEquals
import org.junit.Test

class TypedTest {
    /** `_`: the finger stays on the key that was just pressed. `<`: the last one is taken back. */
    private fun type(keys: String) = keys.fold(Typed()) { typed, key ->
        when (key) {
            '_' -> typed.hold()
            '<' -> typed.dropLast()
            else -> typed.press(key)
        }
    }.number

    @Test
    fun `holding the 0 writes a plus, but only as the first key of a number`() {
        assertEquals("+84912", type("0_84912"))
        assertEquals("0912", type("0912"))
        assertEquals("090", type("090_"))
        assertEquals("00", type("00_"))
        assertEquals("*0", type("*0_"))
        assertEquals("1", type("1_"))
    }

    @Test
    fun `a plus stays when the finger does`() = assertEquals("+", type("0__"))

    @Test
    fun `after everything was taken back it begins anew`() {
        assertEquals("+1", type("12<<0_1"))
        assertEquals("0", type("01<_"))
        assertEquals("", type("0<_"))
        assertEquals("", type("<"))
    }

    @Test
    fun `no number is endless`() {
        assertEquals(30, type("1".repeat(50)).length)
        assertEquals("1".repeat(30), type("1".repeat(30) + "0_"))
    }
}
