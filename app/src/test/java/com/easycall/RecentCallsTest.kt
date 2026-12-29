package com.easycall

import android.provider.CallLog.Calls
import com.easycall.data.CallKind
import com.easycall.data.Face
import com.easycall.data.Line
import com.easycall.data.LoggedCall
import com.easycall.data.Portrait
import com.easycall.data.Saving
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import com.easycall.data.callDetail
import com.easycall.data.callWords
import com.easycall.data.dayLabel
import com.easycall.data.duration
import com.easycall.data.groupByDay
import com.easycall.data.isBlockedByOthers
import com.easycall.data.without
import com.easycall.data.withoutStarts
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentCallsTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val today = LocalDate.of(2026, 12, 24)

    private fun call(
        at: String,
        number: String? = "0900000001",
        savedName: String? = null,
        kind: CallKind = CallKind.Incoming,
        line: Line = Line(null, null),
        blockedByOthers: Boolean = false,
    ) = LoggedCall(
        id = at.hashCode().toLong(), number = number, savedName = savedName, kind = kind,
        startedAt = LocalDateTime.parse(at).atZone(zone).toInstant().toEpochMilli(), seconds = 65,
        line = line, blockedByOthers = blockedByOthers,
    )

    /** [contacts]: number to name, null for a contact that has none. */
    private fun group(vararg calls: LoggedCall, contacts: Map<String, String?> = emptyMap(), rows: Int = 99) =
        groupByDay(calls.toList(), rows, emptyList(), book(contacts), { "<$it>" }, zone, today)

    private fun book(contacts: Map<String, String?>) =
        buildContactBook(contacts.map { (number, name) -> StoredNumber(number.toLong(), name, number) }) { it }

    @Test
    fun `without the removed calls, and without a day that has no others`() {
        val days = group(call("2026-12-24T10:00"), call("2026-12-24T09:00", number = "2"), call("2026-12-23T08:00"))
        val ids = days.flatMap { it.calls }.map { it.id }
        assertEquals(days, days.without(emptySet()))
        assertEquals(listOf(listOf(ids[1])), days.without(setOf(ids[0], ids[2])).map { day -> day.calls.map { it.id } })
    }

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
        assertEquals(listOf("09:05", "Gọi nhỡ", "+84900000001"), listOf(mother.time, mother.words, mother.number))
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
        assertEquals(listOf("<0900000001>", "Gọi nhỡ", null, null), listOf(rang.title, rang.words, rang.detail, rang.saving))
        assertEquals(listOf("<0900000001>", "Đã chặn", "2 lần", Saving.Possible), listOf(blocked.title, blocked.words, blocked.detail, blocked.saving))
    }

    @Test
    fun `calls through another SIM, or blocked by somebody else, keep a row of their own`() {
        val number = "0900000001"
        val rows = group(
            call("2026-12-24T09:06", number, line = Line("phone", "1")), call("2026-12-24T09:05", number, line = Line("phone", "2")),
            call("2026-12-24T09:04", number, line = Line("other", "2")), call("2026-12-24T09:03", number, line = Line("other", "2")),
            call("2026-12-24T09:02", number, kind = CallKind.Blocked), call("2026-12-24T09:01", number, kind = CallKind.Blocked, blockedByOthers = true),
        ).single().calls
        assertEquals(listOf("09:06", "09:05", "09:04", "09:02", "09:01"), rows.map { it.time })
        assertEquals(listOf("Đã chặn" to Saving.Possible, "Máy đã chặn" to null), rows.takeLast(2).map { it.words to it.saving })
    }

    @Test
    fun `who has blocked a call`() {
        val app = "com.easycall"
        fun byOthers(reason: Int, screenedBy: String?) = isBlockedByOthers(reason, screenedBy, app)
        assertFalse("nobody", byOthers(Calls.BLOCK_REASON_NOT_BLOCKED, null))
        assertFalse(byOthers(Calls.BLOCK_REASON_CALL_SCREENING_SERVICE, "com.easycall/com.easycall.BlockService"))
        assertFalse("not said", byOthers(Calls.BLOCK_REASON_CALL_SCREENING_SERVICE, null))
        assertTrue(byOthers(Calls.BLOCK_REASON_CALL_SCREENING_SERVICE, "com.easycall.other/com.easycall.BlockService"))
        assertTrue("the phone's own list", byOthers(Calls.BLOCK_REASON_BLOCKED_NUMBER, null))
    }

    /** What is left of these calls when the numbers that begin with 02 are hidden: their times. */
    private fun shown(vararg calls: LoggedCall, starts: List<String> = listOf("02"), contacts: Map<String, String?> = emptyMap()) =
        calls.toList().withoutStarts(starts, book(contacts)).map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalTime().toString() }

    @Test
    fun `numbers with a blocked beginning are left out, whether that was blocked or had still rung`() {
        val landline = "02471012345"
        val calls = arrayOf(
            call("2026-12-24T09:07", "0912345678", kind = CallKind.Blocked),
            call("2026-12-24T09:06", landline, kind = CallKind.Blocked), call("2026-12-24T09:05", "+842471012345", kind = CallKind.Missed),
            call("2026-12-24T09:04", landline, kind = CallKind.Rejected), call("2026-12-24T09:03", landline),
            call("2026-12-24T09:02", null, kind = CallKind.Blocked), call("2026-12-24T09:01", "0212345678901"),
        )
        assertEquals(listOf("09:07", "09:02"), shown(*calls))
        assertEquals(listOf("09:07", "09:02"), shown(*calls, starts = listOf("+842")))
        assertEquals(calls.size, shown(*calls, starts = emptyList()).size)
        assertEquals(calls.size, shown(*calls, starts = listOf("059")).size)
    }

    @Test
    fun `a contact is never left out, nor a call from this phone, nor who may be calling back`() {
        val landline = "02471012345"
        val missed = call("2026-12-24T09:00", landline, kind = CallKind.Missed)
        assertEquals(emptyList<String>(), shown(missed))
        assertEquals(listOf("09:00"), shown(missed, contacts = mapOf("+842471012345" to "Bệnh viện")))
        assertEquals(listOf("09:00", "08:00"), shown(missed, call("2026-12-18T08:00", "+842471012345", kind = CallKind.Outgoing)))
        assertEquals("called too long ago", listOf("08:00"), shown(missed, call("2026-12-17T08:00", landline, kind = CallKind.Outgoing)))
        assertEquals("the ambulance", listOf("09:00", "10:00"), shown(missed, call("2026-12-22T10:00", "115", kind = CallKind.Outgoing)))
        assertEquals("that was before", listOf("08:00"), shown(missed, call("2026-12-22T08:00", "115", kind = CallKind.Outgoing)))
    }

    @Test
    fun `the newest call tells its day too`() {
        val moments = group(
            call("2026-12-24T14:05", "1"), call("2026-12-23T08:30", "2"), call("2026-12-22T21:07", "3"), call("2025-12-31T00:01", "4"),
        ).flatMap { it.calls }.map { it.moment }
        assertEquals(listOf("14:05 hôm nay", "08:30 hôm qua", "21:07 thứ Ba, 22/12", "00:01 thứ Tư, 31/12/2025"), moments)
    }

    @Test
    fun `every call has a picture`() {
        val (mother, saved, stranger, hidden) = group(
            call("2026-12-24T09:04", "1"), call("2026-12-24T09:03", "2", savedName = "Anh Ba Sửa Xe"),
            call("2026-12-24T09:02", "3", savedName = " 3 "), call("2026-12-24T09:01", null),
            contacts = mapOf("1" to "Mẹ"),
        ).single().calls
        assertEquals(Face.Mother, mother.portrait.face)
        assertEquals("AX", saved.portrait.initials)
        assertEquals("<3>", stranger.title)
        assertEquals(listOf(Portrait(), Portrait()), listOf(stranger.portrait, hidden.portrait))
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
        assertEquals(listOf("9 phút 59 giây", "10 phút", "12 phút"), listOf(599L, 600L, 754L).map { duration(it) })
        assertEquals(listOf("59 giây", "2 phút", "1 giờ"), listOf(59L, 125L, 3725L).map { duration(it, brief = true) })
        assertEquals("1 giờ", duration(3600))
        assertEquals("1 giờ 2 phút", duration(3725))
    }

    @Test
    fun `the home screen says only what no sign tells`() {
        val kinds = listOf(CallKind.Incoming, CallKind.Outgoing, CallKind.Missed, CallKind.Rejected, CallKind.Blocked, CallKind.AnsweredElsewhere)
        val days = group(*kinds.mapIndexed { i, kind -> call("2026-12-24T09:0${9 - i}", number = "$i", kind = kind) }.toTypedArray())
        assertEquals(listOf(null, null, null, null, null, "Nghe ở máy khác"), days.single().calls.map { it.plain })
        assertEquals(listOf("Gọi đến", "Gọi đi", "Gọi nhỡ", "Đã từ chối", "Đã chặn", "Nghe ở máy khác"), days.single().calls.map { it.words.substringBefore(",") })
    }

    @Test
    fun `every sign has its words`() {
        assertEquals("Gọi đi", callWords(CallKind.Outgoing, 5))
        assertEquals("Gọi đi, không nghe máy", callWords(CallKind.Outgoing, 0))
        assertEquals("Máy đã chặn", callWords(CallKind.Blocked, 0, byOthers = true))
    }

    @Test
    fun details() {
        assertEquals("5 giây", callDetail(CallKind.Incoming, 5))
        assertEquals(null, callDetail(CallKind.Incoming, 0))
        assertEquals("Không nghe máy", callDetail(CallKind.Outgoing, 0))
        assertEquals("Không nghe", callDetail(CallKind.Outgoing, 0, brief = true))
        assertEquals(null, callDetail(CallKind.Missed, 20))
        assertEquals(null, callDetail(CallKind.Rejected, 0))
        assertEquals(null, callDetail(CallKind.Blocked, 0))
        assertEquals("Máy chặn · 2 lần", callDetail(CallKind.Blocked, 0, times = 2, byOthers = true))
        assertEquals("2 phút", callDetail(CallKind.Incoming, 125, brief = true))
        assertEquals("Nghe ở máy khác", callDetail(CallKind.AnsweredElsewhere, 60, brief = true))
        for (kind in CallKind.entries) for (seconds in listOf(0L, 7, 125, 3725)) {
            val (detail, brief) = listOf(false, true).map { callDetail(kind, seconds, brief = it).orEmpty() }
            assertTrue("$brief / $detail", brief.length <= detail.length)
        }
    }
}
