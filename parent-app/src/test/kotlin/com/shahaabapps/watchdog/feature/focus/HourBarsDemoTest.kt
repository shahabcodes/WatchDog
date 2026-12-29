package com.shahaabapps.watchdog.feature.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Show me how": the finger's path over the bars, and that what the bars show under it is a real pull. */
class HourBarsDemoTest {
    private val size = 330f to 400f
    private val ninePm = 21 * 60
    private val sevenAm = 7 * 60

    @Test
    fun theFingerFadesInPressesPullsLetsGoAndFadesOut() {
        val start = demoFrame(0f)
        assertEquals(0f, start.alpha, 0f)
        assertEquals(0f, start.along, 0f)
        assertFalse(start.holds)
        // Down and pressing, before it has moved.
        val down = demoFrame(0.23f)
        assertEquals(1f, down.alpha, 0f)
        assertEquals(1f, down.press, 0f)
        assertEquals(0f, down.along, 0f)
        assertTrue(down.holds)
        // Half way through the pull.
        assertEquals(0.5f, demoFrame(0.47f).along, 0.001f)
        // At the far end, still holding; then it lets go and goes.
        val there = demoFrame(0.72f)
        assertEquals(1f, there.along, 0f)
        assertTrue(there.holds)
        assertFalse(demoFrame(0.84f).holds)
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
    fun theBarsShowTheWindowAsItIsUntilTheFingerHolds() {
        assertNull(demoWindow(demoFrame(0f), size, rtl = false, start = ninePm, end = sevenAm))
        assertNull(demoWindow(demoFrame(0.9f), size, rtl = false, start = ninePm, end = sevenAm))
    }

    @Test
    fun underTheFingerTheBarsShowWhatARealPullWouldDo() {
        // It comes down on the 12:30 PM bar: the wake-up end is nearer, and a touch there brings it to 1 PM.
        assertEquals(Pull.End, demoPull(size, rtl = false, start = ninePm, end = sevenAm))
        assertEquals(ninePm to 13 * 60, demoWindow(demoFrame(0.23f), size, rtl = false, start = ninePm, end = sevenAm))
        // Pulled six bars along the row: three hours later.
        assertEquals(ninePm to 16 * 60, demoWindow(demoFrame(0.72f), size, rtl = false, start = ninePm, end = sevenAm))
        // The same bars right-to-left.
        assertEquals(ninePm to 16 * 60, demoWindow(demoFrame(0.72f), size, rtl = true, start = ninePm, end = sevenAm))
    }

    @Test
    fun aPullTheBarsWouldRefuseIsNotShown() {
        // School 8 AM to 3 PM: every frame is a window the bars themselves allow.
        for (step in 0..100) {
            val shown = demoWindow(demoFrame(step / 100f), size, rtl = false, start = 8 * 60, end = 15 * 60) ?: continue
            val length = Math.floorMod(shown.second - shown.first, 24 * 60)
            assertTrue(length in SLOT_MINUTES..LAST_SLOT_MINUTE)
        }
    }
}
