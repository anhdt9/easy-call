package com.easycall

import com.easycall.data.CallKind
import com.easycall.data.LoggedCall
import com.easycall.data.Saving
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import com.easycall.data.callDetail
import com.easycall.data.dayLabel
import com.easycall.data.duration
import com.easycall.data.groupByDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentCallsTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val today = LocalDate.of(2026, 12, 24)

    private fun call(
        at: String,
        number: String? = "0900000001",
        savedName: String? = null,
        kind: CallKind = CallKind.Incoming,
    ) = LoggedCall(
        id = at.hashCode().toLong(), number = number, savedName = savedName, kind = kind,
        startedAt = LocalDateTime.parse(at).atZone(zone).toInstant().toEpochMilli(), seconds = 65, accountId = null,
    )

    /** [contacts]: number to name, null for a contact that has none. */
    private fun group(vararg calls: LoggedCall, contacts: Map<String, String?> = emptyMap(), rows: Int = 99) =
        groupByDay(calls.toList(), rows, emptyList(), book(contacts), { "<$it>" }, zone, today)

    private fun book(contacts: Map<String, String?>) =
        buildContactBook(contacts.map { (number, name) -> StoredNumber(number.toLong(), name, number) }) { it }

    @Test
    fun `calls are split by local day, newest first`() {
        val days = group(
            call("2026-12-24T00:00"), call("2026-12-23T23:59"), call("2026-12-23T08:05", number = "2"), call("2026-12-22T18:17"),
        )
        assertEquals(listOf("Hôm nay", "Hôm qua", "Thứ Ba, 22 tháng 12"), days.map { it.label })
        assertEquals(listOf(listOf("00:00"), listOf("23:59", "08:05"), listOf("18:17")), days.map { d -> d.calls.map { it.time } })
    }

    @Test
    fun `calls with the same number in a row share the row of the newest`() {
        val (mother, stranger, before) = group(
            call("2026-12-24T09:05", number = "+84900000001", kind = CallKind.Missed),
            call("2026-12-24T09:04", number = "0900000001", kind = CallKind.Outgoing),
            call("2026-12-24T09:03", number = "0900 000 001"),
            call("2026-12-24T09:02", number = "0911222333"),
            call("2026-12-24T09:01", number = "0900000001"),
            contacts = mapOf("0900000001" to "Mẹ"),
        ).single().calls
        assertEquals("Mẹ\u00A0(3)", mother.title)
        assertEquals("Mẹ", mother.who)
        assertEquals(listOf("09:05", "Gọi nhỡ", "+84900000001"), listOf(mother.time, mother.detail, mother.number))
        assertEquals("<0911222333>", stranger.title)
        assertEquals("Mẹ", before.title)
    }

    @Test
    fun `hidden callers in a row share a row too`() {
        val (hidden, other) = group(
            call("2026-12-24T09:03", number = null), call("2026-12-24T09:02", number = null), call("2026-12-24T09:01"),
        ).single().calls
        assertEquals("Số ẩn\u00A0(2)", hidden.title)
        assertEquals("<0900000001>", other.title)
    }

    @Test
    fun `midnight ends a row`() {
        val days = group(call("2026-12-24T00:01"), call("2026-12-23T23:59"), call("2026-12-23T23:58"))
        assertEquals(listOf("<0900000001>", "<0900000001>\u00A0(2)"), days.map { it.calls.single().title })
    }

    @Test
    fun `blocked calls keep a row of their own`() {
        val (rang, blocked) = group(
            call("2026-12-24T09:03", kind = CallKind.Missed),
            call("2026-12-24T09:02", kind = CallKind.Blocked),
            call("2026-12-24T09:01", kind = CallKind.Blocked),
        ).single().calls
        assertEquals(listOf("<0900000001>", "Gọi nhỡ", null), listOf(rang.title, rang.detail, rang.saving))
        assertEquals(listOf("<0900000001>", "Đã chặn 2 lần", Saving.Possible), listOf(blocked.title, blocked.detail, blocked.saving))
    }

    @Test
    fun `the limit counts rows, not calls`() {
        val calls = arrayOf(
            call("2026-12-24T09:04", number = "1"), call("2026-12-24T09:03", number = "1"),
            call("2026-12-24T09:02", number = "2"), call("2026-12-24T09:01", number = "2"), call("2026-12-24T09:00", number = "3"),
        )
        assertEquals(listOf("<1>\u00A0(2)", "<2>\u00A0(2)"), group(*calls, rows = 2).single().calls.map { it.title })
        assertEquals(3, group(*calls, rows = 5).single().calls.size)
    }

    @Test
    fun `title is the contact, else the saved name, else the number`() {
        val (known, saved, bare, hidden) = group(
            call("2026-12-24T09:03", number = "1", savedName = "Cũ"),
            call("2026-12-24T09:02", number = "2", savedName = "Cũ"),
            call("2026-12-24T09:01", number = "3"),
            call("2026-12-24T09:00", number = null),
            contacts = mapOf("1" to "Mẹ"),
        ).single().calls
        assertEquals("Mẹ", known.title)
        assertEquals("Cũ", saved.title)
        assertEquals("<3>", bare.title)
        assertEquals("Số ẩn", hidden.title)
        assertNull(hidden.number)
    }

    @Test
    fun `only a blocked number that is not in the contacts can be saved`() {
        val contacts = mapOf("0900000001" to "Mẹ", "0900000002" to null)
        fun saving(number: String?, kind: CallKind) =
            group(call("2026-12-24T09:00", number, kind = kind), contacts = contacts).single().calls.single().saving

        assertEquals(Saving.Possible, saving("0911222333", CallKind.Blocked))
        assertEquals(Saving.Done, saving("+84900000002", CallKind.Blocked))
        assertNull(saving("0900000001", CallKind.Blocked))
        assertNull(saving(null, CallKind.Blocked))
        for (kind in CallKind.entries - CallKind.Blocked) assertNull(kind.name, saving("0911222333", kind))
    }

    @Test
    fun `day labels`() {
        assertEquals("Chủ Nhật, 20 tháng 12", dayLabel(LocalDate.of(2026, 12, 20), today))
        assertEquals("Thứ Tư, 31 tháng 12, 2025", dayLabel(LocalDate.of(2025, 12, 31), today))
        assertEquals("Hôm qua", dayLabel(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun durations() {
        assertEquals("5 giây", duration(5))
        assertEquals("1 phút", duration(60))
        assertEquals("2 phút 5 giây", duration(125))
        assertEquals("1 giờ", duration(3600))
        assertEquals("1 giờ 2 phút", duration(3725))
    }

    @Test
    fun details() {
        assertEquals("Gọi đến · 5 giây", callDetail(CallKind.Incoming, 5))
        assertEquals("Gọi đi · Không nghe máy", callDetail(CallKind.Outgoing, 0))
        assertEquals("Gọi nhỡ", callDetail(CallKind.Missed, 20))
        assertEquals("Đã từ chối", callDetail(CallKind.Rejected, 0))
        assertEquals("Đã chặn", callDetail(CallKind.Blocked, 0))
    }
}
