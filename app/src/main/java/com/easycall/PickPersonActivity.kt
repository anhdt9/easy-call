package com.easycall

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.easycall.data.ContactItem.Person
import com.easycall.ui.PersonPicker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Asks who shall be on the phone's home screen. Opened by the settings, or by the home screen itself for a
 * [FamilyWidget] that is new or that shall show somebody else.
 */
class PickPersonActivity : LookActivity() {
    private var picked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!hasPermissions()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        paintWindow()
        show {
            val contacts by homeData.contacts.collectAsState()
            PersonPicker(contacts.orEmpty(), onPick = ::onPick, onClose = ::finish)
        }
    }

    private fun onPick(person: Person) {
        if (picked) return // The second tap of two.
        picked = true
        val widget = intent.getIntExtra(EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID)
        if (widget != INVALID_APPWIDGET_ID) {
            homeData.photos.put(person, widget)
            homeData.redrawPhotos()
            setResult(RESULT_OK, Intent().putExtra(EXTRA_APPWIDGET_ID, widget))
            finish()
        } else {
            homeData.photos.putIntoNext(person)
            lifecycleScope.launch {
                askForWidget()
                finish()
            }
        }
    }

    /** The home screen puts a question on top of this page. One that does not leaves the work to the user. */
    private suspend fun askForWidget() {
        val widget = ComponentName(this, FamilyWidget::class.java)
        AppWidgetManager.getInstance(this).requestPinAppWidget(widget, null, null)
        val state = lifecycle.currentStateFlow
        if (withTimeoutOrNull(1_500) { state.first { it < Lifecycle.State.RESUMED } } != null) {
            state.first { it == Lifecycle.State.RESUMED }
        } else {
            val steps = "Giữ ngón tay trên màn hình chính, chọn “Tiện ích”, rồi chọn “Easy Call”"
            Toast.makeText(this, steps, Toast.LENGTH_LONG).show()
        }
    }
}
