package com.easycall

import android.Manifest.permission.READ_CONTACTS
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * A person on the phone's home screen, called at once by a touch. [PickPersonActivity] asks who it is,
 * [FamilyPhotos] draws it.
 */
class FamilyWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_PLACED) {
            FamilyPhotos(context).onPlaced(intent)
            redraw(context)
        } else {
            super.onReceive(context, intent)
        }
    }

    /** Also for one that comes back from a backup. Whom it was for is not in there, so it asks again. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        redraw(context)

    override fun onDeleted(context: Context, ids: IntArray) = FamilyPhotos(context).forget(ids)

    private fun redraw(context: Context) {
        ReadyService.start(context)
        if (context.may(READ_CONTACTS)) context.homeData.redrawPhotos() else FamilyPhotos(context).draw(null)
    }

    companion object {
        /** The phone's home screen has made the widget that [FamilyPhotos.askFor] wanted. */
        const val ACTION_PLACED = "com.easycall.PLACED"
    }
}

/**
 * What a touch on that person opens. There is nothing to see: it calls and is gone. The number is the one that
 * was in the contacts when the name on the widget was written, so nobody is called whose name is not there.
 */
class CallActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val number = intent.data?.schemeSpecificPart
        val openApp = { applicationContext.startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        if (number != null) phoneCaller.callFromOutside(number, ask = openApp) else openApp()
        finish()
    }
}
