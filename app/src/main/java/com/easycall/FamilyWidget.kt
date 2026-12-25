package com.easycall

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
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        redraw(context)

    override fun onDeleted(context: Context, ids: IntArray) = FamilyPhotos(context).forget(ids)

    private fun redraw(context: Context) {
        ReadyService.start(context)
        if (context.hasPermissions()) context.homeData.redrawPhotos() else FamilyPhotos(context).draw(null)
    }
}

/** What a touch on that person opens. There is nothing to see: it calls and is gone. */
class CallActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val number = intent.data?.schemeSpecificPart
        if (number != null && hasPermissions()) {
            homeData.caller.call(number, account = null)
        } else {
            startActivity(Intent(this, MainActivity::class.java))
        }
        finish()
    }
}
