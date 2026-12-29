package com.easycall

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.easycall.data.Letters
import com.easycall.data.Settings
import com.easycall.ui.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Both looks have to be readable for old eyes. The limits are those of WCAG: 4.5 for texts, 3 for icons and large letters. */
class LookTest {
    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun check(what: String, front: Color, back: Color, atLeast: Float) {
        val found = contrast(front, back)
        assertTrue("$what has a contrast of $found", found >= atLeast)
    }

    @Test
    fun `texts and icons stand out in both looks`() {
        for (look in listOf(Look.Dark, Look.Light)) with(look.colors) {
            val name = if (look.isDark) "dark" else "light"
            for ((place, back) in listOf("page" to Background, "sheet" to Sheet, "newest call, fields and letters" to Inset)) {
                check("$name: text on the $place", Text, back, 7f)
                check("$name: detail on the $place", Dim, back, 4.5f)
                check("$name: alert on the $place", Alert, back, 4.5f)
                check("$name: sign for calling on the $place", Call, back, 3.5f)
                check("$name: sign for a call to here on the $place", Incoming, back, 3.5f)
                check("$name: sign for a blocked call on the $place", TurnedAway, back, 3.5f)
            }
            check("$name: key held down", Text, InsetHeld, 7f)
            check("$name: hint in a field", Hint, Inset, 3f)
            check("$name: floating button", OnPill, Pill, 7f)
            for ((button, color) in listOf("call" to CallButton, "accent" to Accent, "remove" to Remove)) {
                check("$name: white letters on $button", Color.White, color, 4.5f)
            }
            check("$name: initials and icons on their quiet ground", OnQuiet, Quiet, 4.5f)
            check("$name: names of those called most", Text, Often, 7f)
            check("$name: initials of those called most", OnQuiet, OftenFace, 4.5f)
            check("$name: number of a SIM", Background, Dim, 4.5f)
        }
    }

    @Test
    fun `the letters are as large as chosen, whatever the phone has, but never smaller than there if that is large`() {
        for (phone in listOf(0.8f, 1f)) {
            assertEquals(listOf(0.85f, 1f, 1.2f), Letters.entries.map { Settings.fontScale(it, phone) })
        }
        assertEquals(1.3f, Settings.fontScale(Letters.Large, 1.3f), 0.001f)
        assertEquals("no larger than Android itself", 2f, Settings.fontScale(Letters.VeryLarge, 1.8f), 0.001f)
        assertEquals("some phones offer more", 2.3f, Settings.fontScale(Letters.VeryLarge, 2.3f), 0.001f)
    }
}
