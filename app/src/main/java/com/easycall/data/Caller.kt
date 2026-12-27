package com.easycall.data

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Somebody to call, and with which SIM. */
class Call(val number: String, val account: PhoneAccountHandle?)

class Caller(private val context: Context, private val settings: Settings) {
    val pocket = Pocket(context)
    private val _doubtful = MutableStateFlow<Call?>(null)

    /** A call that may have been touched off in a pocket. It waits for a second touch, at another place. */
    val doubtful: StateFlow<Call?> = _doubtful.asStateFlow()

    fun forgetDoubtful() {
        _doubtful.value = null
    }

    private val telecom = context.getSystemService(TelecomManager::class.java)
    private var lastCallAt = -DOUBLE_TAP_MS

    /** Calls straight away, unless the phone seems to be in a pocket. Help can always be called. */
    fun call(number: String, account: PhoneAccountHandle?) {
        if (pocket.isCovered && number !in HelpCalls.VIETNAM) _doubtful.value = Call(number, account) else callNow(number, account)
    }

    /** The same for a touch outside the app. [ask] has to bring up the screen that shows [doubtful]. */
    fun callFromOutside(number: String, ask: () -> Unit) = pocket.look { covered ->
        if (covered && number !in HelpCalls.VIETNAM) {
            _doubtful.value = Call(number, account = null)
            ask()
        } else {
            callNow(number, account = null)
        }
    }

    /**
     * [account] picks the SIM; null leaves that to the phone. When the app may not call,
     * the phone's own app opens with the number filled in, and says so: one more touch is needed there.
     */
    @SuppressLint("MissingPermission") // Without it, see above.
    fun callNow(number: String, account: PhoneAccountHandle?) {
        // A shaky double tap must not start a second call on top of the first.
        val now = SystemClock.elapsedRealtime()
        if (now - lastCallAt < DOUBLE_TAP_MS) return
        lastCallAt = now

        val extras = Bundle()
        if (account != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, account)
        if (settings.speakerOn.value && !hasHeadset()) extras.putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
        try {
            telecom.placeCall(Uri.fromParts("tel", number, null), extras)
        } catch (refused: RuntimeException) {
            Log.w("EasyCall", "Could not call", refused)
            openPhoneApp(number)
        }
    }

    /** Who wears one, or sits in a car, wants to hear it there. Not asked for calls over Bluetooth alone: a watch offers these too. */
    private fun hasHeadset(): Boolean =
        context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADSETS }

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
        val HEADSETS = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_HEARING_AID,
        )
    }
}
