package com.easycall.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper

/**
 * Whether the phone may be in a pocket: something is right in front of the sensor beside its earpiece. The sensor only
 * runs while the app is on the screen, or for the moment that [look] takes.
 */
class Pocket(context: Context) : SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val prefs = context.getSharedPreferences("pocket", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var isNear = false

    /** When there was last nothing in front of it. */
    private var freeAt = prefs.getLong(FREE_AT, 0)
    private var isWatching = false
    private var onFirstLook: (() -> Unit)? = null

    val isCovered: Boolean get() = isPocket(isNear, freeAt, System.currentTimeMillis())

    fun watch() {
        isWatching = true
        listen()
    }

    fun stopWatching() {
        isWatching = false
        if (onFirstLook == null) rest()
    }

    /** Tells [then] whether it [isCovered], as soon as the sensor has said so. One that says nothing does not hold up a call. */
    fun look(then: (Boolean) -> Unit) {
        if (isWatching || !listen()) return then(isCovered)
        val answer = {
            onFirstLook = null
            main.removeCallbacksAndMessages(null)
            val covered = isCovered
            if (!isWatching) rest()
            then(covered)
        }
        onFirstLook = answer
        main.postDelayed(answer, LONGEST_LOOK_MS)
    }

    private fun listen(): Boolean =
        sensor != null && sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI, main)

    private fun rest() {
        sensors.unregisterListener(this)
        isNear = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        isNear = isNear(event.values[0], event.sensor.maximumRange)
        val now = System.currentTimeMillis()
        if (!isNear) {
            if (now - freeAt !in 0..REMEMBER_AFTER_MS) prefs.edit().putLong(FREE_AT, now).apply()
            freeAt = now
        }
        onFirstLook?.invoke()
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}

    companion object {
        private const val FREE_AT = "free_at"
        private const val LONGEST_LOOK_MS = 300L
        private const val REMEMBER_AFTER_MS = 60 * 60_000L
        private const val TRUSTED_MS = 3 * 24 * 60 * 60_000L

        /** Most sensors know only two answers, of which the far one is their [range]. Others measure in centimeters. */
        fun isNear(distance: Float, range: Float): Boolean = distance < minOf(range, 5f)

        /** One that is always covered is broken, dirty or behind a cover. It must not get in the way of every call. */
        fun isPocket(isNear: Boolean, freeAt: Long, now: Long): Boolean = isNear && now - freeAt in 0..TRUSTED_MS
    }
}
