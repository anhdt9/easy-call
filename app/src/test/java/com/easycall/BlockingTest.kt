package com.easycall

import com.easycall.data.BlockRule
import com.easycall.data.BlockRule.Foreign
import com.easycall.data.BlockRule.Hidden
import com.easycall.data.BlockRule.Starts
import com.easycall.data.BlockRule.Strangers
import com.easycall.data.HelpCalls
import com.easycall.data.StrangerCalls
import com.easycall.data.beginsWith
import com.easycall.data.isForeign
import com.easycall.data.ruleAgainst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingTest {
    private val all = BlockRule.entries.toSet()

    private fun blocks(number: String?, vararg rules: BlockRule, starts: List<String> = emptyList()) =
        ruleAgainst(number, isKnown = false, rules.toSet(), starts) != null

    @Test
    fun `with every rule on, only known numbers get through`() {
        val starts = listOf("024", "+1")
        for (number in listOf("0912345678", "+12025550123", "02471012345")) {
            assertNull(number, ruleAgainst(number, isKnown = true, all, starts))
        }
        // Only Strangers lets a second call through, so it must not be blamed when another rule fits too.
        for ((number, rule) in listOf("0912345678" to Strangers, "+12025550123" to Foreign, "02471012345" to Starts, null to Hidden)) {
            assertEquals(rule, ruleAgainst(number, isKnown = false, all, starts))
        }
    }

    @Test
    fun `a stranger is let through within five minutes after the last call`() {
        val minute = 60_000L
        val call = 1_798_000_000_000
        for (ago in listOf(1, 1_000, 5 * minute)) assertTrue("$ago ms", StrangerCalls.isSoonAfter(call - ago, call))
        assertFalse("too late", StrangerCalls.isSoonAfter(call - 5 * minute - 1, call))
        assertFalse("the same call", StrangerCalls.isSoonAfter(call, call))
        assertFalse("never called", StrangerCalls.isSoonAfter(0, call))
        assertFalse("the clock was set back", StrangerCalls.isSoonAfter(call + minute, call))
    }

    @Test
    fun `with every rule off, everybody gets through`() {
        for (number in listOf("0912345678", "+12025550123", "19001234", null)) assertFalse(blocks(number))
    }

    @Test
    fun `each rule on its own stops only its own kind`() {
        val home = "0912345678"
        val abroad = "+12025550123"
        assertEquals(listOf(true, true, false), listOf(home, abroad, null).map { blocks(it, Strangers) })
        assertEquals(listOf(false, true, false), listOf(home, abroad, null).map { blocks(it, Foreign) })
        assertEquals(listOf(false, false, true), listOf(home, abroad, null).map { blocks(it, Hidden) })
        assertEquals(listOf(true, false, false), listOf(home, abroad, null).map { blocks(it, Starts, starts = listOf("091")) })
    }

    @Test
    fun `beginnings only count while their rule is on`() {
        assertFalse(blocks("0912345678", Foreign, Hidden, starts = listOf("091")))
        assertFalse(blocks("0912345678", Starts, starts = emptyList()))
    }

    @Test
    fun `numbers of other countries`() {
        for (number in listOf("+12025550123", "0012025550123", "12025550123", "+8613800138000", "8613800138000", "+85512345678", "+88212345"))
            assertTrue(number, isForeign(number))
    }

    @Test
    fun `numbers from here, however the network sends them`() {
        for (number in listOf(
            "0912345678", "+84912345678", "84912345678", "0084912345678", "+84 (0)91 234 5678",
            "02838550005", "+842838550005", "842838550005", "19001234", "1900545481", "18001090", "113", "+8419001234", "1414",
        )) assertFalse(number, isForeign(number))
    }

    @Test
    fun `a beginning fits whichever way it and the number are written`() {
        for (number in listOf("0912345678", "+84912345678", "84912345678")) {
            for (start in listOf("0", "091", "0912 345", "+84", "+8491", "84912", "008491", "0912345678")) {
                assertTrue("$number should begin with $start", beginsWith(number, start))
            }
            for (start in listOf("092", "912", "+1", "+849123456789", "1", "")) {
                assertFalse("$number should not begin with $start", beginsWith(number, start))
            }
        }
    }

    @Test
    fun `beginnings of foreign and short numbers`() {
        for (start in listOf("+1", "+1202", "001202", "1202")) assertTrue(start, beginsWith("+12025550123", start))
        for (start in listOf("+1", "1202")) assertTrue(start, beginsWith("0012025550123", start))
        assertFalse(beginsWith("+12025550123", "+84"))
        assertTrue(beginsWith("19001234", "1900"))
        assertFalse(beginsWith("19001234", "+1"))
    }

    @Test
    fun `after a call for help nothing is blocked for two days`() {
        val hour = 3_600_000L
        val now = 1_798_000_000_000
        for (ago in listOf(0, 1, 47)) assertTrue(HelpCalls.isWithinPause(now - ago * hour, now))
        for (ago in listOf(49, 10_000)) assertFalse(HelpCalls.isWithinPause(now - ago * hour, now))
        assertFalse("never called", HelpCalls.isWithinPause(0, now))
        assertFalse("the clock was set back", HelpCalls.isWithinPause(now + hour, now))
    }

    @Test
    fun `a beginning without any digit stops nobody`() {
        for (start in listOf("", " ", "+", "abc")) assertFalse(beginsWith("0912345678", start))
    }
}
