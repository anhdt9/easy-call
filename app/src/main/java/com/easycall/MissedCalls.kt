package com.easycall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.easycall.data.CallKind
import com.easycall.data.ContactBook
import com.easycall.data.LoggedCall
import com.easycall.data.displayNumber

/**
 * The number on the app's icon: how many calls have been missed since the user last looked at the list. Home
 * screens only show it together with a notification, so there is one as well. It makes no sound, because the
 * phone's own app has already told about the call.
 */
class MissedCalls(private val context: Context) {
    /** The newest call the user has seen. */
    private val prefs = context.getSharedPreferences("missed", Context.MODE_PRIVATE)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    private data class Notice(val count: Int, val names: String, val at: Long)

    private var shown: Notice? = null
    private var isStarting = true // Whatever the app has shown before it ended may still be there.

    /** To be told after every change of the [calls], and with [isSeen] whether they are on the screen. */
    fun update(calls: List<LoggedCall>, contacts: ContactBook, isSeen: Boolean) {
        // What was missed before the app has been installed is old news.
        if (isSeen || SEEN !in prefs) markSeen(calls)
        val missed = missedAfter(prefs.getLong(SEEN, 0), calls)
        val notice = if (missed.isEmpty()) null else Notice(missed.size, namesOf(missed, contacts, ::displayNumber), missed[0].startedAt)
        if (notice == shown && !isStarting) return
        shown = notice
        isStarting = false
        if (notice == null) notifications.cancel(NOTIFICATION_ID) else show(notice)
        tellSamsung(notice?.count ?: 0)
    }

    private fun markSeen(calls: List<LoggedCall>) {
        val newest = calls.maxOfOrNull { it.id } ?: 0
        if (SEEN !in prefs || newest > prefs.getLong(SEEN, 0)) prefs.edit().putLong(SEEN, newest).apply()
    }

    private fun show(notice: Notice) {
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Cuộc gọi nhỡ", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(true) }
        )
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        notifications.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(if (notice.count == 1) "Cuộc gọi nhỡ" else "${notice.count} cuộc gọi nhỡ")
                .setContentText(notice.names)
                .setNumber(notice.count)
                .setBadgeIconType(Notification.BADGE_ICON_SMALL)
                .setWhen(notice.at)
                .setShowWhen(true)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    /** Some Samsung phones want the number once more, this way. On others there is nobody who listens. */
    private fun tellSamsung(count: Int) = context.sendBroadcast(
        Intent("android.intent.action.BADGE_COUNT_UPDATE")
            .setPackage("com.sec.android.provider.badge")
            .putExtra("badge_count", count)
            .putExtra("badge_count_package_name", context.packageName)
            .putExtra("badge_count_class_name", MainActivity::class.java.name)
    )

    companion object {
        private const val SEEN = "seen"
        private const val CHANNEL_ID = "missed"
        private const val NOTIFICATION_ID = 2

        /** Those among the [calls] that came after the one with the id [seen], and that no other app has shown either. */
        fun missedAfter(seen: Long, calls: List<LoggedCall>): List<LoggedCall> =
            calls.filter { it.kind == CallKind.Missed && it.isNew && it.id > seen }

        /** Everybody once, the latest first. */
        fun namesOf(calls: List<LoggedCall>, contacts: ContactBook, format: (String) -> String): String =
            calls.map { call -> call.number?.let { contacts.personWith(it)?.title ?: format(it) } ?: "Số ẩn" }.distinct().joinToString(", ")
    }
}
