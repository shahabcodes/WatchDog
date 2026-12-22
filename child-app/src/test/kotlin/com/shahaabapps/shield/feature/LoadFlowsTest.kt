package com.shahaabapps.shield.feature

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LoadFlowsTest {

    /** Fails [failures] times, then gives [value]. Counts how often it was subscribed to. */
    private class Flaky<T>(private val failures: Int, private val value: T) {
        var subscriptions = 0
        val flow = flow {
            subscriptions++
            if (subscriptions <= failures) throw IOException("offline")
            emit(value)
        }
    }

    @Test
    fun `retries wait longer each time, up to half a minute`() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), (0L..6L).map(::retryDelayMs))
        assertEquals(RETRY_MAX_MS, retryDelayMs(Long.MAX_VALUE))
    }

    @Test
    fun `a failed flow is subscribed to again instead of ending`() = runTest {
        val source = Flaky(failures = 2, value = "rules")
        assertEquals("rules", source.flow.retrying().first())
        assertEquals(3, source.subscriptions)
        // 1s after the first failure, 2s after the second.
        assertEquals(3_000L, currentTime)
    }

    @Test
    fun `not loaded is null, not a default`() = runTest {
        val source = MutableSharedFlow<Int>()
        val seen = mutableListOf<Int?>()
        val job = launch { source.loaded().toList(seen) }
        runCurrent()
        assertEquals(listOf<Int?>(null), seen)
        source.emit(7)
        runCurrent()
        assertEquals(listOf(null, 7), seen)
        job.cancel()
    }

    @Test
    fun `an error keeps it not loaded until the retry answers`() = runTest {
        val source = Flaky(failures = 1, value = 7)
        val seen = mutableListOf<Int?>()
        val job = launch { source.flow.loaded().take(2).toList(seen) }
        runCurrent()
        // The failure produced no value at all: still loading, nothing made up.
        assertEquals(listOf<Int?>(null), seen)
        advanceTimeBy(RETRY_FIRST_MS + 1)
        assertEquals(listOf(null, 7), seen)
        job.cancel()
    }
}
