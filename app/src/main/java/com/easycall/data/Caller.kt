package com.easycall.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

class Caller(context: Context) {
    private val telecom = context.getSystemService(TelecomManager::class.java)
    private var lastCallAt = -DOUBLE_TAP_MS

    /** Calls straight away. [account] picks the SIM; null uses the phone's default. */
    @SuppressLint("MissingPermission")
    fun call(number: String, account: PhoneAccountHandle?) {
        // A shaky double tap must not start a second call on top of the first.
        val now = SystemClock.elapsedRealtime()
        if (now - lastCallAt < DOUBLE_TAP_MS) return
        lastCallAt = now

        val extras = Bundle()
        if (account != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, account)
        telecom.placeCall(Uri.fromParts("tel", number, null), extras)
    }

    private companion object {
        const val DOUBLE_TAP_MS = 2_000L
    }
}
