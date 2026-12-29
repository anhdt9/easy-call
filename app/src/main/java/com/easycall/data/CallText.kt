package com.easycall.data

import java.time.LocalDate

const val TODAY = "Hôm nay"

fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> TODAY
    today.minusDays(1) -> "Hôm qua"
    else -> buildString {
        append(weekdays[day.dayOfWeek.value - 1])
        append(", ").append(day.dayOfMonth).append(" tháng ").append(day.monthValue)
        if (day.year != today.year) append(", ").append(day.year)
    }
}

/** The same in fewer letters, to go behind a time: `hôm nay`, `thứ Ba, 22/12`. */
fun shortDay(day: LocalDate, today: LocalDate): String = when (day) {
    today, today.minusDays(1) -> dayLabel(day, today)
    else -> "${weekdays[day.dayOfWeek.value - 1]}, ${day.dayOfMonth}/${day.monthValue}" + if (day.year != today.year) "/${day.year}" else ""
}.replaceFirstChar(Char::lowercase)

private val weekdays =
    arrayOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật")

fun clockTime(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

/** In fewer words the longer it was: nobody asks for the seconds of a long talk. When [brief], no more than one number. */
fun duration(seconds: Long, brief: Boolean = false): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return when {
        h > 0 -> if (m > 0 && !brief) "$h giờ $m phút" else "$h giờ"
        m > 0 -> if (s > 0 && m < 10 && !brief) "$m phút $s giây" else "$m phút"
        else -> "$s giây"
    }
}

/** What the sign of a call says, in words for those who have the screen read out. [byOthers] tells that it was not this app which blocked it. */
fun callWords(kind: CallKind, seconds: Long, byOthers: Boolean = false): String = when (kind) {
    CallKind.Incoming -> "Gọi đến"
    CallKind.Outgoing -> if (seconds > 0) "Gọi đi" else "Gọi đi, không nghe máy"
    CallKind.Missed -> "Gọi nhỡ"
    CallKind.Rejected -> "Đã từ chối"
    CallKind.Blocked -> if (byOthers) "Máy đã chặn" else "Đã chặn"
    CallKind.Voicemail -> "Hộp thư thoại"
    CallKind.AnsweredElsewhere -> "Nghe ở máy khác"
    CallKind.Unknown -> "Cuộc gọi"
}

/**
 * What the sign of a call leaves open, or null: how long it took, or how many [times] in a row somebody was blocked.
 * The rarest kinds have no sign that anybody would know, so these are named. [brief] is for where there is little room.
 */
fun callDetail(kind: CallKind, seconds: Long, times: Int = 1, byOthers: Boolean = false, brief: Boolean = false): String? = when (kind) {
    CallKind.Missed, CallKind.Rejected -> null
    CallKind.Blocked -> listOfNotNull("Máy chặn".takeIf { byOthers }, "$times lần".takeIf { times > 1 }).joinToString(" · ").ifEmpty { null }
    CallKind.Incoming -> if (seconds > 0) duration(seconds, brief) else null
    CallKind.Outgoing -> if (seconds > 0) duration(seconds, brief) else if (brief) "Không nghe" else "Không nghe máy"
    else -> callWords(kind, seconds) + if (seconds > 0 && !brief) " · ${duration(seconds)}" else ""
}
