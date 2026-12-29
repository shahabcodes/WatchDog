package com.shahaabapps.watchdog.feature.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bars are 480 wide here, so one half hour is 10 and a bar's middle ends in 5. */
class HourBarsTest {

    private val width = 480f
    private val ninePm = 21 * 60
    private val sevenAm = 7 * 60

    @Test
    fun halfHoursAreSeenSoExactMinutesAreNotRounded() {
        assertTrue(onHalfHours(ninePm, sevenAm))
        assertTrue(onHalfHours(8 * 60 + 30, 15 * 60))
        assertFalse(onHalfHours(ninePm + 10, sevenAm))
        assertFalse(onHalfHours(ninePm, sevenAm + 45))
    }

    @Test
    fun theDayRunsFromTheStartSide() {
        assertEquals(0.25f, dayFraction(120f, width, rtl = false), 0.0001f)
        assertEquals(0.75f, dayFraction(120f, width, rtl = true), 0.0001f)
        assertEquals(0f, dayFraction(-40f, width, rtl = false), 0f)
        assertEquals(0f, dayFraction(900f, width, rtl = true), 0f)
        assertEquals(0f, dayFraction(10f, 0f, rtl = false), 0f)
    }

    @Test
    fun aTouchFindsItsBarInBothDirections() {
        assertEquals(12, slotAt(125f, width, rtl = false))
        assertEquals(35, slotAt(125f, width, rtl = true))
        assertEquals(47, slotAt(480f, width, rtl = false))
        assertEquals(0, slotAt(480f, width, rtl = true))
        assertEquals(0, slotAt(-5f, width, rtl = false))
    }

    @Test
    fun aTouchSnapsToTheNearestHalfHourLine() {
        assertEquals(10 * 60 + 30, edgeMinuteAt(214f, width, rtl = false))
        assertEquals(11 * 60, edgeMinuteAt(216f, width, rtl = false))
        assertEquals(13 * 60 + 30, edgeMinuteAt(214f, width, rtl = true))
        // The far edge is midnight again.
        assertEquals(0, edgeMinuteAt(480f, width, rtl = false))
        assertEquals(0, edgeMinuteAt(0f, width, rtl = true))
    }

    @Test
    fun barsAndTimesAreDrawnMirroredRightToLeft() {
        assertEquals(30f, slotLeft(3, width, rtl = false), 0.001f)
        assertEquals(470f, slotLeft(0, width, rtl = true), 0.001f)
        assertEquals(0f, slotLeft(47, width, rtl = true), 0.001f)
        assertEquals(120f, minuteX(6 * 60, width, rtl = false), 0.001f)
        assertEquals(360f, minuteX(6 * 60, width, rtl = true), 0.001f)
    }

    @Test
    fun aWindowPastMidnightFillsBothEndsOfTheDay() {
        val full = BarPart(0f, 1f)
        assertEquals(full, closedPart(42, ninePm, sevenAm))
        assertEquals(full, closedPart(47, ninePm, sevenAm))
        assertEquals(full, closedPart(0, ninePm, sevenAm))
        assertEquals(full, closedPart(13, ninePm, sevenAm))
        assertNull(closedPart(14, ninePm, sevenAm))
        assertNull(closedPart(41, ninePm, sevenAm))
    }

    @Test
    fun aDayWindowFillsOnlyItsOwnBars() {
        assertNull(closedPart(15, 8 * 60, 15 * 60))
        assertEquals(BarPart(0f, 1f), closedPart(16, 8 * 60, 15 * 60))
        assertEquals(BarPart(0f, 1f), closedPart(29, 8 * 60, 15 * 60))
        assertNull(closedPart(30, 8 * 60, 15 * 60))
        assertNull(closedPart(20, 600, 600))
    }

    @Test
    fun anExactMinuteFillsPartOfItsBar() {
        // 9:10 PM to 7:15 AM: the 9:00 PM bar is closed from a third of the way in.
        assertEquals(BarPart(10f / 30f, 1f), closedPart(42, ninePm + 10, sevenAm + 15))
        assertEquals(BarPart(0f, 0.5f), closedPart(14, ninePm + 10, sevenAm + 15))
    }

    @Test
    fun aFingerNearAnEndTakesThatEnd() {
        assertEquals(Pull.Start, pullAt(425f, width, rtl = false, start = ninePm, end = sevenAm))
        assertEquals(Pull.End, pullAt(140f, width, rtl = false, start = ninePm, end = sevenAm))
        assertEquals(Pull.Start, pullAt(60f, width, rtl = true, start = ninePm, end = sevenAm))
        assertEquals(Pull.End, pullAt(340f, width, rtl = true, start = ninePm, end = sevenAm))
        // An end at midnight is close to both edges of the day.
        assertEquals(Pull.End, pullAt(470f, width, rtl = false, start = ninePm - 300, end = 0))
    }

