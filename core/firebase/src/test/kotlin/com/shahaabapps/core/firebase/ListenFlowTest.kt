package com.shahaabapps.core.firebase

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ListenFlowTest {

    @Test
    fun `the wait doubles from one second and stops at thirty`() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), (0L..6L).map(::relistenDelayMs))
    }

    @Test
    fun `a failed read is not a value and the listener is attached again`() = runTest {
        var attached = 0
        val flow = listenFlow<List<String>> {
            attached++
            if (attached < 3) close(IllegalStateException("PERMISSION_DENIED")) else trySend(listOf("rule"))
            awaitCancellation()
        }
        assertEquals(listOf("rule"), flow.first())
        assertEquals(3, attached)
    }

    @Test
    fun `values before a failure are kept in order with those after it`() = runTest {
        var attached = 0
        val flow = listenFlow<Int> {
            attached++
            trySend(attached)
            if (attached == 1) close(IllegalStateException("gone")) else awaitCancellation()
        }
        assertEquals(listOf(1, 2), flow.take(2).toList())
    }
}
