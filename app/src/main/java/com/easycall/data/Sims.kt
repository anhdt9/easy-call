package com.easycall.data

import android.annotation.SuppressLint
import android.content.Context
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

/** A SIM currently in the phone. [slot] is 1 or 2, as printed on the badge; [name] is the one in the phone's settings. */
data class Sim(val slot: Int, val name: String, val account: PhoneAccountHandle)

/** Needs READ_PHONE_STATE, which the app has before it reads anything. */
@SuppressLint("MissingPermission")
fun readSims(context: Context): List<Sim> {
    val telecom = context.getSystemService(TelecomManager::class.java)
    val telephony = context.getSystemService(TelephonyManager::class.java)
    val subscriptions = context.getSystemService(SubscriptionManager::class.java)
    return telecom.callCapablePhoneAccounts.mapNotNull { account ->
        val id = telephony.getSubscriptionId(account)
        val slot = SubscriptionManager.getSlotIndex(id) + 1
        if (slot < 1) return@mapNotNull null
        val name = subscriptions.getActiveSubscriptionInfo(id)?.displayName?.toString()?.trim()
        Sim(slot, if (name.isNullOrEmpty()) "SIM $slot" else name, account)
    }.sortedBy { it.slot }
}
