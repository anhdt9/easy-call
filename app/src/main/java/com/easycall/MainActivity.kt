package com.easycall

import android.Manifest.permission.CALL_PHONE
import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.Manifest.permission.READ_PHONE_STATE
import android.Manifest.permission.WRITE_CALL_LOG
import android.Manifest.permission.WRITE_CONTACTS
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.UiModeManager
import android.app.role.RoleManager
import android.app.role.RoleManager.ROLE_CALL_SCREENING
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Intents.Insert
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.telecom.TelecomManager
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.easycall.data.ContactItem.Person
import com.easycall.data.Theme
import com.easycall.ui.Blocker
import com.easycall.ui.HomeActions
import com.easycall.ui.HomeScreen
import com.easycall.ui.PermissionScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : LookActivity(), HomeActions {
    /** Whether the page is up that says why the phone is about to ask so many questions. */
    private var explains by mutableStateOf(false)
    private var blocker by mutableStateOf(Blocker.Works)
    private var mayCall by mutableStateOf(true)
    override var missingRingPermissions by mutableStateOf(emptyList<String>())
        private set
    override var mayNotify by mutableStateOf(true)
        private set
    override var mayAnswerOnSpeaker by mutableStateOf(false)
        private set
    override var isNoticeShown by mutableStateOf(false)
        private set
    private var contentShown = false
    private var askedAt = 0L
    private val roles by lazy { getSystemService(RoleManager::class.java) }

    private val permissionQuestion = registerForActivityResult(RequestMultiplePermissions()) { answers ->
        val refused = answers.filterValues { !it }.keys
        if (explains) {
            // Without any answer the question was only cut short, as by a look at the home screen. Once, it is asked again.
            if (answers.isEmpty() && settings.isFirstTime("permissions_cut_short")) return@registerForActivityResult
            // From now on every part of the app says for itself what it is missing.
            settings.isFirstTime(PERMISSIONS)
            settings.isFirstTime(NOTICES) // Was among them.
            explains = false
        } else if (refused.isNotEmpty() && wasInstant() && refused.none(::shouldShowRequestPermissionRationale)) {
            openAppSettings()
        }
    }

    private val blockingQuestion = registerForActivityResult(StartActivityForResult()) {
        if (!roles.isRoleHeld(ROLE_CALL_SCREENING) && wasInstant()) open(Intent(ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    }

    /** What waits for an answer of the phone. */
    private var afterAnswer: (() -> Unit)? = null

    private val writingQuestion = registerForActivityResult(RequestMultiplePermissions()) {
        val next = afterAnswer
        afterAnswer = null
        next?.invoke()
    }

    /** Mostly without any question: Android says yes by itself, because the app may already read the same thing. */
    private fun whenMay(permission: String, otherwise: () -> Unit, then: () -> Unit) {
        if (may(permission)) return then()
        if (afterAnswer != null) return // The second tap of two. Android would answer it with a no.
        afterAnswer = { if (may(permission)) then() else otherwise() }
        writingQuestion.launch(arrayOf(permission))
    }

    /** An instant "no" means Android has stopped asking; only its settings page is left. */
    private fun wasInstant() = SystemClock.elapsedRealtime() - askedAt < 1_000

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        explains = !settings.wasAsked(PERMISSIONS) && !usefulPermissions.all(::may)

        tellPhoneTheme()
        useFastestRefreshRate()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // Newer versions do this themselves: Back leaves the app but keeps its screen in memory.
            onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        }
        show {
            if (explains) {
                PermissionScreen { ask(*usefulPermissions) }
                SideEffect(::onContentShown)
            } else {
                HomeScreen(homeData, blocker, mayCall, actions = this, onShown = ::onContentShown)
            }
        }
        holdFirstFrame()
    }

    override fun onStart() {
        super.onStart()
        phoneCaller.pocket.watch()
    }

    override fun onStop() {
        super.onStop()
        phoneCaller.pocket.stopWatching()
        phoneCaller.forgetDoubtful()
    }

    override fun onResume() {
        super.onResume()
        homeData.refresh()
        ReadyService.start(this)
        mayCall = may(CALL_PHONE) && may(READ_PHONE_STATE)
        missingRingPermissions = missingLoudRingPermissions(::may)
        mayAnswerOnSpeaker = AnswerService.mayTakePart(this)
        isNoticeShown = ReadyService.isNoticeShown(this)
        mayNotify = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        blocker = when {
            !roles.isRoleAvailable(ROLE_CALL_SCREENING) -> Blocker.Impossible
            !roles.isRoleHeld(ROLE_CALL_SCREENING) -> Blocker.NotChosen
            !may(READ_CONTACTS) || !may(READ_CALL_LOG) -> Blocker.Blind
            else -> Blocker.Works
        }
        if (!explains) askTheRest()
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

    /** Three questions, each asked once. The next one waits until this screen is back in front. */
    @SuppressLint("BatteryLife")
    private fun askTheRest() {
        val runsFreely = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        val wantsToBlock = settings.blockRules.value.isNotEmpty() && may(READ_CONTACTS) && may(READ_CALL_LOG)
        if (hasSomethingToShow() && !runsFreely && settings.isFirstTime("asked_to_run_always")) {
            // Without a yes, Android may stop the background service to save power.
            open(Intent(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri()))
        } else if (wantsToBlock && blocker == Blocker.NotChosen && settings.isFirstTime("asked_to_block")) {
            allowBlocking()
        } else if (!mayNotify && may(READ_CALL_LOG) && settings.isFirstTime(NOTICES)) {
            allowNotifying()
        }
    }

    private fun ask(vararg permissions: String) {
        askedAt = SystemClock.elapsedRealtime()
        permissionQuestion.launch(arrayOf(*permissions))
    }

    override fun allowCallLog() = ask(READ_CALL_LOG)

    override fun allowContacts() = ask(READ_CONTACTS)

    override fun allowCalling() = ask(CALL_PHONE, READ_PHONE_STATE)

    override fun allowLoudRing() = ask(*missingRingPermissions.toTypedArray())

    /** For the number on the app's icon, see [MissedCalls]. */
    override fun allowNotifying() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !may(POST_NOTIFICATIONS)) {
            ask(POST_NOTIFICATIONS)
        } else {
            open(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, packageName))
        }

    override fun hideNotice() = open(ReadyService.noticeSettings(this))

    /** Where a voice can be chosen or fetched. Android has no public name for that page. */
    override fun chooseVoice() = open(Intent("com.android.settings.TTS_SETTINGS"))

    /** Asks the user to pick this app as the one that blocks calls. The phone app stays the same. */
    override fun allowBlocking() {
        if (blocker == Blocker.Blind) return ask(READ_CONTACTS, READ_CALL_LOG)
        askedAt = SystemClock.elapsedRealtime()
        try {
            blockingQuestion.launch(roles.createRequestRoleIntent(ROLE_CALL_SCREENING))
        } catch (_: ActivityNotFoundException) {
            open(Intent(ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
    }

    override fun openBlockedNumbers() = open(getSystemService(TelecomManager::class.java).createManageBlockedNumbersIntent())

    override fun addWidget() = startActivity(Intent(this, PickPersonActivity::class.java))

    /** Puts a blocked number into the contacts, which lets it ring from now on. */
    override fun save(number: String) = whenMayWrite(null, number) {
        lifecycleScope.launch { if (!homeData.save(number)) openPhonePage(null, number) }
    }

    override fun whenMayWrite(person: Person?, number: String, then: () -> Unit) =
        whenMay(WRITE_CONTACTS, otherwise = { openPhonePage(person, number) }, then)

    override fun whenMayRemoveCalls(then: () -> Unit) = whenMay(WRITE_CALL_LOG, otherwise = ::openAppSettings, then)

    override fun openPhonePage(person: Person?, number: String) = open(
        if (person?.contact == null) {
            Intent(Intent.ACTION_INSERT, Contacts.CONTENT_URI).putExtra(Insert.PHONE, number)
        } else {
            // Asked for by its id: some phones do not know what to do with the other form of the address.
            val key = Uri.withAppendedPath(Contacts.CONTENT_LOOKUP_URI, person.contact)
            val contact = runCatching { Contacts.lookupContact(contentResolver, key) }.getOrNull()
            Intent(Intent.ACTION_EDIT).setDataAndType(contact, Contacts.CONTENT_ITEM_TYPE)
        }
    )

    private fun openAppSettings() = open(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))

    /** Not every phone has every page. */
    private fun open(page: Intent) = try {
        startActivity(page)
    } catch (trouble: RuntimeException) {
        Log.w("EasyCall", "Could not open ${page.action}", trouble)
        Toast.makeText(this, "Máy này không có trang đó", Toast.LENGTH_LONG).show()
    }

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

    /** Keeps the launch picture up until the lists are there, so the app never opens half empty. But not for long: the keypad works without them. */
    private fun holdFirstFrame() {
        val content = findViewById<View>(android.R.id.content)
        val deadline = SystemClock.elapsedRealtime() + 3_000
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!contentShown && SystemClock.elapsedRealtime() < deadline) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                onContentShown()
                return true
            }
        })
    }

    private companion object {
        const val PERMISSIONS = "asked_permissions"
        const val NOTICES = "asked_to_notify"
    }
}

private val Theme.nightMode: Int
    get() = when (this) {
        Theme.Light -> UiModeManager.MODE_NIGHT_NO
        Theme.Dark -> UiModeManager.MODE_NIGHT_YES
        Theme.LikePhone -> UiModeManager.MODE_NIGHT_AUTO
    }
