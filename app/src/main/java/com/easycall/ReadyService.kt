package com.easycall

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AlarmManager.ELAPSED_REALTIME
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import android.telephony.SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX
import android.telephony.TelephonyManager.ACTION_PHONE_STATE_CHANGED
import android.telephony.TelephonyManager.EXTRA_INCOMING_NUMBER
import android.telephony.TelephonyManager.EXTRA_STATE
import android.telephony.TelephonyManager.EXTRA_STATE_RINGING
import android.util.Log
import com.easycall.data.HelpCalls

/**
 * Does nothing but exist. A foreground service is the highest priority Android gives an app that is
 * not on screen: the process stays in memory, [HomeData] stays current and the app opens at once.
 *
 * What brings it back:
 * - a crash, or Android running out of memory: Android itself, because of [START_STICKY];
 * - a restart of the phone, an update of the app, any phone call: [StartReceiver];
 * - "Stop" in Android's list of active apps, or a maker's cleaner: the alarms, which outlive the app.
 *
 * "Force stop" is final: Android then keeps the app off until somebody opens it.
 */
class ReadyService : Service() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        instance = this
        wakeEveryMinute()
        postponeWakeUp()
    }

    /** Keeps moving the alarm ahead, so that it only goes off once this process is gone. */
    private fun postponeWakeUp() {
        wakeInTenSeconds()
        handler.postDelayed(::postponeWakeUp, 5_000)
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacksAndMessages(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification(), FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification())
            }
        } catch (refused: IllegalStateException) {
            // Android can refuse a restart it did itself while battery saving still covers the app.
            Log.w("EasyCall", "Not allowed to stay in the background", refused)
            stopSelf() // The alarm set in onCreate has more say.
            return START_NOT_STICKY
        }
        if (!hasSomethingToShow()) {
            stop(this)
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Luôn sẵn sàng", NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Bấm để mở danh bạ và gọi điện")
            .setContentIntent(open)
            .setOngoing(true)
            .setShowWhen(false)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ready"
        private const val NOTIFICATION_ID = 1

        @SuppressLint("StaticFieldLeak") // Cleared when the service ends.
        private var instance: ReadyService? = null

        /**
         * Whether the notification that Android demands of such a service is to be seen. No app can take it away
         * by itself. Once the user has done so on the page [noticeSettings], it never comes back.
         */
        fun isNoticeShown(context: Context): Boolean {
            val notifications = context.getSystemService(NotificationManager::class.java)
            // On the very first start the service has yet to make the channel, and with it the notification.
            val importance = notifications.getNotificationChannel(CHANNEL_ID)?.importance
            return notifications.areNotificationsEnabled() && importance != NotificationManager.IMPORTANCE_NONE
        }

        fun noticeSettings(context: Context) = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)

        /** Every way to start it leads through here. */
        fun start(context: Context) {
            // Asks Android, because it can take the priority away from a service that keeps running.
            val hasPriority = (instance?.foregroundServiceType ?: 0) != 0
            if (hasPriority || !context.hasSomethingToShow()) return
            try {
                context.startForegroundService(Intent(context, ReadyService::class.java))
            } catch (refused: IllegalStateException) {
                Log.w("EasyCall", "Not allowed to start in the background, trying from an alarm", refused)
                context.wakeInTenSeconds()
            }
        }

        private fun stop(context: Context) {
            context.stopService(Intent(context, ReadyService::class.java))
            for (id in 1..2) context.alarms.cancel(context.wakeUpCall(id))
        }
    }
}

/** Brings [ReadyService] back: see there for the occasions. */
class StartReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION") // EXTRA_INCOMING_NUMBER: what replaced it only works for the phone's main calling app.
    override fun onReceive(context: Context, intent: Intent) {
        ReadyService.start(context)
        if (intent.action != ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(EXTRA_STATE)
        // Despite its name this is also the number that was dialled, in whichever app.
        val number = intent.getStringExtra(EXTRA_INCOMING_NUMBER)
        HelpCalls(context).onState(sim = intent.getIntExtra(EXTRA_SUBSCRIPTION_INDEX, -1), state, number)
        // Before the first unlock nobody can tell who is calling.
        val isUnlocked = context.getSystemService(UserManager::class.java).isUserUnlocked
        if (state == EXTRA_STATE_RINGING && !number.isNullOrEmpty() && isUnlocked) context.loudRing.onRinging(number)
    }
}

// Neither alarm wakes a sleeping phone. They go off as soon as somebody picks it up.

/** Slow but sure: Android repeats it by itself, even if a restart fails halfway. */
private fun Context.wakeEveryMinute() = alarms.setRepeating(
    ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 60_000, 60_000, wakeUpCall(id = 1),
)

/** Fast, and Android always lets an exact alarm start the service. Replaces the one set before. */
private fun Context.wakeInTenSeconds() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarms.canScheduleExactAlarms()) return
    alarms.setExactAndAllowWhileIdle(ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 10_000, wakeUpCall(id = 2))
}

private val Context.alarms get() = getSystemService(AlarmManager::class.java)

private fun Context.wakeUpCall(id: Int) = PendingIntent.getBroadcast(
    this, id, Intent(this, StartReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
)
