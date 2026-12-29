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

/** What a call went through, mostly a SIM. Only both together tell one from another. */
data class Line(val component: String?, val id: String?) {
    constructor(account: PhoneAccountHandle) : this(account.componentName.flattenToString(), account.id)
}

/** A row of the phone's call log. [number] is null when the caller hid it. */
data class LoggedCall(
    val id: Long,
    val number: String?,
    val savedName: String?,
    val kind: CallKind,
    val startedAt: Long,
    val seconds: Long,
    val line: Line,
    /** For a blocked call: that it was not this app, so that this app cannot let it ring the next time either. */
    val blockedByOthers: Boolean = false,
    /** For a missed call: that nobody has seen it yet, in whichever app. */
    val isNew: Boolean = false,
)

/** For a call that this app has blocked: whether its number can be saved, which lets it ring the next time, or has been. */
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
    /** What happened, as a sign shows it: `Gọi đến`. */
    val words: String,
    /** What there is to say besides, such as how long it took. */
    val detail: String?,
    /** The same in fewer words. */
    val brief: String?,
    val time: String,
    /** The same with the day: `14:05 hôm nay`. */
    val moment: String,
    val kind: CallKind,
    /** Whether the two have talked. */
    val isAnswered: Boolean,
    /** Null as well where there is only one SIM, and so nothing to tell. */
    val simSlot: Int?,
    val number: String?,
    /** SIM to call back with; null leaves the choice to the phone. */
    val account: PhoneAccountHandle?,
    /** Null when there is nothing to say about it, as for a caller who is in the contacts by name. */
    val saving: Saving?,
    val portrait: Portrait,
    /** Whether it has a number that is not in the contacts. */
    val isStranger: Boolean,
) {
    /** The same without how long it took, and without what the color of the sign tells. */
    val plain: String? get() = brief.takeUnless { kind == CallKind.Incoming || kind == CallKind.Outgoing }
}

data class CallDay(val label: String, val calls: List<RecentCall>)

/** Leaves out the calls with these [ids], and the days that have no others. */
fun List<CallDay>.without(ids: Set<Long>): List<CallDay> =
    if (ids.isEmpty()) this else map { day -> day.copy(calls = day.calls.filter { it.id !in ids }) }.filter { it.calls.isNotEmpty() }

/**
 * The newest calls. Those that [withoutStarts] may leave out come on top of the [limit], so that many of them
 * in a row cannot use it up. [appId] is the name of this app, for telling what it has blocked itself.
 */
fun readCallLog(
    resolver: ContentResolver,
    limit: Int,
    withBlocked: Boolean,
    hiddenStarts: List<String>,
    appId: String,
): List<LoggedCall> {
    val columns = arrayOf(
        Calls._ID,
        Calls.NUMBER,
        Calls.NUMBER_PRESENTATION,
        Calls.CACHED_NAME,
        Calls.TYPE,
        Calls.DATE,
        Calls.DURATION,
        Calls.PHONE_ACCOUNT_ID,
        Calls.PHONE_ACCOUNT_COMPONENT_NAME,
        Calls.BLOCK_REASON,
        Calls.CALL_SCREENING_COMPONENT_NAME,
        Calls.NEW,
        Calls.IS_READ,
    )
    val newest = Calls.CONTENT_URI.buildUpon()
        .appendQueryParameter(Calls.LIMIT_PARAM_KEY, (if (hiddenStarts.isEmpty()) limit else 5 * limit).toString())
        .build()
    // Left out here and not later, again for the sake of the limit.
    val wanted = if (withBlocked) null else "${Calls.TYPE} != ${Calls.BLOCKED_TYPE}"
    return resolver.query(newest, columns, wanted, null, "${Calls.DATE} DESC")?.use { cursor ->
        buildList {
            var count = 0
            while (count < limit && cursor.moveToNext()) {
                val shown = cursor.getInt(2) == Calls.PRESENTATION_ALLOWED
                val call = LoggedCall(
                    id = cursor.getLong(0),
                    number = cursor.getString(1)?.takeIf { shown && it.isNotBlank() },
                    savedName = cursor.getString(3)?.trim()?.ifEmpty { null },
                    kind = CallKind.of(cursor.getInt(4)),
                    startedAt = cursor.getLong(5),
                    seconds = cursor.getLong(6),
                    line = Line(component = cursor.getString(8), id = cursor.getString(7)),
                    blockedByOthers = isBlockedByOthers(cursor.getInt(9), cursor.getString(10), appId),
                    isNew = (cursor.isNull(11) || cursor.getInt(11) != 0) && cursor.getInt(12) == 0,
                )
                add(call)
                if (!call.cameFromOneOf(hiddenStarts)) count++
            }
        }
    }.orEmpty()
}

