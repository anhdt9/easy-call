package com.easycall.data

import android.telephony.PhoneNumberUtils

private const val HOME_COUNTRY = "VN"

/**
 * One key per subscriber, however the number was saved: `0912 345 678`, `+84912345678` and
 * `84912345678` all become `0912345678`.
 */
fun phoneKey(number: String): String {
    val kept = buildString {
        for (c in number) {
            if (c in '0'..'9' || c == '*' || c == '#' || (c == '+' && isEmpty())) append(c)
        }
    }
    val national = when {
        kept.startsWith("+84") -> kept.substring(3)
        kept.startsWith("0084") -> kept.substring(4)
        // Nine digits or more after the 84, otherwise it is an ordinary number that starts with 84.
        kept.startsWith("84") && kept.length >= 11 -> kept.substring(2)
        else -> return kept
    }
    return "0" + national.trimStart('0')
}

/** Whether the number carries the code of another country: `+1…`, `001…`, or a full `1202…` without the plus. */
fun isForeign(number: String): Boolean {
    val key = phoneKey(number)
    // Every number here starts with a 0, except short ones such as 113 and 1900 1234.
    return key.startsWith("+") || key.startsWith("00") || (key.length >= 11 && !key.startsWith("0"))
}

/** Whether the number begins with [start], whichever way either is written: `091`, `+8491` or `8491`. */
fun beginsWith(number: String, start: String): Boolean {
    val wanted = start.filter { it in '0'..'9' || it == '+' }
    if (wanted.none { it in '0'..'9' }) return false
    val key = phoneKey(number)
    val spellings = when {
        isForeign(key) -> key.trimStart('+', '0').let { listOf("+$it", "00$it", it) }
        key.startsWith("0") -> key.substring(1).let { listOf("0$it", "+84$it", "0084$it", "84$it") }
        else -> listOf(key)
    }
    return spellings.any { it.startsWith(wanted) }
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
