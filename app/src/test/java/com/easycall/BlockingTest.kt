package com.easycall

import com.easycall.data.BlockRule
import com.easycall.data.BlockRule.Foreign
import com.easycall.data.BlockRule.Hidden
import com.easycall.data.BlockRule.Starts
import com.easycall.data.BlockRule.Strangers
import com.easycall.data.HelpCalls
import com.easycall.data.StrangerCalls
import com.easycall.data.Talk
import com.easycall.data.alreadyIn
import com.easycall.data.beginsWith
import com.easycall.data.coverageOf
import com.easycall.data.isForeign
import com.easycall.data.mayBeCallingBack
import com.easycall.data.ruleAgainst
import com.easycall.ui.inWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingTest {
    private val all = BlockRule.entries.toSet()

    private fun blocks(number: String?, vararg rules: BlockRule, starts: List<String> = emptyList()) =
        ruleAgainst(number, rules.toSet(), starts) != null

    @Test
    fun `with every rule on, each number is stopped by the one that fits best`() {
        val starts = listOf("024", "+1")
        // Only Strangers lets a second call through, so it must not be blamed when another rule fits too.
        for ((number, rule) in listOf("0912345678" to Strangers, "+12025550123" to Foreign, "02471012345" to Starts, null to Hidden)) {
            assertEquals(rule, ruleAgainst(number, all, starts))
        }
    }

    @Test
    fun `whoever this phone has called may call back for a week`() {
        val day = 24 * 60 * 60 * 1000L
        val now = 1_798_000_000_000
        val called = listOf(Talk("+84 912 345 678", at = now - 6 * day), Talk("02471012345", at = now - 8 * day))
        assertTrue(mayBeCallingBack("0912345678", called, now))
        assertFalse("too long ago", mayBeCallingBack("02471012345", called, now))
        assertFalse("somebody else", mayBeCallingBack("0912345679", called, now))
        assertFalse("nobody called", mayBeCallingBack("0912345678", emptyList(), now))
        assertTrue("no telling", mayBeCallingBack("0912345678", null, now))
    }

    @Test
    fun `after a call for help in the call log anybody may call back for two days`() {
        val hour = 60 * 60 * 1000L
        val now = 1_798_000_000_000
        for (number in listOf("112", "113", "114", "115")) {
            assertTrue(number, mayBeCallingBack("02471012345", listOf(Talk(number, at = now - 47 * hour)), now))
            assertFalse(number, mayBeCallingBack("02471012345", listOf(Talk(number, at = now - 49 * hour)), now))
        }
        assertFalse(mayBeCallingBack("02471012345", listOf(Talk("116", at = now - hour)), now))
    }

    @Test
    fun `a call that begins while the phone rings has come in`() {
        val now = 1_798_000_000_000
        for (ago in listOf(0, 1, 5 * 60_000L)) assertTrue("$ago ms", HelpCalls.cameIn(now - ago, now))
        assertFalse("never rang", HelpCalls.cameIn(0, now))
        assertFalse("the end of that ring was missed", HelpCalls.cameIn(now - 6 * 60_000L, now))
        assertFalse("the clock was set back", HelpCalls.cameIn(now + 1000, now))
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
    fun `what is only the start of a country's code never stops the numbers from here`() {
        for (number in listOf("0912345678", "+84912345678", "0084912345678", "02471012345", "115", "19001234")) {
            for (start in listOf("00", "008", "+", "+8", "001", "0086")) {
                assertFalse("$number should not begin with $start", beginsWith(number, start))
            }
        }
        for (start in listOf("00", "008", "+8", "0086", "86")) assertTrue(start, beginsWith("+8613800138000", start))
        for (start in listOf("00", "001", "+1", "1")) assertTrue(start, beginsWith("0012025550123", start))
        assertFalse(beginsWith("+12025550123", "008"))
        assertTrue("all of this country", listOf("+84", "84", "0084").all { beginsWith("0912345678", it) })
    }

    @Test
    fun `a beginning tells in words what it stops`() {
        val words = listOf("02", "+842", "0084 2", "842").map(::coverageOf)
        assertEquals(List(4) { "Số trong nước bắt đầu bằng 02" }, words)
        assertEquals("Mọi số trong nước", coverageOf("0"))
        assertEquals("Mọi số trong nước", coverageOf("+84"))
        assertEquals("Mọi số nước ngoài", coverageOf("00"))
        assertEquals("Số nước ngoài bắt đầu bằng +8", coverageOf("008"))
        assertEquals("Số bắt đầu bằng 1900 hoặc +1900", coverageOf("1900"))
        for (start in listOf("", "+", " ")) assertNull(start, coverageOf(start))
    }

    @Test
    fun `a beginning that is stopped already need not be added`() {
        assertTrue(alreadyIn(listOf("02"), "+842"))
        assertTrue(alreadyIn(listOf("+842", "09"), "024"))
        assertFalse(alreadyIn(listOf("024"), "02"))
        assertFalse(alreadyIn(emptyList(), "02"))
        assertFalse(alreadyIn(listOf("02"), ""))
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

    @Test
    fun `the settings say in one line whom they turn away`() {
        assertEquals("Số lạ, nước ngoài, số ẩn", inWords(all, starts = emptyList()))
        assertEquals("Số lạ, 2 đầu số", inWords(setOf(Strangers, Starts), listOf("024", "028")))
        assertEquals("1 đầu số", inWords(setOf(Starts), listOf("024")))
        assertEquals("Đang tắt", inWords(setOf(Starts), starts = emptyList()))
        assertEquals("Đang tắt", inWords(emptySet(), listOf("024")))
    }
}
