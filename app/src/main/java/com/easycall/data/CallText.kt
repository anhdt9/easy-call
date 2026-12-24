package com.easycall.data

import java.time.LocalDate

fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Hôm nay"
    today.minusDays(1) -> "Hôm qua"
    else -> buildString {
        append(weekdays[day.dayOfWeek.value - 1])
        append(", ").append(day.dayOfMonth).append(" tháng ").append(day.monthValue)
        if (day.year != today.year) append(", ").append(day.year)
    }
}

private val weekdays =
    arrayOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật")

fun clockTime(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

fun duration(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return when {
        h > 0 -> if (m > 0) "$h giờ $m phút" else "$h giờ"
        m > 0 -> if (s > 0) "$m phút $s giây" else "$m phút"
        else -> "$s giây"
    }
}

/** What happened in the call, in words: the arrow alone is easy to misread. [times] counts blocked calls in a row. */
fun callDetail(kind: CallKind, seconds: Long, times: Int = 1): String {
    val label = when (kind) {
        CallKind.Incoming -> "Gọi đến"
        CallKind.Outgoing -> "Gọi đi"
        CallKind.Missed -> return "Gọi nhỡ"
        CallKind.Rejected -> return "Đã từ chối"
        CallKind.Blocked -> return if (times > 1) "Đã chặn $times lần" else "Đã chặn"
        CallKind.Voicemail -> "Hộp thư thoại"
        CallKind.AnsweredElsewhere -> "Nghe ở máy khác"
        CallKind.Unknown -> "Cuộc gọi"
    }
    return when {
        seconds > 0 -> "$label · ${duration(seconds)}"
        kind == CallKind.Outgoing -> "$label · Không nghe máy"
        else -> label
    }
}
