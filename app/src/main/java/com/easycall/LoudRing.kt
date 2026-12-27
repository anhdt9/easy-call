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
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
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
 * an alarm clock does, which Android allows even then. In between it says who is calling. Afterwards the volume is as
 * it was.
 */
class LoudRing(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val phone = context.getSystemService(TelephonyManager::class.java)
    private val volumes = Volumes(context)
    private var job: Job? = null

    init {
        scope.launch { volumes.restore() } // In case the app has ended while somebody called.
    }

    /** To be told when the phone rings for that [number]. Android says so more than once. */
    @Synchronized
    fun onRinging(number: String) {
        val settings = context.settings
        if (job?.isActive == true || (!settings.ringsLoudly.value && !settings.saysName.value)) return
        if (missingLoudRingPermissions(context::may).isNotEmpty()) return
        job = scope.launch {
            try {
                val person = context.homeData.contactWith(number) ?: return@launch
                val words = if (settings.saysName.value) Voice.announcement(person.name) else null
                helpToBeHeard(words, loudly = settings.ringsLoudly.value)
            } catch (trouble: RuntimeException) {
                Log.w("EasyCall", "Could not ring louder", trouble) // The phone still rings the way it is set.
            } finally {
                volumes.restore()
            }
        }
    }

    /** [words] are what to say in between. Not [loudly] means that a phone which has been muted stays silent. */
    private suspend fun helpToBeHeard(words: String?, loudly: Boolean) {
        if (audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION) return // Somebody is talking.
        val isQuiet = isDoNotDisturb() // Then Android tells every app that the phone is muted, whether it is or not.
        val isMuted = audio.getStreamVolume(STREAM_RING) == 0 || (!isQuiet && audio.ringerMode != RINGER_MODE_NORMAL)
        val rings = !isMuted && (!isQuiet || ringsAnyway())
        if (!isRinging()) return
        val volume = volumes.of(STREAM_RING)
        val most = volumes.most(STREAM_RING)
        val help = if (loudly) helpFor(isMuted, rings, volume, most) else if (rings) Help.None else return
        Log.i("EasyCall", "Help to be heard: $help")
        try {
            if (help == Help.Louder) volumes.set(STREAM_RING, most)
        } catch (_: SecurityException) {
            return ringMyself(words) // During "do not disturb" no app may touch the volume of the ringing.
        }
        if (help == Help.OwnRing) ringMyself(words) else ringAndSay(words, volume = if (loudly) most else volume, most)
    }

    /** While the phone rings at that [volume] of at most [most]. The voice is as loud, and the ringing softer while it speaks. */
    private suspend fun ringAndSay(words: String?, volume: Int, most: Int) {
        if (words != null) volumes.set(STREAM_ALARM, (volumes.most(STREAM_ALARM) * volume + most - 1) / most)
        untilAnswered(words) { isSpeaking ->
            try {
                volumes.set(STREAM_RING, if (isSpeaking) maxOf(1, volume / 3) else volume)
            } catch (refused: SecurityException) {
                Log.w("EasyCall", "Could not turn the ringing down", refused)
            }
        }
    }

    private suspend fun ringMyself(words: String?) {
        volumes.set(STREAM_ALARM, volumes.most(STREAM_ALARM))
        val sound = ringtone()
        try {
            sound?.play()
            untilAnswered(words) { isSpeaking -> sound?.volume = if (isSpeaking) 0.15f else 1f }
        } finally {
            sound?.stop()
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

    /**
     * Asked again and again: the news that somebody has answered can come late, and neither the ringing nor the voice
     * must go on into the talk. [soften] is told when the voice begins and ends.
     */
    private suspend fun untilAnswered(words: String?, soften: (Boolean) -> Unit) = coroutineScope {
        val voice = words?.let { launch { sayAgainAndAgain(it, soften) } }
        withTimeoutOrNull(LONGEST_MS) { while (isRinging()) delay(100) }
        voice?.cancelAndJoin()
    }

    private suspend fun sayAgainAndAgain(words: String, soften: (Boolean) -> Unit) = try {
        val began = SystemClock.elapsedRealtime()
        Voice.open(context)?.use { voice ->
            val tookMs = SystemClock.elapsedRealtime() - began
            Log.i("EasyCall", "Found a voice after $tookMs ms")
            delay(1_500 - tookMs) // First the ringing, so that everybody knows what this is about.
            while (true) {
                try {
                    voice.say(words, onBegin = { soften(true) })
                } finally {
                    soften(false)
                }
                delay(4_000)
            }
        }
    } catch (ended: CancellationException) {
        throw ended
    } catch (trouble: RuntimeException) {
        Log.w("EasyCall", "Could not say who is calling", trouble) // The phone goes on ringing.
    }

    @Suppress("DEPRECATION") // What replaced it only knows one SIM.
    @SuppressLint("MissingPermission")
    private fun isRinging(): Boolean = context.may(READ_PHONE_STATE) && phone.callState == TelephonyManager.CALL_STATE_RINGING

    companion object {
        private const val LONGEST_MS = 90_000L

        /** [rings] tells whether the phone plays its ringtone, however softly. */
        fun helpFor(isMuted: Boolean, rings: Boolean, volume: Int, max: Int): Help = when {
            isMuted || !rings || volume == 0 -> Help.OwnRing
            volume < max -> Help.Louder
            else -> Help.None
        }
    }
}
