package com.shahaabapps.watchdog.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManageChildrenTextTest {
    private val now = 1_700_000_000_000L
    private val min = 60_000L

    @Test fun onlineWithinFiveMinutes() {
        assertTrue(deviceOnline(now - 4 * min, now))
        assertTrue(deviceOnline(now, now))
        assertFalse(deviceOnline(now - 5 * min, now))
        assertFalse(deviceOnline(now - 60 * min, now))
    }

    @Test fun neverSeenIsOffline() {
        assertFalse(deviceOnline(0, now))
    }

    @Test fun restoreTitles() {
        assertEquals("Phone restored", restoreDoneTitle(0))
        assertEquals("Restore waiting", restoreDoneTitle(30))
    }

    @Test fun restoreMessageNamesTheWait() {
        assertTrue(restoreDoneMessage(30).startsWith("Another parent also supervises this child, so the restore waits about 30 minutes "))
        assertTrue(restoreDoneMessage(0).startsWith("The reinstalled phone is becoming this child again"))
    }
}
