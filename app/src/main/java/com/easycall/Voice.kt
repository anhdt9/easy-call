package com.easycall

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeech.Engine
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** The phone's own voice, speaking Vietnamese. To be closed after use, because it holds on to another app. */
class Voice private constructor(private val speech: TextToSpeech) : AutoCloseable {
    /**
     * Says it as loud as an alarm clock, which is heard on a muted phone too. Ends with the last word, or at once when
     * cancelled. It can take a second until [onBegin].
     */
    suspend fun say(text: String, onBegin: () -> Unit) {
        val begun = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        fun end() {
            begun.cancel()
            done.complete(Unit)
        }
        speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) { begun.complete(Unit) }
            override fun onDone(id: String) = end()
            override fun onStop(id: String, interrupted: Boolean) = end()

            @Deprecated("Android still demands it.")
            override fun onError(id: String) = end()
        })
        try {
            if (speech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "name") == TextToSpeech.SUCCESS) {
                withTimeoutOrNull(LONGEST_MS) {
                    begun.join()
                    if (!begun.isCancelled) onBegin()
                    done.await()
                }
            }
        } finally {
            speech.stop()
        }
    }

    override fun close() = speech.shutdown()

    companion object {
        private const val LONGEST_MS = 8_000L
        private val VIETNAMESE = Locale.forLanguageTag("vi-VN")

        /** Null when nothing on this phone speaks Vietnamese. The one that the user has chosen comes first. */
        suspend fun open(context: Context): Voice? {
            val engines = context.packageManager.queryIntentServices(Intent(Engine.INTENT_ACTION_TTS_SERVICE), 0)
            for (engine in listOf(null) + engines.map { it.serviceInfo.packageName }) {
                val ready = CompletableDeferred<Int>()
                val speech = TextToSpeech(context.applicationContext, { ready.complete(it) }, engine)
                var works = false
                try {
                    works = withTimeoutOrNull(4_000) { ready.await() } == TextToSpeech.SUCCESS && speech.learnVietnamese()
                } finally {
                    if (!works) speech.shutdown()
                }
                if (works) return Voice(speech)
            }
            return null
        }

        private fun TextToSpeech.learnVietnamese(): Boolean {
            if (setLanguage(VIETNAMESE) < TextToSpeech.LANG_AVAILABLE) return false
            // One that is on the phone answers at once, and without the Internet.
            val own = voices.orEmpty().filter {
                it.locale.language in setOf("vi", "vie") && !it.isNetworkConnectionRequired && Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
            }
            if (own.isNotEmpty() && voice !in own) voice = own.maxBy { it.quality }
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            setSpeechRate(0.9f)
            return true
        }

        /** What to say for a [name] from the contacts: only what can be spoken. Null when there is nothing. */
        fun announcement(name: String?): String? {
            val words = name.orEmpty().substringBefore('(').ifBlank { name.orEmpty() }
                .replace(Regex("[\\uFE0E\\uFE0F]"), "") // Invisible, and part of many emojis.
                .replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ").trim().take(40)
            return if (words.any(Char::isLetter)) "$words gọi" else null
        }
    }
}
