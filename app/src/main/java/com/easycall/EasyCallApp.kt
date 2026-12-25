package com.easycall

import android.Manifest.permission.CALL_PHONE
import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Process
import android.os.UserManager
import com.easycall.data.Settings

class EasyCallApp : Application() {
    /** Like [data], only for a phone that has been unlocked. */
    val settings by lazy { Settings(this) }

    /**
     * Starts loading on first use, so only touch it once [hasPermissions] is true and the phone has
     * been unlocked since it was switched on.
     */
    val data by lazy { HomeData(this) }

    @SuppressLint("DefaultUncaughtExceptionDelegation") // On purpose, see below. Android still logs the crash.
    override fun onCreate() {
        super.onCreate()
        // To Android a crash means a message on the screen and, after the second one, an app that stays
        // off. An app that merely ends is started again a second later, on screen too if it was there.
        Thread.setDefaultUncaughtExceptionHandler { _, _ -> Process.killProcess(Process.myPid()) }

        if (hasPermissions()) loadWhenUnlocked()
    }

    /** Loads before the first screen is even built, so that both are ready at about the same time. */
    private fun loadWhenUnlocked() {
        val user = getSystemService(UserManager::class.java)
        if (!user.isUserUnlocked) {
            // Started behind the lock screen, where contacts are still encrypted. Wait for the first unlock.
            registerReceiver(object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    unregisterReceiver(this)
                    data
                }
            }, IntentFilter(Intent.ACTION_USER_UNLOCKED))
        }
        if (user.isUserUnlocked) data // Checked again: the unlock may just have happened.
    }
}

val Context.homeData: HomeData get() = (applicationContext as EasyCallApp).data

val Context.settings: Settings get() = (applicationContext as EasyCallApp).settings

val neededPermissions = arrayOf(READ_CONTACTS, READ_CALL_LOG, READ_PHONE_STATE, CALL_PHONE)

fun Context.hasPermissions(): Boolean =
    neededPermissions.all { checkSelfPermission(it) == PERMISSION_GRANTED }
