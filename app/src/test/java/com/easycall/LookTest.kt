package com.easycall

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.easycall.ui.Look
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
            for ((place, back) in listOf("card" to Card, "page" to Background, "sheet" to Sheet, "field" to Inset)) {
                check("$name: text on the $place", Text, back, 7f)
                check("$name: detail on the $place", Dim, back, 4.5f)
            }
            check("$name: key held down", Text, InsetHeld, 7f)
            check("$name: alert text", Alert, Card, 4.5f)
            check("$name: hint in a field", Hint, Inset, 3f)
            for ((icon, color) in listOf("incoming" to Incoming, "outgoing" to Outgoing, "missed" to Alert, "rejected" to Rejected)) {
                check("$name: $icon call", color, Card, 3f)
            }
            check("$name: floating button", OnPill, Pill, 7f)
            for ((button, color) in listOf("call" to Call.deep, "accent" to Accent.deep, "sim 1" to Sim1)) {
                check("$name: white letters on $button", Color.White, color, 4.5f)
            }
            for ((button, color) in listOf("call" to Call.bright, "accent" to Accent.bright, "sim 2" to Sim2)) {
                check("$name: white on $button", Color.White, color, 3f)
            }
            check("$name: initials and icons on their quiet ground", OnQuiet, Quiet, 4.5f)
            for ((card, blend) in listOf("newest" to Newest, "missed" to NewestMissed)) check("$name: white letters on the $card call", Color.White, blend.deep, 4.5f)
            check("$name: sign for calling", CallSign, Color.White, 4f)
        }
    }
}
