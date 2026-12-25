package com.easycall

import com.easycall.data.InTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InTimeTest {
    private val inTime = InTime(limitMs = 150)
    private val answers = CopyOnWriteArrayList<Boolean?>()
    private val stops = AtomicInteger()

    /** Asks, waits for the answer, and a little longer in case there is another one. */
    private fun ask(work: () -> Boolean) {
        val answered = CountDownLatch(1)
        inTime.ask(work, { stops.incrementAndGet() }) {
            answers += it
            answered.countDown()
        }
        assertTrue(answered.await(5, SECONDS))
        Thread.sleep(50)
    }

    @Test
    fun `passes on what has been found out`() {
        ask { true }
        ask { false }
        assertEquals(listOf(true, false), answers)
        assertEquals(0, stops.get())
    }

    @Test
    fun `what fails is no answer`() {
        ask { error("no") }
        ask { throw OutOfMemoryError() }
        assertEquals(listOf(null, null), answers)
    }

    @Test
    fun `what takes too long is stopped, and its late result is not given as well`() {
        val finish = CountDownLatch(1)
        ask { finish.await(5, SECONDS) }
        finish.countDown()
        Thread.sleep(100)
        assertEquals(listOf<Boolean?>(null), answers)
        assertEquals(1, stops.get())
    }

    @Test
    fun `there is an answer in time even if all work hangs`() {
        val never = CountDownLatch(1)
        repeat(5) { ask { never.await(20, SECONDS) } }
        assertEquals(List(5) { null }, answers.toList())
        never.countDown()
    }
}
