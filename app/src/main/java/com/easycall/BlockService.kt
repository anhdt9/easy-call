package com.easycall

import android.os.CancellationSignal
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager.PRESENTATION_PAYPHONE
import android.telecom.TelecomManager.PRESENTATION_RESTRICTED
import android.telecom.TelecomManager.PRESENTATION_UNKNOWN
import android.util.Log
import com.easycall.data.HelpCalls
import com.easycall.data.InTime

/**
 * Android asks here about each call and does not ring until it has the answer. Only once the user
 * has picked this app as the one that blocks calls: see [MainActivity].
 */
class BlockService : CallScreeningService() {
    override fun onScreenCall(call: Call.Details) {
        val askedAt = SystemClock.elapsedRealtime()
        if (call.callDirection == Call.Details.DIRECTION_INCOMING) {
            val stop = CancellationSignal()
            inTime.ask({ isUnwanted(call, stop) }, stop::cancel) { isUnwanted ->
                // No answer in time means no: a call too many is better than one that never rang.
                val block = isUnwanted == true
                // A blocked call leaves no missed-call notice; Android still writes it to the call log.
                val answer = CallResponse.Builder().setDisallowCall(block).setRejectCall(block).setSkipNotification(block)
                respondToCall(call, answer.build())
                Log.i("EasyCall", "Answered about a call after ${SystemClock.elapsedRealtime() - askedAt} ms, in time: ${isUnwanted != null}")
            }
        } else {
            respondToCall(call, CallResponse.Builder().build())
            call.visibleNumber()?.let(HelpCalls(this)::onCalled)
        }
        ReadyService.start(this) // A call reaches the app even after "Force stop", so use it to come back.
    }

    private fun isUnwanted(call: Call.Details, stop: CancellationSignal): Boolean = try {
        homeData.isUnwanted(call.visibleNumber(), call.creationTimeMillis, stop)
    } catch (trouble: Exception) {
        Log.w("EasyCall", "Could not check a call, letting it ring", trouble)
        false
    }

    private companion object {
        /** Android stops waiting after five seconds, and somebody is listening to silence until then. */
        val inTime = InTime(limitMs = 3_000)
    }
}

/** Only what is surely hidden counts as that: a phone that does not say so must not block everybody. */
private fun Call.Details.visibleNumber(): String? = when (handlePresentation) {
    PRESENTATION_RESTRICTED, PRESENTATION_UNKNOWN, PRESENTATION_PAYPHONE -> null
    else -> handle?.schemeSpecificPart?.ifBlank { null }
}
