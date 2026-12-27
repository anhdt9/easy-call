package com.easycall

import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import android.os.UserManager
import com.easycall.data.Caller
import com.easycall.data.Settings
import com.easycall.ui.Pictures

class EasyCallApp : Application() {
    /** Like [data], only for a phone that has been unlocked. */
    val settings by lazy { Settings(this) }

    /** Starts loading on first use, so only touch it once the phone has been unlocked since it was switched on. */
    val data by lazy { HomeData(this) }

    /** Shared by all pages, so that a double tap counts once wherever it lands. */
    val caller by lazy { Caller(this, settings) }

    /** Like [data]. */
    val loudRing by lazy { LoudRing(this) }

    /** Kept while the app is hidden, so that it comes back with everybody's picture ready. */
    val pictures by lazy { Pictures(this) }

    override fun onCreate() {
        super.onCreate()
        endQuietly()
        if (hasSomethingToShow()) loadWhenUnlocked()
    }

    /**
     * To Android a crash means a message on the screen and, after the second one, an app that stays off. An
     * app that merely ends is started again a second later, on screen too if it was there. That is what this
     * one does, unless it happens again and again: then Android gets to know, and puts an end to it.
     */
    @SuppressLint("DefaultUncaughtExceptionDelegation") // Android still logs every crash.
    private fun endQuietly() {
        val android = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, trouble ->
            if (android != null && Crashes(this).isOneTooMany(System.currentTimeMillis())) {
                android.uncaughtException(thread, trouble)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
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
        if (user.isUserUnlocked) { // Checked again: the unlock may just have happened.
            loudRing // Turns the volume back if the app has ended while somebody called.
            data
        }
    }
}

val Context.homeData: HomeData get() = (applicationContext as EasyCallApp).data

val Context.settings: Settings get() = (applicationContext as EasyCallApp).settings

val Context.phoneCaller: Caller get() = (applicationContext as EasyCallApp).caller

val Context.loudRing: LoudRing get() = (applicationContext as EasyCallApp).loudRing

val Context.pictures: Pictures get() = (applicationContext as EasyCallApp).pictures

/** Remembers when the app has crashed, outside the encrypted storage: it may do so before the first unlock. */
class Crashes(context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("crashes", Context.MODE_PRIVATE)

    /** To be told about each crash. True when this one follows others so soon that something must be wrong for good. */
    @SuppressLint("ApplySharedPref") // The app is about to end.
    fun isOneTooMany(now: Long): Boolean {
        val before = prefs.getString("times", null).orEmpty().split(' ').mapNotNull(String::toLongOrNull)
        prefs.edit().putString("times", (before + now).takeLast(QUIET_ONES + 1).joinToString(" ")).commit()
        return isLoop(before, now)
    }

    companion object {
        private const val QUIET_ONES = 3
        private const val SOON_MS = 10 * 60_000L

        fun isLoop(before: List<Long>, now: Long): Boolean = before.count { now - it in 0..SOON_MS } >= QUIET_ONES
    }
}
