package com.shahaabapps.watchdog.feature.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The wheels of a time: how a row looks on its curve, and how far a tap or a new time turns a wheel. */
class WheelTurnTest {

    @Test
    fun theMiddleRowIsWholeAndTheOthersCurveAway() {
        val middle = wheelRow(0f)!!
        assertEquals(0f, middle.down, 0f)
        assertEquals(1f, middle.wide, 0.001f)
        assertEquals(1f, middle.tall, 0.001f)
        assertEquals(1f, middle.alpha, 0.001f)
        assertTrue(middle.chosen)

        val next = wheelRow(1f)!!
        assertFalse(next.chosen)
        assertTrue("a row further round is flatter than it is wide", next.tall < next.wide)
        assertTrue("and stands nearer than a whole row", next.down < 1f)
        assertEquals(-next.down, wheelRow(-1f)!!.down, 0.001f)
    }

    @Test
    fun aRowRoundTheBackIsNotSeen() {
        assertNotNull(wheelRow(2.6f))
        assertNull(wheelRow(2.7f))
        assertNull(wheelRow(-3f))
    }

    @Test
    fun aTapTurnsByAsManyRowsAsItIsFromTheMiddle() {
        assertEquals(0, tapSteps(0f))
        assertEquals(0, tapSteps(-23f))
        assertEquals(1, tapSteps(25f))
        assertEquals(-1, tapSteps(-40f))
        assertEquals(2, tapSteps(80f))
    }

    @Test
    fun aNewTimeIsReachedTheShortWay() {
        assertEquals("from :50 on to :00", 60, nearestRow(value = 0, row = 50, count = 60))
        assertEquals("from :10 back to :55", -5, nearestRow(value = 55, row = 10, count = 60))
        assertEquals("a day on stays a day on", 25, nearestRow(value = 1, row = 26, count = 24))
    }
}
