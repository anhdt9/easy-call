package com.easycall.data

import android.content.Context
import android.telephony.TelephonyManager

/**
 * Remembers when this phone last called for help. The ambulance may call back from any number, so
 * nothing is blocked for two days after that. Android pauses its own blocking for just as long.
 */
class HelpCalls(context: Context) {
    private val telephony = context.getSystemService(TelephonyManager::class.java)

    /** Outside the encrypted storage: a call for help can also be made before the first unlock. */
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("help", Context.MODE_PRIVATE)

    /** To be told about every number this phone calls. */
    fun onCalled(number: String) {
        if (number in VIETNAM || isKnownToAndroid(number)) prefs.edit().putLong(CALLED_AT, System.currentTimeMillis()).apply()
    }

    fun mayCallBack(): Boolean = isWithinPause(calledAt = prefs.getLong(CALLED_AT, 0), now = System.currentTimeMillis())

    /** Also knows the numbers of the country the phone is in. */
    private fun isKnownToAndroid(number: String) = try {
        telephony.isEmergencyNumber(number)
    } catch (_: RuntimeException) {
        false // Telephony is not running.
    }

    companion object {
        private const val CALLED_AT = "called_at"
        private const val PAUSE_MS = 2 * 24 * 60 * 60 * 1000L

        /** Any help, police, fire, ambulance. */
        private val VIETNAM = setOf("112", "113", "114", "115")

        fun isWithinPause(calledAt: Long, now: Long): Boolean = now - calledAt in 0..PAUSE_MS
    }
}
