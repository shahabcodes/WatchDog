package com.shahaabapps.core.firebase

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncWritesTest {

    private val now = 1_000_000_000L
    private val day = RecentWrites.REFRESH_MS

    @Test fun sameValueWrittenRecentlyIsFresh() {
        assertTrue(RecentWrites.isFresh("abc|${now - 60_000}", "abc", now))
    }

    @Test fun aChangedValueIsWrittenAgain() {
        assertFalse(RecentWrites.isFresh("abc|${now - 60_000}", "abd", now))
    }

    @Test fun aDayOldWriteIsRefreshed() {
        assertFalse(RecentWrites.isFresh("abc|${now - day}", "abc", now))
        assertTrue(RecentWrites.isFresh("abc|${now - day + 1}", "abc", now))
    }

    @Test fun nothingStoredOrGarbageMeansWrite() {
        assertFalse(RecentWrites.isFresh(null, "abc", now))
        assertFalse(RecentWrites.isFresh("abc", "abc", now))
        assertFalse(RecentWrites.isFresh("abc|soon", "abc", now))
    }

    @Test fun aClockSetBackMeansWrite() {
        assertFalse(RecentWrites.isFresh("abc|${now + 60_000}", "abc", now))
    }

    @Test fun valuesMayContainTheSeparator() {
        assertTrue(RecentWrites.isFresh("a|b|${now - 1}", "a|b", now))
    }

    @Test fun aStuckConnectionIsTriedAgainAfterFiveSecondsThenLessAndLessOften() {
        assertFalse(ServerLink.nudgeDue(stuckMs = 4_900, tries = 0, sinceLastMs = 60_000))
        assertTrue(ServerLink.nudgeDue(stuckMs = 5_000, tries = 0, sinceLastMs = 60_000))
        assertFalse(ServerLink.nudgeDue(stuckMs = 12_900, tries = 1, sinceLastMs = 7_900))
        assertTrue(ServerLink.nudgeDue(stuckMs = 13_000, tries = 1, sinceLastMs = 8_000))
        assertTrue(ServerLink.nudgeDue(stuckMs = 37_000, tries = 4, sinceLastMs = 8_000))
        assertFalse(ServerLink.nudgeDue(stuckMs = 45_000, tries = 5, sinceLastMs = 8_000))
        assertTrue(ServerLink.nudgeDue(stuckMs = 57_000, tries = 5, sinceLastMs = 20_000))
    }
}
