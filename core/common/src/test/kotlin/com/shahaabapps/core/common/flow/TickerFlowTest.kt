package com.shahaabapps.core.common.flow

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TickerFlowTest {

    @Test fun ticksAtOnceThenEveryPeriod() = runTest {
        val times = tickerFlow(30_000).map { currentTime }.take(4).toList()
        assertEquals(listOf(0L, 30_000L, 60_000L, 90_000L), times)
    }

    @Test fun rejectsANonPositivePeriod() {
        assertThrows(IllegalArgumentException::class.java) { tickerFlow(0) }
        assertThrows(IllegalArgumentException::class.java) { tickerFlow(-1) }
    }
}
