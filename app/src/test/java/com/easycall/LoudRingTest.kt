package com.easycall

import android.Manifest.permission.CALL_PHONE
import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import com.easycall.LoudRing.Companion.helpFor
import com.easycall.data.mostUsed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoudRingTest {
    @Test
    fun `without the call log the phone does not tell who is ringing`() {
        val granted = setOf(READ_CONTACTS, READ_PHONE_STATE, CALL_PHONE)
        assertEquals(listOf(READ_CALL_LOG), missingLoudRingPermissions(granted::contains))
    }

    @Test
    fun `only missing permissions are requested and calling out is never needed`() {
        val required = listOf(READ_CONTACTS, READ_CALL_LOG, READ_PHONE_STATE)
        for (mask in 0..7) {
            val granted = required.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
            assertEquals(required - granted.toSet(), missingLoudRingPermissions(granted::contains))
        }
    }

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
