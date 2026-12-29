package com.shahaabapps.watchdog.feature.usage

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where the time-a-day bar stands for a limit, and the limit each stop stands for. */
class LimitSliderTest {
    @Test
    fun everyStopGivesItsOwnLimitBack() {
        for (stop in 0..NO_LIMIT_STOP) assertEquals(stop, limitStop(stopLimit(stop)))
    }

    @Test
    fun theBarRunsFromFiveMinutesToNoLimitInFives() {
        assertEquals(5, stopLimit(0))
        assertEquals(45, stopLimit(8))
        assertEquals(180, stopLimit(NO_LIMIT_STOP - 1))
        assertEquals(null, stopLimit(NO_LIMIT_STOP))
    }

    @Test
    fun aLimitPastTheBarRestsAtItsLongestTime() {
        assertEquals(NO_LIMIT_STOP - 1, limitStop(240))
        assertEquals(NO_LIMIT_STOP, limitStop(null))
        assertEquals(0, limitStop(1))
    }
}
