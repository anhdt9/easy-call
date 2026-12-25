package com.easycall

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.easycall.ui.Look
import org.junit.Assert.assertTrue
import org.junit.Test

/** Both looks have to be readable for old eyes. The limits are those of WCAG: 4.5 for texts, 3 for icons. */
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
            for ((place, back) in listOf("card" to Card, "page" to Background, "panel" to Panel)) {
                check("$name: text on the $place", Text, back, 7f)
                check("$name: detail on the $place", Dim, back, 4.5f)
            }
            check("$name: alert text", Alert, Card, 4.5f)
            check("$name: text on a chip", Text, Line, 7f)
            check("$name: hint in a field", Arrow, Field, 3f)
            for ((icon, color) in listOf("incoming" to Arrow, "outgoing" to Outgoing, "missed" to Alert, "rejected" to Rejected)) {
                check("$name: $icon call", color, Card, 3f)
            }
            check("$name: key", Text, Key, 7f)
            check("$name: key held down", Text, KeyHeld, 7f)
            check("$name: button held down", Text, Glow.compositeOver(Background), 4.5f)
            for ((button, color) in listOf("call" to Call, "sim 1" to Sim1, "keypad" to Keypad, "switch" to SwitchOn)) {
                check("$name: white on $button", Color.White, color, 3f)
            }
        }
    }
}
