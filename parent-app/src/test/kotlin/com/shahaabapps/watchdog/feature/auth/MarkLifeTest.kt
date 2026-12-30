package com.shahaabapps.watchdog.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The mark's idle life: it blinks, looks aside and sways, gently, and its clock starts again without a jump. */
class MarkLifeTest {
    private val loop = 22.2f

    @Test
    fun theEyesAreOpenButForAQuickBlink() {
        assertEquals(1f, markBlink(1f), 0f)
        assertEquals(1f, markBlink(3.6f), 0f)
        // Half-way through a blink they are nearly shut, never quite.
        val shut = markBlink(3.7f + 0.08f)
        assertTrue(shut in 0.05f..0.2f)
        for (i in 0..2220) assertTrue(markBlink(i / 100f) in 0f..1f)
    }

    @Test
    fun itLooksAsideForAMomentAndBack() {
        assertEquals(0f, markGlance(2f), 0f)
        assertEquals(-1f, markGlance(5f), 0.001f)
        // Easing there: part of the way.
        val easing = markGlance(4.45f + 0.1f)
        assertTrue(easing < 0f && easing > -1f)
        for (i in 0..2220) assertTrue(markGlance(i / 100f) in -1f..0f)
    }

    @Test
    fun theSwayIsSmall() {
        for (i in 0..2220) assertTrue(markSway(i / 100f) in -1.5f..1.5f)
    }

    @Test
    fun theClockStartsAgainWithoutAJump() {
        assertEquals(markBlink(0f), markBlink(loop - 0.001f), 0.05f)
        assertEquals(markGlance(0f), markGlance(loop - 0.001f), 0.05f)
        assertEquals(markSway(0f), markSway(loop - 0.001f), 0.05f)
    }
}