private fun LoggedCall.cameFromOneOf(starts: List<String>): Boolean =
    number != null && kind != CallKind.Outgoing && starts.any { beginsWith(number, it) }

/**
 * Leaves out everybody who called from a number that begins like one of the [starts], whether that was blocked
 * or had still rung. Not those whom such a beginning does not stop either: somebody in the [contacts], or
 * whom this phone has called itself. They did ring, and may be waiting for an answer.
 */
fun List<LoggedCall>.withoutStarts(starts: List<String>, contacts: ContactBook): List<LoggedCall> {
    if (starts.isEmpty()) return this
    val called = filter { it.kind == CallKind.Outgoing && it.number != null }
        .map { Talk(it.number!!, at = it.startedAt) }
        .groupBy { phoneKey(it.number) }
    val forHelp = HelpCalls.VIETNAM.flatMap { called[it].orEmpty() }
    return filterNot { call ->
        call.cameFromOneOf(starts) && call.number!! !in contacts &&
            !mayBeCallingBack(call.number, called[phoneKey(call.number)].orEmpty() + forHelp, call.startedAt)
    }
}

/**
 * Whether something else has blocked a call, such as the phone's own list of blocked numbers. When the
 * phone does not say, it is taken for this app's doing.
 */
fun isBlockedByOthers(reason: Int, screenedBy: String?, appId: String): Boolean = when (reason) {
    Calls.BLOCK_REASON_NOT_BLOCKED -> false
    Calls.BLOCK_REASON_CALL_SCREENING_SERVICE -> !screenedBy.isNullOrEmpty() && screenedBy.substringBefore('/') != appId
    else -> true
}

/**
 * The newest [rows] rows, split into days, with names looked up in the current contacts. Calls with
 * the same number right after each other share a row, so that one person cannot fill the list, unless [each]
 * call shall have its own.
 */
fun groupByDay(
    calls: List<LoggedCall>,
    rows: Int,
    sims: List<Sim>,
    contacts: ContactBook,
    format: (String) -> String,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
    each: Boolean = false,
): List<CallDay> {
    val byDay = LinkedHashMap<LocalDate, MutableList<RecentCall>>()
    for (run in (if (each) calls.map(::listOf) else inRuns(calls, zone)).take(rows)) {
        val call = run.first()
        val at = call.startedAt(zone)
        val sim = sims.find { it.line == call.line }
        val person = call.number?.let(contacts::personWith)
        val name = person?.name ?: call.number?.let { number -> call.savedName?.let { realName(it, number) } }
        val who = name ?: call.number?.let(format) ?: "Số ẩn"
        byDay.getOrPut(at.toLocalDate()) { ArrayList() } += RecentCall(
            id = call.id,
            who = who,
            // The space must not break, or the count could end up on a line of its own.
            title = if (run.size == 1 || call.kind == CallKind.Blocked) who else "$who\u00A0(${run.size})",
            words = callWords(call.kind, call.seconds, call.blockedByOthers),
            detail = callDetail(call.kind, call.seconds, run.size, call.blockedByOthers),
            brief = callDetail(call.kind, call.seconds, run.size, call.blockedByOthers, brief = true),
            time = clockTime(at.hour, at.minute),
            moment = clockTime(at.hour, at.minute) + " " + shortDay(at.toLocalDate(), today),
            kind = call.kind,
            isAnswered = call.seconds > 0,
            simSlot = sim?.slot?.takeIf { sims.size > 1 },
            number = call.number,
            account = sim?.account,
            saving = when {
                call.kind != CallKind.Blocked || call.blockedByOthers || call.number == null -> null
                person == null -> Saving.Possible
                else -> Saving.Done.takeIf { person.name == null }
            },
            portrait = person?.portrait ?: name?.let(::portraitOf) ?: Portrait(),
            isStranger = call.number != null && person == null,
        )
    }
    return byDay.map { (day, list) -> CallDay(dayLabel(day, today), list) }
}

/**
 * Calls with the same number right after each other, on one day. Those through another SIM stay apart,
 * because a row calls back with the one it shows, and so do blocked calls: only these offer to save the number.
 */
private fun inRuns(calls: List<LoggedCall>, zone: ZoneId): List<List<LoggedCall>> {
    val runs = ArrayList<MutableList<LoggedCall>>()
    var previous: Any? = null
    for (call in calls) {
        val run = listOf(
            call.number?.let(::phoneKey), call.startedAt(zone).toLocalDate(), call.line,
            call.kind == CallKind.Blocked, call.blockedByOthers,
        )
        if (run == previous) runs.last() += call else runs += mutableListOf(call)
        previous = run
    }
    return runs
}

private fun LoggedCall.startedAt(zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(startedAt).atZone(zone)
