package com.easycall.data

import android.content.Context

/**
 * Remembers when strangers last called. One who tries again at once mostly has a reason: the
 * hospital, a driver at the door, a child with somebody else's phone.
 */
class StrangerCalls(context: Context) {
    /** Number to time. On disk, because the app may have to start again between the two calls. */
    private val prefs = context.getSharedPreferences("strangers", Context.MODE_PRIVATE)

    /** To be told about every call of a stranger, made [at] that time. True when the same one called just before. */
    fun isRepeated(number: String, at: Long): Boolean {
        val key = phoneKey(number)
        val repeated = isSoonAfter(prefs.getLong(key, 0), at)
        forgetBefore(at)
        prefs.edit().putLong(key, at).apply()
        return repeated
    }

    /** Leaves only the numbers that still count for a call at the time [now]. */
    fun forgetBefore(now: Long) {
        val outdated = prefs.all.filterValues { !isSoonAfter(it as Long, now) && it != now }.keys
        if (outdated.isNotEmpty()) prefs.edit().apply { outdated.forEach(::remove) }.apply()
    }

    fun forgetAll() = prefs.edit().clear().apply()

    companion object {
        /** Also stated on the settings page. */
        const val MINUTES = 5

        /** Not true for one and the same call, in case a phone asks twice about it. */
        fun isSoonAfter(earlier: Long, call: Long): Boolean = call - earlier in 1..MINUTES * 60_000L
    }
}
