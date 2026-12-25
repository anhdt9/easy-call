package com.easycall.data

import android.content.Context
import android.telephony.TelephonyManager
import android.telephony.TelephonyManager.EXTRA_STATE_IDLE
import android.telephony.TelephonyManager.EXTRA_STATE_OFFHOOK
import android.telephony.TelephonyManager.EXTRA_STATE_RINGING

/**
 * Remembers when this phone last called for help. The ambulance may call back from any number, so
 * nothing is blocked for two days after that. Android pauses its own blocking for just as long.
 */
class HelpCalls(context: Context) {
    private val telephony = context.getSystemService(TelephonyManager::class.java)

    /** Outside the encrypted storage: a call for help can also be made before the first unlock. */
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("help", Context.MODE_PRIVATE)

    /**
     * To be told whenever a [sim] rings, is in a call or is not any more. Android tells each of these twice,
     * once without the [number], and the app may have to start again in between. A caller who pretends to be
     * the police must not end the blocking, so it is kept for each SIM whether the call under way came in.
     */
    fun onState(sim: Int, state: String?, number: String?) {
        val rangAt = "rang_at_$sim"
        when (state) {
            EXTRA_STATE_RINGING -> prefs.edit().putLong(rangAt, System.currentTimeMillis()).apply()
            EXTRA_STATE_IDLE -> if (rangAt in prefs) prefs.edit().remove(rangAt).apply()
            EXTRA_STATE_OFFHOOK ->
                if (number != null && !cameIn(prefs.getLong(rangAt, 0), System.currentTimeMillis())) onCalled(number)
        }
    }

    /** To be told about every number that this phone surely has called itself. */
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

        /** No phone rings as long as that. An older ring is one whose end the app has missed. */
        private const val LONGEST_RING_MS = 5 * 60_000L

        /** Any help, police, fire, ambulance. */
        val VIETNAM = setOf("112", "113", "114", "115")

        fun isWithinPause(calledAt: Long, now: Long): Boolean = now - calledAt in 0..PAUSE_MS

        /** Whether a call that begins [now] is the one that has been ringing since [rangAt]. */
        fun cameIn(rangAt: Long, now: Long): Boolean = now - rangAt in 0..LONGEST_RING_MS
    }
}
