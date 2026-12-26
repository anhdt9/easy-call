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

/**
 * What happened in the call, in words: the arrow alone is easy to misread. [times] counts blocked calls in a
 * row, [byOthers] tells that it was not this app which blocked them. [brief] is for where there is little room.
 */
fun callDetail(kind: CallKind, seconds: Long, times: Int = 1, byOthers: Boolean = false, brief: Boolean = false): String {
    val label = when (kind) {
        CallKind.Incoming -> "Gọi đến"
        CallKind.Outgoing -> "Gọi đi"
        CallKind.Missed -> return "Gọi nhỡ"
        CallKind.Rejected -> return "Đã từ chối"
        CallKind.Blocked -> return (if (byOthers) "Máy đã chặn" else "Đã chặn") + if (times > 1) " $times lần" else ""
        CallKind.Voicemail -> "Hộp thư thoại"
        CallKind.AnsweredElsewhere -> "Nghe ở máy khác"
        CallKind.Unknown -> "Cuộc gọi"
    }
    return when {
        brief && kind == CallKind.AnsweredElsewhere -> label
        seconds > 0 -> "$label · ${duration(seconds, brief)}"
        kind == CallKind.Outgoing -> if (brief) "Không nghe máy" else "$label · Không nghe máy"
        else -> label
    }
}
