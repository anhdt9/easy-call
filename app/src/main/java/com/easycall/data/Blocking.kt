package com.easycall.data

import android.content.ContentResolver
import android.net.Uri
import android.os.CancellationSignal
import android.provider.CallLog.Calls
import android.provider.ContactsContract.PhoneLookup

/** A kind of incoming call the user may not want. [key] is the name it is stored under. */
enum class BlockRule(val key: String) {
    /** Numbers that are not in the contacts. */
    Strangers("block_strangers"),

    /** Numbers that begin the way the user typed in. */
    Starts("block_starts"),

    /** Numbers of another country. */
    Foreign("block_foreign"),

    /** Callers who hide their number, or whose number the network does not know. */
    Hidden("block_hidden"),
}

/**
 * The rule that turns an incoming call away, or null to let it ring. [number] is null when the
 * caller hides it.
 *
 * No rule ever stops somebody the user knows: missing a child who calls from abroad is worse than
 * one call too many. That is not checked here, because it takes a look into the contacts and the call
 * log. [BlockRule.Strangers] comes last, so it means that nothing else speaks against the number.
 */
fun ruleAgainst(number: String?, rules: Set<BlockRule>, starts: List<String>): BlockRule? = when {
    number == null -> BlockRule.Hidden
    BlockRule.Foreign in rules && isForeign(number) -> BlockRule.Foreign
    BlockRule.Starts in rules && starts.any { beginsWith(number, it) } -> BlockRule.Starts
    else -> BlockRule.Strangers
}.takeIf { it in rules }

/** Asks the phone's own contacts. True as well when they cannot be read: when in doubt, let it ring. */
fun mayBeInContacts(resolver: ContentResolver, number: String, stop: CancellationSignal): Boolean {
    val lookup = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
    return resolver.query(lookup, arrayOf(PhoneLookup._ID), null, null, null, stop)?.use { it.moveToFirst() } ?: true
}

/** How long a number this phone has called may call back. Also stated in the README. */
private const val CALL_BACK_DAYS = 7
private const val CALL_BACK_MS = CALL_BACK_DAYS * 24 * 60 * 60 * 1000L

/** The numbers this phone has called in the last days, answered or not. Null when it cannot tell. */
fun readCalledLately(resolver: ContentResolver, now: Long, stop: CancellationSignal): List<Talk>? {
    val lately = "${Calls.TYPE} = ${Calls.OUTGOING_TYPE} AND ${Calls.DATE} > ${now - CALL_BACK_MS}"
    return resolver.query(Calls.CONTENT_URI, arrayOf(Calls.NUMBER, Calls.DATE), lately, null, null, stop)?.use { calls ->
        buildList { while (calls.moveToNext()) add(Talk(calls.getString(0).orEmpty(), at = calls.getLong(1))) }
    }
}

/** Whether [number] may just be calling back somebody at this phone, who has [called] these. When in doubt, again true. */
fun mayBeCallingBack(number: String, called: List<Talk>?, now: Long): Boolean {
    val key = phoneKey(number)
    return called == null || called.any {
        (phoneKey(it.number) == key && now - it.at < CALL_BACK_MS) ||
            (it.number in HelpCalls.VIETNAM && HelpCalls.isWithinPause(it.at, now))
    }
}
