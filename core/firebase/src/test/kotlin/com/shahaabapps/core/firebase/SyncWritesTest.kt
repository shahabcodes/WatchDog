package com.shahaabapps.core.firebase

import org.junit.Assert.assertEquals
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

    @Test fun syncPillWaitsLongerRightAfterStartWhenOnline() {
        assertEquals(10_000L, SyncStatus.patienceMs(online = true, sinceStartMs = 0))
        assertEquals(4_000L, SyncStatus.patienceMs(online = true, sinceStartMs = 6_000))
        assertEquals(2_500L, SyncStatus.patienceMs(online = true, sinceStartMs = 60_000))
    }

    @Test fun offlineSavesAreShownQuickly() {
        assertEquals(2_500L, SyncStatus.patienceMs(online = false, sinceStartMs = 0))
    }
}
