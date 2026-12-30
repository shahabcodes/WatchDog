package com.shahaabapps.watchdog.feature.focus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Show me how" plays by itself only the first time a page with hour bars is seen. */
class DemoFirstVisitTest {

    @Test
    fun itPlaysByItselfTheFirstTimeThePageIsSeen() {
        assertTrue(demoPlaysByItself(seen = false, still = false, ready = true, guideRunning = false))
    }

    @Test
    fun itNeverPlaysByItselfAgain() {
        assertFalse(demoPlaysByItself(seen = true, still = false, ready = true, guideRunning = false))
    }

    @Test
    fun itNeverPlaysWithAnimationsRemoved() {
        assertFalse(demoPlaysByItself(seen = false, still = true, ready = true, guideRunning = false))
    }

    @Test
    fun itWaitsForTheBarsAndStaysAwayOnceThePageWasTouched() {
        assertFalse(demoPlaysByItself(seen = false, still = false, ready = false, guideRunning = false))
    }

    @Test
    fun itDoesNotPlayOverAGuide() {
        assertFalse(demoPlaysByItself(seen = false, still = false, ready = true, guideRunning = true))
    }
}
