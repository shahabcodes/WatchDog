package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchScheduleTest {

    private val interval = 60_000L

    /** A schedule whose "random" moment is always [offset] into the interval. */
    private fun scheduleAt(offset: Long) = WatchSchedule(random = { offset })

    @Test
    fun `a visit's first shot is a random moment in the first interval`() {
        val s = scheduleAt(10_000L)
        s.startVisit(now = 100_000L, intervalMs = interval)
        assertEquals(110_000L, s.shotAt)
        assertFalse(s.isDue(109_999L))
        assertTrue(s.isDue(110_000L))
    }

    @Test
    fun `advancing picks a moment in the next interval`() {
        val s = scheduleAt(30_000L)
        s.startVisit(now = 0L, intervalMs = interval)
        s.advance(now = 30_000L, intervalMs = interval)
        assertEquals(90_000L, s.shotAt)
    }

    @Test
    fun `shots are never closer together than the minimum gap`() {
        // The next interval starts at 60s; a zero offset would land just 1s after this shot.
        val s = scheduleAt(0L)
        s.startVisit(now = 0L, intervalMs = interval)
        s.advance(now = 59_000L, intervalMs = interval)
        assertEquals(59_000L + WatchSchedule.MIN_GAP_MS, s.shotAt)
    }

    @Test
    fun `a long pause restarts the interval from now`() {
        val s = scheduleAt(10_000L)
        s.startVisit(now = 0L, intervalMs = interval)
        s.advance(now = 500_000L, intervalMs = interval)
        assertEquals(510_000L, s.shotAt)
    }

    @Test
    fun `the wait is clamped between the minimum and the active tick`() {
        val s = scheduleAt(10_000L)
        s.startVisit(now = 0L, intervalMs = interval)
        assertEquals(WatchSchedule.ACTIVE_TICK_MS, s.waitMs(0L))
        assertEquals(1_000L, s.waitMs(9_000L))
        assertEquals(WatchSchedule.MIN_TICK_MS, s.waitMs(10_000L))
    }

    @Test
    fun `only supervised watched apps and pending new apps are watched`() {
        val watched = AppRule(packageName = "a", watchEverySeconds = 30)
        assertEquals(30, watchIntervalSeconds(true, watched, false, { false }, 15))
        assertEquals(0, watchIntervalSeconds(false, watched, false, { false }, 15))
        assertEquals(0, watchIntervalSeconds(true, AppRule(packageName = "a"), true, { false }, 15))
        assertEquals(15, watchIntervalSeconds(true, null, true, { false }, 15))
        assertEquals(0, watchIntervalSeconds(true, null, true, { true }, 15))
        assertEquals(0, watchIntervalSeconds(true, null, false, { false }, 15))
    }

    @Test
    fun `a scan waits out the rest of the minimum interval`() {
        assertEquals(300L, scanDelayMs(lastScanAt = 1_000L, minIntervalMs = 500L, now = 1_200L))
        assertEquals(0L, scanDelayMs(lastScanAt = 1_000L, minIntervalMs = 500L, now = 1_500L))
        assertTrue(scanDelayMs(lastScanAt = 0L, minIntervalMs = 500L, now = 10_000L) < 0)
    }
}
