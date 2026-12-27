package com.easycall

import android.Manifest.permission.MANAGE_ONGOING_CALLS
import android.app.AppOpsManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.telecom.Call
import android.telecom.CallAudioState.ROUTE_BLUETOOTH
import android.telecom.CallAudioState.ROUTE_EARPIECE
import android.telecom.CallAudioState.ROUTE_SPEAKER
import android.telecom.CallAudioState.ROUTE_WIRED_HEADSET
import android.telecom.InCallService
import android.util.Log

/**
 * Turns the loudspeaker on when a call that came in is answered, wherever that is done. The phone's own app stays the one
 * that shows the call. Android only lets this service take part once it has been allowed to from a computer, see
 * [mayTakePart]; until then it is never started.
 */
@Suppress("DEPRECATION") // What replaced the routes needs Android 14.
class AnswerService : InCallService() {
    private val main = Handler(Looper.getMainLooper())

    private val onState = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_RINGING) return
            call.unregisterCallback(this)
            if (state != Call.STATE_ACTIVE || !settings.answersOnSpeaker.value || calls.size > 1) return
            turnOn()
            // The phone may choose the earpiece itself in the same moment.
            main.postDelayed({ if (callAudioState?.route == ROUTE_EARPIECE) turnOn() }, 600)
        }
    }

    override fun onCallAdded(call: Call) {
        if (call.state == Call.STATE_RINGING) call.registerCallback(onState, main)
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(onState)
        main.removeCallbacksAndMessages(null)
    }

    /** Not for somebody who wears a headset or sits in a car. */
    private fun turnOn() {
        val route = callAudioState?.route
        Log.i("EasyCall", "Answered, sound goes to $route")
        if (route != ROUTE_BLUETOOTH && route != ROUTE_WIRED_HEADSET) setAudioRoute(ROUTE_SPEAKER)
    }

    companion object {
        /**
         * No page of the phone allows it: adb shell appops set com.easycall MANAGE_ONGOING_CALLS allow
         * Older versions of Android do not know this permission.
         */
        fun mayTakePart(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (context.may(MANAGE_ONGOING_CALLS) ||
            context.getSystemService(AppOpsManager::class.java)
                .unsafeCheckOpNoThrow("android:manage_ongoing_calls", Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED)
    }
}
