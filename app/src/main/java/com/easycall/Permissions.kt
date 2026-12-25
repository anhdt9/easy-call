package com.easycall

import android.Manifest.permission.CALL_PHONE
import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED

/** Asked for together, the first time. Each of them opens one part of the app, and none is needed for the others. */
val usefulPermissions = arrayOf(READ_CONTACTS, READ_CALL_LOG, READ_PHONE_STATE, CALL_PHONE)

fun Context.may(permission: String): Boolean = checkSelfPermission(permission) == PERMISSION_GRANTED

/** Whether there is any list to load, and so a reason to be running all the time. */
fun Context.hasSomethingToShow(): Boolean = may(READ_CONTACTS) || may(READ_CALL_LOG)
