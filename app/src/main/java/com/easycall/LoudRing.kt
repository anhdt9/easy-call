package com.easycall

import android.Manifest.permission.READ_PHONE_STATE
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE
import android.media.AudioManager
import android.media.AudioManager.RINGER_MODE_NORMAL
import android.media.AudioManager.STREAM_ALARM
import android.media.AudioManager.STREAM_RING
import android.media.Ringtone
import android.media.RingtoneManager
import android.telephony.TelephonyManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What a ringing phone needs to be heard. */
enum class Help {
    None,

    /** It rings, but could be louder. */
    Louder,

    /** It does not ring at all, so the app has to. */
    OwnRing,
}

/**
 * Lets the phone be heard when somebody from the contacts calls, also if it has been muted or turned down by mistake,
 * as happens to one that is carried in a pocket. A muted phone stays muted: the app plays the ringtone itself, the way
 * an alarm clock does, which Android allows even then. Afterwards the volume is as it was.
 */
class LoudRing(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val phone = context.getSystemService(TelephonyManager::class.java)

    /** The volume from before, in case the app ends while it is changed. */
    private val prefs = context.getSharedPreferences("loud_ring", Context.MODE_PRIVATE)
    private var job: Job? = null

    init {
        scope.launch { restoreVolume() }
    }

    /** To be told when the phone rings for that [number]. Android says so more than once. */
    @Synchronized
    fun onRinging(number: String) {
        if (job?.isActive == true || !context.settings.ringsLoudly.value) return
        if (missingLoudRingPermissions(context::may).isNotEmpty()) return
        job = scope.launch {
            try {
                if (context.homeData.isInContacts(number)) helpToBeHeard()
            } catch (trouble: RuntimeException) {
                Log.w("EasyCall", "Could not ring louder", trouble) // The phone still rings the way it is set.
            }
        }
    }

    private suspend fun helpToBeHeard() {
        if (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION) return // Somebody is talking.
        val isQuiet = isDoNotDisturb() // Then Android tells every app that the phone is muted, whether it is or not.
        val isMuted = audio.getStreamVolume(STREAM_RING) == 0 || (!isQuiet && audio.ringerMode != RINGER_MODE_NORMAL)
        val rings = !isMuted && (!isQuiet || ringsAnyway())
        if (!isRinging()) return
        val help = helpFor(isMuted, rings, volume = audio.getStreamVolume(STREAM_RING), max = audio.getStreamMaxVolume(STREAM_RING))
        Log.i("EasyCall", "Help to be heard: $help")
        when (help) {
            Help.None -> {}
            Help.Louder -> try {
                withVolume(STREAM_RING) { untilAnswered() }
            } catch (_: SecurityException) {
                ringMyself() // During "do not disturb" no app may touch the volume of the ringing.
            }
            Help.OwnRing -> ringMyself()
        }
    }

    private suspend fun ringMyself() = withVolume(STREAM_ALARM) {
        val sound = ringtone() ?: return@withVolume
        try {
            sound.play()
            untilAnswered()
        } finally {
            sound.stop()
        }
    }

    private fun isDoNotDisturb(): Boolean =
        notifications.currentInterruptionFilter.let { it != INTERRUPTION_FILTER_ALL && it != INTERRUPTION_FILTER_UNKNOWN }

    /** "Do not disturb" may let some people through. Only the sound tells, and it takes the phone more than a second to begin. */
    private suspend fun ringsAnyway(): Boolean = withTimeoutOrNull(3_000) {
        while (isRinging() && !playsRingtone()) delay(200)
        true
    } == true

    private fun playsRingtone(): Boolean =
        audio.activePlaybackConfigurations.any { it.audioAttributes.usage == USAGE_NOTIFICATION_RINGTONE }

    private fun ringtone(): Ringtone? {
        val own = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE) // Null when that is "none".
        val candidates = listOfNotNull(own, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), RingtoneManager.getValidRingtoneUri(context))
        val sound = candidates.firstNotNullOfOrNull { RingtoneManager.getRingtone(context, it) } ?: return null
        sound.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        sound.isLooping = true
        return sound
    }

    /** Asked again and again: the news that somebody has answered can come late, and the ringing must not go on into the talk. */
    private suspend fun untilAnswered() {
        withTimeoutOrNull(LONGEST_MS) { while (isRinging()) delay(200) }
    }

    @Suppress("DEPRECATION") // What replaced it only knows one SIM.
    @SuppressLint("MissingPermission")
    private fun isRinging(): Boolean = context.may(READ_PHONE_STATE) && phone.callState == TelephonyManager.CALL_STATE_RINGING

    private suspend fun withVolume(stream: Int, during: suspend () -> Unit) {
        val before = audio.getStreamVolume(stream)
        val loud = audio.getStreamMaxVolume(stream)
        if (before < loud) {
            prefs.edit().putInt(STREAM, stream).putInt(BEFORE, before).putInt(LOUD, loud).commit()
            audio.setStreamVolume(stream, loud, 0)
        }
        try {
            during()
        } finally {
            restoreVolume()
        }
    }

    /** Leaves it alone if the user has changed it meanwhile. */
    private fun restoreVolume() {
        val stream = prefs.getInt(STREAM, -1)
        if (stream < 0) return
        try {
            if (audio.getStreamVolume(stream) == prefs.getInt(LOUD, -1)) audio.setStreamVolume(stream, prefs.getInt(BEFORE, 0), 0)
        } catch (refused: SecurityException) {
            Log.w("EasyCall", "Could not turn the volume back", refused) // The phone has been muted meanwhile.
        }
        prefs.edit().clear().commit()
    }

    companion object {
        private const val STREAM = "stream"
        private const val BEFORE = "before"
        private const val LOUD = "loud"
        private const val LONGEST_MS = 90_000L

        /** [rings] tells whether the phone plays its ringtone, however softly. */
        fun helpFor(isMuted: Boolean, rings: Boolean, volume: Int, max: Int): Help = when {
            isMuted || !rings || volume == 0 -> Help.OwnRing
            volume < max -> Help.Louder
            else -> Help.None
        }
    }
}
