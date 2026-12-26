package com.easycall

import com.easycall.MissedCalls.Companion.missedAfter
import com.easycall.MissedCalls.Companion.namesOf
import com.easycall.data.CallKind
import com.easycall.data.Line
import com.easycall.data.LoggedCall
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import org.junit.Assert.assertEquals
import org.junit.Test

class MissedCallsTest {
    private fun call(id: Long, number: String? = "0900000001", kind: CallKind = CallKind.Missed, isNew: Boolean = true) =
        LoggedCall(id, number, savedName = null, kind, startedAt = id, seconds = 0, Line(null, null), isNew = isNew)

    private val contacts = buildContactBook(listOf(StoredNumber(1, "Mẹ", "0900000001"))) { it }

    @Test
    fun `only missed calls count, and only those after the last look`() {
        val calls = listOf(call(9), call(8, kind = CallKind.Blocked), call(7, kind = CallKind.Incoming), call(6), call(5), call(4))
        assertEquals(listOf(9L, 6L), missedAfter(5, calls).map { it.id })
        assertEquals(emptyList<LoggedCall>(), missedAfter(9, calls))
    }

    @Test
    fun `a call that has been seen in the phone's own app does not count`() =
        assertEquals(listOf(3L), missedAfter(0, listOf(call(3), call(2, isNew = false))).map { it.id })

    @Test
    fun `everybody is named once`() {
        val calls = listOf(call(4), call(3, number = "+84900000001"), call(2, number = "0911"), call(1, number = null))
        assertEquals("Mẹ, <0911>, Số ẩn", namesOf(calls, contacts) { "<$it>" })
    }
}
