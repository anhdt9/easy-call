package com.easycall

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.media.AudioManager.STREAM_ALARM
import android.media.AudioManager.STREAM_RING
import android.util.Log

/** Changes how loud the phone is for a while. What it was before is kept on the phone, in case the app ends meanwhile. */
@SuppressLint("ApplySharedPref") // Has to be written before the change is made.
class Volumes(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val prefs = context.getSharedPreferences("volumes", Context.MODE_PRIVATE)

    fun of(stream: Int): Int = audio.getStreamVolume(stream)
    fun most(stream: Int): Int = audio.getStreamMaxVolume(stream)

    /** Leaves it alone if the user has changed it since the last time. Android may refuse while "do not disturb" is on. */
    @Synchronized
    @Throws(SecurityException::class)
    fun set(stream: Int, volume: Int) {
        val current = of(stream)
        val isFirst = "$BEFORE$stream" !in prefs
        if (current == volume || (!isFirst && current != prefs.getInt("$SET$stream", -1))) return
        prefs.edit().apply { if (isFirst) putInt("$BEFORE$stream", current) }.putInt("$SET$stream", volume).commit()
        audio.setStreamVolume(stream, volume, 0)
    }

    /** As they were, except where the user has changed one meanwhile. */
    @Synchronized
    fun restore() {
        for (stream in listOf(STREAM_RING, STREAM_ALARM)) {
            val before = prefs.getInt("$BEFORE$stream", -1)
            if (before < 0) continue
            try {
                if (of(stream) == prefs.getInt("$SET$stream", -1)) audio.setStreamVolume(stream, before, 0)
            } catch (refused: SecurityException) {
                Log.w("EasyCall", "Could not turn the volume back", refused) // The phone has been muted meanwhile.
            }
        }
        prefs.edit().clear().commit()
    }

    private companion object {
        const val BEFORE = "before_"
        const val SET = "set_"
    }
}
