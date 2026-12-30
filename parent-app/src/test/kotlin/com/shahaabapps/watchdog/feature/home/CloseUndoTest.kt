package com.shahaabapps.watchdog.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Undo after Close apps: what is written back is exactly what each device had before, and only where it changed. */
class CloseUndoTest {

    private val now = 1_000_000L
    private val inAnHour = now + 3_600_000L

    @Test
    fun aClosedUntilThatHasPassedCountsAsNone() {
        assertEquals(inAnHour, closedUntilAt(inAnHour, now))
        assertEquals(0L, closedUntilAt(now - 1, now))
        assertEquals(0L, closedUntilAt(now, now))
        assertEquals(0L, closedUntilAt(0L, now))
    }

    @Test
    fun closingAppsThatWereOpenIsUndoneByOpeningThem() {
        val back = closeUndo(listOf(ClosedWas("p1", 0L)), written = inAnHour)
        assertEquals(listOf(ClosedWas("p1", 0L)), back)
    }

    @Test
    fun closingForLongerPutsTheEarlierEndBack() {
        val back = closeUndo(listOf(ClosedWas("p1", inAnHour)), written = inAnHour * 2)
        assertEquals(inAnHour, back.single().untilMillis)
    }

    @Test
    fun openingAgainIsUndoneByClosingUntilTheSameTime() {
        val back = closeUndo(listOf(ClosedWas("p1", inAnHour), ClosedWas("p2", 0L)), written = 0L)
        assertEquals("only the device that was closed is written to", listOf(ClosedWas("p1", inAnHour)), back)
    }

    @Test
    fun nothingIsOfferedWhenNothingWasReadOrNothingChanged() {
        assertTrue(closeUndo(null, written = inAnHour).isEmpty())
        assertTrue(closeUndo(listOf(ClosedWas("p1", inAnHour)), written = inAnHour).isEmpty())
        assertTrue(closeUndo(emptyList(), written = 0L).isEmpty())
    }
}
