package com.easycall.data

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.util.Log
import android.widget.Toast

class Caller(private val context: Context) {
    private val telecom = context.getSystemService(TelecomManager::class.java)
    private var lastCallAt = -DOUBLE_TAP_MS

    /**
     * Calls straight away. [account] picks the SIM; null leaves that to the phone. When the app may not call,
     * the phone's own app opens with the number filled in, and says so: one more touch is needed there.
     */
    @SuppressLint("MissingPermission") // Without it, see above.
    fun call(number: String, account: PhoneAccountHandle?) {
        // A shaky double tap must not start a second call on top of the first.
        val now = SystemClock.elapsedRealtime()
        if (now - lastCallAt < DOUBLE_TAP_MS) return
        lastCallAt = now

        val extras = Bundle()
        if (account != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, account)
        try {
            telecom.placeCall(Uri.fromParts("tel", number, null), extras)
        } catch (refused: RuntimeException) {
            Log.w("EasyCall", "Could not call", refused)
            openPhoneApp(number)
        }
    }

    /** The phone's own app for calls, with the [number] filled in. */
    private fun openPhoneApp(number: String) {
        val message = try {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "Hãy bấm nút gọi thêm một lần nữa"
        } catch (_: ActivityNotFoundException) {
            "Máy này không gọi điện được"
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    private companion object {
        const val DOUBLE_TAP_MS = 2_000L
    }
}
