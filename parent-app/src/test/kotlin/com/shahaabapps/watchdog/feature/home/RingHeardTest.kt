package com.shahaabapps.watchdog.feature.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingHeardTest {

    private fun heard(vararg on: Boolean): RingHeard = on.fold(RingHeard()) { heard, now -> heard.next(now) }

    @Test
    fun aRingNotSeenYetIsNotOver() {
        assertFalse(RingHeard().over)
        // What is read first can be the ring before this one, ended long ago.
        assertFalse(heard(false).over)
        assertFalse(heard(false, false).over)
    }

    @Test
    fun aRingThatIsGoingIsNotOver() {
        assertFalse(heard(true).over)
        assertFalse(heard(false, true, true).over)
    }

    @Test
    fun aRingSeenGoingAndThenOffIsOver() {
        assertTrue(heard(true, false).over)
        assertTrue(heard(false, true, false).over)
        assertTrue(heard(true, false, false).over)
    }

    @Test
    fun ringingAgainStartsItOver() {
        assertFalse(heard(true, false, true).over)
        assertTrue(heard(true, false, true, false).over)
    }
}