    @Test
    fun aFingerAwayFromBothEndsDrawsANewStretch() {
        assertEquals(Pull.Paint(25), pullAt(255f, width, rtl = false, start = ninePm, end = sevenAm))
        assertEquals(Pull.Paint(22), pullAt(255f, width, rtl = true, start = ninePm, end = sevenAm))
        assertEquals(Pull.Paint(42), pullAt(425f, width, rtl = false, start = 600, end = 600))
    }

    @Test
    fun pullingAnEndMovesOnlyThatEnd() {
        assertEquals(20 * 60 to sevenAm, pulled(Pull.Start, 400f, width, false, ninePm, sevenAm))
        assertEquals(ninePm to 8 * 60, pulled(Pull.End, 160f, width, false, ninePm, sevenAm))
        assertEquals(20 * 60 to sevenAm, pulled(Pull.Start, 80f, width, true, ninePm, sevenAm))
    }

    @Test
    fun pullingTheEndBeforeTheStartRunsPastMidnight() {
        val evening = pulled(Pull.End, 140f, width, false, ninePm, 23 * 60)
        assertEquals(ninePm to sevenAm, evening)
        assertTrue(evening.second < evening.first)
        assertEquals(ninePm to 0, pulled(Pull.End, 480f, width, false, ninePm, sevenAm))
    }

    @Test
    fun anEndNeverLandsOnTheOtherOne() {
        assertEquals(ninePm to sevenAm, pulled(Pull.End, 420f, width, false, ninePm, sevenAm))
        assertEquals(ninePm to sevenAm, pulled(Pull.Start, 140f, width, false, ninePm, sevenAm))
    }

    @Test
    fun pullingAcrossTheBarsDrawsAStretchEitherWay() {
        assertEquals(12 * 60 + 30 to 15 * 60 + 30, pulled(Pull.Paint(25), 305f, width, false, ninePm, sevenAm))
        assertEquals(10 * 60 to 13 * 60, pulled(Pull.Paint(25), 205f, width, false, ninePm, sevenAm))
        assertEquals(12 * 60 + 30 to 13 * 60, pulled(Pull.Paint(25), 255f, width, false, ninePm, sevenAm))
        // Right-to-left the same bars are under the mirrored spot.
        assertEquals(12 * 60 + 30 to 15 * 60 + 30, pulled(Pull.Paint(25), 175f, width, true, ninePm, sevenAm))
    }

    @Test
    fun aStretchCanEndAtMidnightButNeverFillsTheWholeDay() {
        assertEquals(20 * 60 to 0, pulled(Pull.Paint(40), 475f, width, false, ninePm, sevenAm))
        assertEquals(0 to LAST_SLOT_MINUTE, pulled(Pull.Paint(0), 475f, width, false, ninePm, sevenAm))
        assertEquals(0 to LAST_SLOT_MINUTE, pulled(Pull.Paint(47), 5f, width, false, ninePm, sevenAm))
    }

    @Test
    fun aStepGoesToTheNextHalfHour() {
        assertEquals(ninePm + 30, halfStep(ninePm, later = true, other = sevenAm))
        assertEquals(ninePm - 30, halfStep(ninePm, later = false, other = sevenAm))
        // 9:10 PM steps to 9:30 PM or back to 9:00 PM, not to 9:40 PM.
        assertEquals(ninePm + 30, halfStep(ninePm + 10, later = true, other = sevenAm))
        assertEquals(ninePm, halfStep(ninePm + 10, later = false, other = sevenAm))
    }

    @Test
    fun aStepWrapsRoundMidnightAndJumpsTheOtherEnd() {
        assertEquals(0, halfStep(LAST_SLOT_MINUTE, later = true, other = sevenAm))
        assertEquals(LAST_SLOT_MINUTE, halfStep(0, later = false, other = sevenAm))
        assertEquals(sevenAm + 30, halfStep(sevenAm - 30, later = true, other = sevenAm))
        assertEquals(sevenAm - 30, halfStep(sevenAm + 30, later = false, other = sevenAm))
    }

    @Test
    fun aSliderValueSnapsToAHalfHour() {
        assertEquals(ninePm, snapToSlot(ninePm + 14f))
        assertEquals(ninePm + 30, snapToSlot(ninePm + 16f))
        assertEquals(0, snapToSlot(-50f))
        assertEquals(LAST_SLOT_MINUTE, snapToSlot(5000f))
    }
}
