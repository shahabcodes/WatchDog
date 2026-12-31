package com.shahaabapps.watchdog.feature.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Show me how": the finger's path over the bars; and how the bars swell under a real finger. */
class HourBarsDemoTest {
    @Test
    fun theFingerFadesInPressesPullsLetsGoAndFadesOut() {
        val start = demoFrame(0f)
        assertEquals(0f, start.alpha, 0f)
        assertEquals(0f, start.along, 0f)
        assertEquals(0f, start.press, 0f)
        // Down and pressing, before it has moved.
        val down = demoFrame(0.23f)
        assertEquals(1f, down.alpha, 0f)
        assertEquals(1f, down.press, 0f)
        assertEquals(0f, down.along, 0f)
        // Half way through the pull.
        assertEquals(0.5f, demoFrame(0.47f).along, 0.001f)
        // At the far end, still holding; then it lets go and goes.
        val there = demoFrame(0.72f)
        assertEquals(1f, there.along, 0f)
        assertEquals(1f, there.press, 0f)
        assertEquals(0f, demoFrame(0.84f).press, 0f)
        assertEquals(0f, demoFrame(1f).alpha, 0f)
    }

    @Test
    fun theFingerOnlyEverMovesForward() {
        var last = 0f
        for (step in 0..100) {
            val along = demoFrame(step / 100f).along
            assertTrue(along >= last)
            last = along
        }
    }

    @Test
    fun itPlaysTwiceAndThenEnds() {
        assertEquals(0f, demoShare(0f)!!, 0f)
        assertEquals(0.5f, demoShare(0.5f)!!, 0.001f)
        assertEquals(0.25f, demoShare(1.25f)!!, 0.001f)
        assertNull(demoShare(DEMO_LOOPS.toFloat()))
        assertNull(demoShare(-0.1f))
    }

    @Test
    fun rightToLeftTheFingerStartsFromTheRight() {
        assertEquals(DEMO_FROM * 330f, demoX(0f, 330f, rtl = false), 0.01f)
        assertEquals(DEMO_TO * 330f, demoX(1f, 330f, rtl = false), 0.01f)
        assertEquals(330f - DEMO_FROM * 330f, demoX(0f, 330f, rtl = true), 0.01f)
        assertEquals(330f - DEMO_TO * 330f, demoX(1f, 330f, rtl = true), 0.01f)
    }

    @Test
    fun aBarSwellsMostRightUnderAFingerAndNotFarFromIt() {
        assertEquals(1f, swell(0f), 0f)
        assertEquals(swell(-26f), swell(26f), 0f)
        assertTrue(swell(26f) in 0.5f..0.7f)
        assertTrue(swell(110f) < 0.01f)
    }
}
