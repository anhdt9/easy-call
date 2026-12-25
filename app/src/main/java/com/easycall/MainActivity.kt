package com.easycall

import android.Manifest.permission.WRITE_CONTACTS
import android.annotation.SuppressLint
import android.app.UiModeManager
import android.app.role.RoleManager
import android.app.role.RoleManager.ROLE_CALL_SCREENING
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Intents.Insert
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.view.View
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.easycall.data.Theme
import com.easycall.ui.HomeScreen
import com.easycall.ui.PermissionScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : LookActivity() {
    private var granted by mutableStateOf(false)
    private var canBlock by mutableStateOf(true)
    private var contentShown = false
    private var askedAt = 0L
    private val roles by lazy { getSystemService(RoleManager::class.java) }

    private val askPermissions = registerForActivityResult(RequestMultiplePermissions()) {
        if (!hasPermissions() && wasInstant() && neededPermissions.none(::shouldShowRequestPermissionRationale)) {
            openAppSettings()
        }
    }

    private val askToBlock = registerForActivityResult(StartActivityForResult()) {
        if (!roles.isRoleHeld(ROLE_CALL_SCREENING) && wasInstant()) startActivity(Intent(ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    }

    private var numberToSave: String? = null

    private val askToSave = registerForActivityResult(RequestPermission()) { allowed ->
        val number = numberToSave ?: return@registerForActivityResult
        numberToSave = null
        if (allowed) save(number) else openNewContact(number)
    }

    /** An instant "no" means Android has stopped asking; only its settings page is left. */
    private fun wasInstant() = SystemClock.elapsedRealtime() - askedAt < 1_000

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        granted = hasPermissions()

        tellPhoneTheme()
        useFastestRefreshRate()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // Newer versions do this themselves: Back leaves the app but keeps its screen in memory.
            onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        }
        show {
            if (granted) {
                HomeScreen(
                    homeData, canBlock,
                    onAllowBlocking = ::requestBlocking,
                    onAddWidget = { startActivity(Intent(this, PickPersonActivity::class.java)) },
                    onSave = ::save,
                    onAddContact = ::openNewContact,
                    onShown = ::onContentShown,
                )
            } else {
                PermissionScreen {
                    askedAt = SystemClock.elapsedRealtime()
                    askPermissions.launch(neededPermissions + WRITE_CONTACTS)
                }
                SideEffect(::onContentShown)
            }
        }
        holdFirstFrame()
    }

    override fun onResume() {
        super.onResume()
        granted = hasPermissions()
        if (!granted) return
        homeData.refresh()
        ReadyService.start(this)
        canBlock = roles.isRoleHeld(ROLE_CALL_SCREENING)
        askTheRest()
    }

    private fun onContentShown() {
        if (contentShown) return
        contentShown = true
        paintWindow() // Replaces the launch picture.
        reportFullyDrawn() // "Fully drawn" in logcat: how long opening the app really takes.
    }

    /** Android draws the launch picture before the app runs, so it has to know the theme as well. */
    private fun tellPhoneTheme() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val modes = getSystemService(UiModeManager::class.java)
        lifecycleScope.launch(Dispatchers.Default) {
            settings.theme.collect { modes.setApplicationNightMode(it.nightMode) }
        }
    }

    /** Two questions, each asked once. The second one waits until this screen is back in front. */
    @SuppressLint("BatteryLife")
    private fun askTheRest() {
        val runsFreely = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        val wantsToBlock = settings.blockRules.value.isNotEmpty() && roles.isRoleAvailable(ROLE_CALL_SCREENING)
        if (!runsFreely && settings.isFirstTime("asked_to_run_always")) {
            // Without a yes, Android may stop the background service to save power.
            startActivity(Intent(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri()))
        } else if (!canBlock && wantsToBlock && settings.isFirstTime("asked_to_block")) {
            requestBlocking()
        }
    }

    /** Asks the user to pick this app as the one that blocks calls. The phone app stays the same. */
    private fun requestBlocking() {
        askedAt = SystemClock.elapsedRealtime()
        askToBlock.launch(roles.createRequestRoleIntent(ROLE_CALL_SCREENING))
    }

    /** Puts a blocked number into the contacts, which lets it ring from now on. */
    private fun save(number: String) {
        if (checkSelfPermission(WRITE_CONTACTS) != PERMISSION_GRANTED) {
            // Only after an update from 1.0. Android says yes by itself, because the app may read the contacts.
            if (numberToSave != null) return // The second tap of two. Android would answer it with a no.
            numberToSave = number
            askToSave.launch(WRITE_CONTACTS)
            return
        }
        lifecycleScope.launch { if (!homeData.save(number)) openNewContact(number) }
    }

    /** The phone's own page for a new contact, with the number filled in. */
    private fun openNewContact(number: String) {
        val page = Intent(Intent.ACTION_INSERT, Contacts.CONTENT_URI).putExtra(Insert.PHONE, number)
        try {
            startActivity(page)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Máy không có ứng dụng danh bạ", Toast.LENGTH_LONG).show()
        }
    }

    private fun openAppSettings() = startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))

    private fun packageUri() = Uri.fromParts("package", packageName, null)

    /** Some phones run apps they do not know at 60 Hz unless asked for more. */
    private fun useFastestRefreshRate() {
        val display = display ?: return
        val current = display.mode
        val fastest = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = fastest.modeId }
    }

    /** Keeps the launch picture up until the lists are there, so the app never opens half empty. */
    private fun holdFirstFrame() {
        val content = findViewById<View>(android.R.id.content)
        val deadline = SystemClock.elapsedRealtime() + 5_000
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!contentShown && SystemClock.elapsedRealtime() < deadline) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }
}

private val Theme.nightMode: Int
    get() = when (this) {
        Theme.Light -> UiModeManager.MODE_NIGHT_NO
        Theme.Dark -> UiModeManager.MODE_NIGHT_YES
        Theme.LikePhone -> UiModeManager.MODE_NIGHT_AUTO
    }
