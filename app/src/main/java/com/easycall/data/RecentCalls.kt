package com.easycall.data

import android.content.ContentResolver
import android.provider.CallLog.Calls
import android.telecom.PhoneAccountHandle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class CallKind {
    Incoming, Outgoing, Missed, Rejected, Blocked, Voicemail, AnsweredElsewhere, Unknown;

    companion object {
        fun of(type: Int): CallKind = when (type) {
            Calls.INCOMING_TYPE -> Incoming
            Calls.OUTGOING_TYPE -> Outgoing
            Calls.MISSED_TYPE -> Missed
            Calls.REJECTED_TYPE -> Rejected
            Calls.BLOCKED_TYPE -> Blocked
            Calls.VOICEMAIL_TYPE -> Voicemail
            Calls.ANSWERED_EXTERNALLY_TYPE -> AnsweredElsewhere
            else -> Unknown
        }
    }
}

/** A row of the phone's call log. [number] is null when the caller hid it. */
data class LoggedCall(
    val id: Long,
    val number: String?,
    val savedName: String?,
    val kind: CallKind,
    val startedAt: Long,
    val seconds: Long,
    val accountId: String?,
)

/** For a blocked call: whether its number can be saved, which lets it ring the next time, or has been. */
enum class Saving { Possible, Done }

/**
 * A row of the card, with every text ready so that drawing it is cheap. It stands for one call or for
 * several that followed each other, and then tells about the newest.
 */
data class RecentCall(
    val id: Long,
    /** The name, or the number. */
    val who: String,
    /** The same with the number of calls: `Mẹ (3)`. */
    val title: String,
    val detail: String,
    val time: String,
    val kind: CallKind,
    val simSlot: Int?,
    val number: String?,
    /** SIM to call back with; null leaves the choice to the phone. */
    val account: PhoneAccountHandle?,
    /** Null when there is nothing to say about it, as for a caller who is in the contacts by name. */
    val saving: Saving?,
)

data class CallDay(val label: String, val calls: List<RecentCall>)

fun readCallLog(resolver: ContentResolver, limit: Int, withBlocked: Boolean): List<LoggedCall> {
    val columns = arrayOf(
        Calls._ID,
        Calls.NUMBER,
        Calls.NUMBER_PRESENTATION,
        Calls.CACHED_NAME,
        Calls.TYPE,
        Calls.DATE,
        Calls.DURATION,
        Calls.PHONE_ACCOUNT_ID,
    )
    val newest = Calls.CONTENT_URI.buildUpon()
        .appendQueryParameter(Calls.LIMIT_PARAM_KEY, limit.toString())
        .build()
    // Left out here and not later, so that many blocked calls in a row cannot use up the limit.
    val wanted = if (withBlocked) null else "${Calls.TYPE} != ${Calls.BLOCKED_TYPE}"
    return resolver.query(newest, columns, wanted, null, "${Calls.DATE} DESC")?.use { cursor ->
        buildList {
            while (size < limit && cursor.moveToNext()) {
                val shown = cursor.getInt(2) == Calls.PRESENTATION_ALLOWED
                add(
                    LoggedCall(
                        id = cursor.getLong(0),
                        number = cursor.getString(1)?.takeIf { shown && it.isNotBlank() },
                        savedName = cursor.getString(3)?.trim()?.ifEmpty { null },
                        kind = CallKind.of(cursor.getInt(4)),
                        startedAt = cursor.getLong(5),
                        seconds = cursor.getLong(6),
                        accountId = cursor.getString(7),
                    )
                )
            }
        }
    }.orEmpty()
}

/**
 * The newest [rows] rows, split into days, with names looked up in the current contacts. Calls with
 * the same number right after each other share a row, so that one person cannot fill the list.
 */
fun groupByDay(
    calls: List<LoggedCall>,
    rows: Int,
    sims: List<Sim>,
    contacts: ContactBook,
    format: (String) -> String,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): List<CallDay> {
    val byDay = LinkedHashMap<LocalDate, MutableList<RecentCall>>()
    for (run in inRuns(calls, zone).take(rows)) {
        val call = run.first()
        val at = call.startedAt(zone)
        val sim = sims.find { it.account.id == call.accountId }
        val name = call.number?.let(contacts::nameOf)
        val who = when {
            call.number == null -> "Số ẩn"
            else -> name ?: call.savedName ?: format(call.number)
        }
        byDay.getOrPut(at.toLocalDate()) { ArrayList() } += RecentCall(
            id = call.id,
            who = who,
            // The space must not break, or the count could end up on a line of its own.
            title = if (run.size == 1 || call.kind == CallKind.Blocked) who else "$who\u00A0(${run.size})",
            detail = callDetail(call.kind, call.seconds, run.size),
            time = clockTime(at.hour, at.minute),
            kind = call.kind,
            simSlot = sim?.slot,
            number = call.number,
            account = sim?.account,
            saving = when {
                call.kind != CallKind.Blocked || call.number == null || name != null -> null
                call.number in contacts -> Saving.Done
                else -> Saving.Possible
            },
        )
    }
    return byDay.map { (day, list) -> CallDay(dayLabel(day, today), list) }
}

/**
 * Calls with the same number right after each other, on one day. Blocked calls and others stay
 * apart: only a blocked one offers to save the number.
 */
private fun inRuns(calls: List<LoggedCall>, zone: ZoneId): List<List<LoggedCall>> {
    val runs = ArrayList<MutableList<LoggedCall>>()
    var previous: Any? = null
    for (call in calls) {
        val run = Triple(call.number?.let(::phoneKey), call.startedAt(zone).toLocalDate(), call.kind == CallKind.Blocked)
        if (run == previous) runs.last() += call else runs += mutableListOf(call)
        previous = run
    }
    return runs
}

private fun LoggedCall.startedAt(zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(startedAt).atZone(zone)
