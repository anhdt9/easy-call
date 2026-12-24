package com.easycall.data

import android.content.ContentResolver
import android.net.Uri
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
 * one call too many. [BlockRule.Strangers] comes last, so it means that nothing else speaks against
 * the number.
 */
fun ruleAgainst(number: String?, isKnown: Boolean, rules: Set<BlockRule>, starts: List<String>): BlockRule? = when {
    isKnown -> null
    number == null -> BlockRule.Hidden
    BlockRule.Foreign in rules && isForeign(number) -> BlockRule.Foreign
    BlockRule.Starts in rules && starts.any { beginsWith(number, it) } -> BlockRule.Starts
    else -> BlockRule.Strangers
}?.takeIf { it in rules }

/** Asks the phone's own contacts. True as well when they cannot be read: when in doubt, let it ring. */
fun mayBeInContacts(resolver: ContentResolver, number: String): Boolean {
    val lookup = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
    return resolver.query(lookup, arrayOf(PhoneLookup._ID), null, null, null)?.use { it.moveToFirst() } ?: true
}

/** How long a number this phone has called may call back. Also stated on the settings page. */
const val CALL_BACK_DAYS = 7

/** Whether this phone has called the number lately, answered or not. When in doubt, again true. */
fun wasCalledLately(resolver: ContentResolver, number: String): Boolean {
    val since = System.currentTimeMillis() - CALL_BACK_DAYS * 24 * 60 * 60 * 1000L
    val lately = "${Calls.TYPE} = ${Calls.OUTGOING_TYPE} AND ${Calls.DATE} > $since"
    val key = phoneKey(number)
    return resolver.query(Calls.CONTENT_URI, arrayOf(Calls.NUMBER), lately, null, null)?.use { calls ->
        while (calls.moveToNext()) if (phoneKey(calls.getString(0).orEmpty()) == key) return true
        false
    } ?: true
}
