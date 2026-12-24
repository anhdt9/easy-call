package com.easycall

import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager.PRESENTATION_RESTRICTED
import android.telecom.TelecomManager.PRESENTATION_UNKNOWN
import android.util.Log
import kotlin.concurrent.thread

/**
 * Android asks here about each call and does not ring until it has the answer. Only once the user
 * has picked this app as the one that blocks calls: see [MainActivity].
 */
class BlockService : CallScreeningService() {
    override fun onScreenCall(call: Call.Details) {
        thread {
            val block = call.callDirection == Call.Details.DIRECTION_INCOMING && isUnwanted(call)
            // A blocked call leaves no missed-call notice; Android still writes it to the call log.
            val answer = CallResponse.Builder().setDisallowCall(block).setRejectCall(block).setSkipNotification(block)
            respondToCall(call, answer.build())
        }
        ReadyService.start(this) // A call reaches the app even after "Force stop", so use it to come back.
    }

    /** Any trouble means no: a call too many is better than one that never rang. */
    private fun isUnwanted(call: Call.Details): Boolean = try {
        hasPermissions() && homeData.isUnwanted(call.visibleNumber(), call.creationTimeMillis)
    } catch (trouble: Exception) {
        Log.w("EasyCall", "Could not check a call, letting it ring", trouble)
        false
    }
}

private fun Call.Details.visibleNumber(): String? {
    if (handlePresentation == PRESENTATION_RESTRICTED || handlePresentation == PRESENTATION_UNKNOWN) return null
    return handle?.schemeSpecificPart?.ifBlank { null }
}
