package com.easycall

import com.easycall.data.displayNumber
import com.easycall.data.displayTyped
import com.easycall.data.phoneKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PhoneKeyTest {
    @Test
    fun `every way to write one number gives one key`() {
        val spellings = listOf(
            "0912345678", "0912 345 678", "0912.345.678", "(091) 234-5678",
            "+84912345678", "+84 912 345 678", "+84 0912 345 678", "0084912345678", "84912345678",
        )
        assertEquals(setOf("0912345678"), spellings.map(::phoneKey).toSet())
    }

    @Test
    fun `a landline and a mobile with the same last nine digits stay apart`() {
        assertNotEquals(phoneKey("028 8904 2414"), phoneKey("0889 042 414"))
    }

    @Test
    fun `short and service numbers are left alone`() {
        assertEquals("115", phoneKey("115"))
        assertEquals("18001090", phoneKey("1800 1090"))
        assertEquals("*101#", phoneKey("*101#"))
        assertEquals("**21*0912345678#", phoneKey("**21*0912345678#"))
        assertEquals("8412345", phoneKey("841 2345"))
    }

    @Test
    fun `every way to write a foreign number gives one key`() {
        for (spelling in listOf("+1 650-555-1234", "001 650 555 1234", "1 650 555 1234", "0001650 555 1234")) {
            assertEquals(spelling, "+16505551234", phoneKey(spelling))
        }
        assertEquals("+8613800138000", phoneKey("0086 138 0013 8000"))
    }
}

class DisplayNumberTest {
    @Test
    fun `mobile numbers look the same however they were saved`() {
        for (saved in listOf("0889308629", "+84889308629", "0889.308.629", "84889308629")) {
            assertEquals("0889 308 629", displayNumber(saved))
        }
    }

    @Test
    fun `landlines are grouped after the area code`() {
        assertEquals("0262 8892 141", displayNumber("02628892141"))
        assertEquals("028 8904 2414", displayNumber("+842889042414"))
    }

    @Test
    fun `a number gets its spaces while it is being typed`() {
        fun steps(number: String) = number.indices.map { displayTyped(number.take(it + 1)) }
        assertEquals(
            listOf("0", "09", "091", "0912", "0912 3", "0912 34", "0912 345", "0912 345 6", "0912 345 67", "0912 345 678", "09123456789"),
            steps("09123456789"),
        )
        assertEquals("028 8904 2414", steps("02889042414").last())
        assertEquals("0276 8995 477", steps("02768995477").last())
    }

    @Test
    fun `anything else is shown as typed`() {
        for (typed in listOf("", "*101#", "+84912345678", "19001234", "113", "012")) assertEquals(typed, displayTyped(typed))
    }
}
