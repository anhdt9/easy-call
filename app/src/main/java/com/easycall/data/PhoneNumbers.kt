package com.easycall.data

import android.telephony.PhoneNumberUtils

private const val HOME_COUNTRY = "VN"

/**
 * One key per subscriber, however the number was saved: `0912 345 678`, `+84912345678` and `84912345678` all
 * become `0912345678`; `+1 202…`, `001202…` and `1202…` all become `+1202…`. Short numbers and codes with a
 * `*` or `#` stay as they are.
 */
fun phoneKey(number: String): String {
    val kept = buildString {
        for (c in number) {
            if (c in '0'..'9' || c == '*' || c == '#' || (c == '+' && isEmpty())) append(c)
        }
    }
    if ('*' in kept || '#' in kept) return kept
    val national = when {
        kept.startsWith("+84") -> kept.substring(3)
        kept.startsWith("0084") -> kept.substring(4)
        // Nine digits or more after the 84, otherwise it is an ordinary number that starts with 84.
        kept.startsWith("84") && kept.length >= 11 -> kept.substring(2)
        kept.startsWith("00") && kept.trimStart('0').length >= 7 -> return "+" + kept.trimStart('0')
        // Every number here starts with a 0, except short ones such as 113 and 1900 1234.
        kept.length >= 11 && kept[0] in '1'..'9' -> return "+$kept"
        else -> return kept
    }
    return "0" + national.trimStart('0')
}

/** Whether the number carries the code of another country: `+1…`, `001…`, or a full `1202…` without the plus. */
fun isForeign(number: String): Boolean = phoneKey(number).run { startsWith("+") || startsWith("00") }

/** Whether the number begins with [start], whichever way either is written: `091`, `+8491` or `8491`. */
fun beginsWith(number: String, start: String): Boolean {
    val wanted = startKey(start) ?: return false
    val key = phoneKey(number)
    return key.startsWith(wanted) || (wanted[0] in '1'..'9' && key.startsWith("+$wanted"))
}

/**
 * The start of a number, written like a [phoneKey]. Null when it has no digit. What is only the start of a
 * country's code stands for foreign numbers: `00` for all of them and `008` for `+8…`. It must not stop the
 * numbers of this country, just because these can be written as `0084…` too.
 */
private fun startKey(start: String): String? {
    val wanted = start.filterIndexed { i, c -> c in '0'..'9' || (c == '+' && i == 0) }
    return when {
        wanted.none { it in '0'..'9' } -> null
        wanted.startsWith("+84") -> "0" + wanted.substring(3).trimStart('0')
        wanted.startsWith("0084") -> "0" + wanted.substring(4).trimStart('0')
        wanted.startsWith("84") -> "0" + wanted.substring(2).trimStart('0')
        wanted.startsWith("00") -> "+" + wanted.trimStart('0')
        else -> wanted
    }
}

/** Which numbers [beginsWith] finds, in words. Null when [start] has no digit. */
fun coverageOf(start: String): String? {
    val wanted = startKey(start) ?: return null
    return when {
        wanted == "0" -> "Mọi số trong nước"
        wanted == "+" -> "Mọi số nước ngoài"
        wanted[0] == '0' -> "Số trong nước bắt đầu bằng $wanted"
        wanted[0] == '+' -> "Số nước ngoài bắt đầu bằng $wanted"
        else -> "Số bắt đầu bằng $wanted hoặc +$wanted"
    }
}

/** Whether everybody whose number begins with [start] is already found by one of these [starts]. */
fun alreadyIn(starts: List<String>, start: String): Boolean {
    val wanted = startKey(start) ?: return false
    return starts.any { startKey(it)?.let(wanted::startsWith) == true }
}

/** The number as people here read it: `0912 345 678`, also when it was saved as `+84912345678`. */
fun displayNumber(number: String): String {
    val key = phoneKey(number)
    val grouping = Grouping.of(key)
    if (grouping != null && key.length == grouping.length) return grouping.apply(key)
    return PhoneNumberUtils.formatNumber(number, HOME_COUNTRY) ?: number
}

/** The same while the number is still being typed: `0912 34`. */
fun displayTyped(typed: String): String {
    val grouping = Grouping.of(typed)
    return if (grouping != null && typed.length <= grouping.length) grouping.apply(typed) else typed
}

/**
 * How Vietnamese numbers are written: how long they are, and after which digits the spaces go. Done
 * by hand because older Android versions group them differently.
 */
private enum class Grouping(val length: Int, private val first: Int, private val second: Int) {
    Mobile(10, 4, 7), BigCity(11, 3, 7), Landline(11, 4, 8);

    fun apply(digits: String): String =
        listOf(digits.take(first), digits.take(second).drop(first), digits.drop(second))
            .filter { it.isNotEmpty() }
            .joinToString(" ")

    companion object {
        fun of(digits: String): Grouping? = when {
            digits.length < 2 || digits.any { it !in '0'..'9' } -> null
            digits.startsWith("024") || digits.startsWith("028") -> BigCity
            digits.startsWith("02") -> Landline
            digits[0] == '0' && digits[1] in "35789" -> Mobile
            else -> null
        }
    }
}
