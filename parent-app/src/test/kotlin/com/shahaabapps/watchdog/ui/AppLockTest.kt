package com.shahaabapps.watchdog.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    @Test fun `a short step out does not lock, half a minute does`() {
        assertFalse(AppLock.locksAgain(leftAt = 1_000, now = 30_900))
        assertTrue(AppLock.locksAgain(leftAt = 1_000, now = 31_000))
    }

    @Test fun `opening for the first time is not coming back`() {
        assertFalse(AppLock.locksAgain(leftAt = 0, now = 9_000_000))
    }

    @Test fun `nobody signed in and a lock that is off lock nothing`() {
        assertFalse(AppLock.isOnFor(null))
        assertFalse(AppLock.isLocked("someone"))
    }
}
