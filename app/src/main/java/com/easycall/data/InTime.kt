package com.easycall.data

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Finds out what somebody waits for no longer than [limitMs]. A clock of its own keeps the time, so that not
 * even a query which never returns can hold up the answer.
 */
class InTime(private val limitMs: Long) {
    private val clock = Executors.newSingleThreadScheduledExecutor(::background)

    /** Only a few: work that hangs must not pile up. */
    private val workers = Executors.newFixedThreadPool(3, ::background)

    private fun background(run: Runnable) = Thread(run).apply { isDaemon = true }

    /**
     * Gives [answer] the result of [work], or null when that fails or is not there in time. Then [stop] shall
     * put an end to it. The answer is given exactly once, on some other thread.
     */
    fun <T : Any> ask(work: () -> T, stop: () -> Unit, answer: (T?) -> Unit) {
        val waiting = AtomicBoolean(true)
        fun give(result: T?): Boolean = waiting.compareAndSet(true, false).also { if (it) answer(result) }

        val alarm = clock.schedule({ if (give(null)) stop() }, limitMs, MILLISECONDS)
        workers.execute {
            val result = if (waiting.get()) runCatching(work).getOrNull() else null
            alarm.cancel(false)
            give(result)
        }
    }
}
