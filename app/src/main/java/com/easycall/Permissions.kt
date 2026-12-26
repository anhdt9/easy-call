package com.easycall

import android.Manifest.permission.CALL_PHONE
import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build

/** PHONE_STATE only carries the caller's number with READ_CALL_LOG. Contacts tell us who it is. */
private val loudRingPermissions = listOf(READ_CONTACTS, READ_CALL_LOG, READ_PHONE_STATE)

fun missingLoudRingPermissions(may: (String) -> Boolean): List<String> = loudRingPermissions.filterNot(may)

/** Asked for together, the first time. Each feature checks its own permissions afterwards. */
val usefulPermissions = buildList {
    addAll(loudRingPermissions)
    add(CALL_PHONE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(POST_NOTIFICATIONS) // For the number on the icon, see MissedCalls.
}.toTypedArray()

fun Context.may(permission: String): Boolean = checkSelfPermission(permission) == PERMISSION_GRANTED

/** Whether there is any list to load, and so a reason to be running all the time. */
fun Context.hasSomethingToShow(): Boolean = may(READ_CONTACTS) || may(READ_CALL_LOG)
