package com.shahaabapps.watchdog.feature.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A row is 330 wide here, the design's own width, so a bar is 24 wide and an
 * hour 55. The four rows are 400 tall together, 100 each.
 */
class HourBarsTest {

    private val width = 330f
    private val height = 400f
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
    fun theDayIsReadFromSixInTheMorning() {
        // The 6:00 AM bar is the first, the 5:30 AM bar the last.
        assertEquals(0, cellOf(12))
        assertEquals(47, cellOf(11))
        assertEquals(36, cellOf(0))
        assertEquals(30, cellOf(42))
        assertEquals(12, slotOf(0))
        assertEquals(11, slotOf(47))
        assertEquals(0, slotOf(36))
        for (slot in 0 until SLOTS) assertEquals(slot, slotOf(cellOf(slot)))
    }

    @Test
    fun aBarHasARowAndAPlaceInIt() {
        assertEquals(4, ROWS)
        assertEquals(12, ROW_BARS)
        // 9:00 PM is the seventh bar of the evening row.
        assertEquals(2, rowOf(30))
        assertEquals(6, columnOf(30))
        assertEquals(30, cellIn(2, 6))
        assertEquals(0, rowOf(11))
        assertEquals(11, columnOf(11))
        assertEquals(3, rowOf(47))
        assertEquals(11, columnOf(47))
        for (cell in 0 until SLOTS) assertEquals(cell, cellIn(rowOf(cell), columnOf(cell)))
    }

    @Test
    fun linesAreCountedFromSixAndWrapRoundTheDay() {
        assertEquals(6 * 60, minuteAtLine(0))
        assertEquals(ninePm, minuteAtLine(30))
        // Midnight is the start of the night row.
        assertEquals(0, minuteAtLine(36))
        assertEquals(5 * 60 + 30, minuteAtLine(47))
        assertEquals(6 * 60, minuteAtLine(48))
        assertEquals(5 * 60 + 30, minuteAtLine(-1))
        assertEquals(900, sinceDayStart(ninePm))
        assertEquals(60, sinceDayStart(sevenAm))
        assertEquals(18 * 60, sinceDayStart(0))
        assertEquals(0, sinceDayStart(6 * 60))
    }

    @Test
    fun aTouchFindsItsColumnInBothDirections() {
        assertEquals(1, columnAt(30f, width, rtl = false))
        assertEquals(10, columnAt(30f, width, rtl = true))
        assertEquals(11, columnAt(330f, width, rtl = false))
        assertEquals(0, columnAt(330f, width, rtl = true))
        assertEquals(0, columnAt(-5f, width, rtl = false))
        assertEquals(11, columnAt(-5f, width, rtl = true))
        assertEquals(0, columnAt(10f, 0f, rtl = false))
    }

    @Test
    fun rowsGoTopToBottom() {
        assertEquals(0, rowAt(99f, height))
        assertEquals(1, rowAt(100f, height))
        assertEquals(3, rowAt(399f, height))
        // A finger pulled past the rows keeps to the nearest one.
        assertEquals(3, rowAt(500f, height))
        assertEquals(0, rowAt(-3f, height))
        assertEquals(0, rowAt(10f, 0f))
    }

    @Test
    fun aTouchFindsItsBarInBothDirections() {
        assertEquals(25, cellAt(30f, 250f, width, height, rtl = false))
        // Right-to-left the row is mirrored, but it is still the third row.
        assertEquals(34, cellAt(30f, 250f, width, height, rtl = true))
        assertEquals(0, cellAt(0f, 0f, width, height, rtl = false))
        assertEquals(11, cellAt(0f, 0f, width, height, rtl = true))
        assertEquals(47, cellAt(329f, 399f, width, height, rtl = false))
    }

    @Test
    fun onlyTheTracksTakeATouch() {
        assertTrue(inTrack(50f, 100f, top = 20f, bottom = 76f))
        assertTrue(inTrack(250f, 100f, top = 20f, bottom = 76f))
        // The names above a track and the hours below it are left to the sheet.
        assertFalse(inTrack(10f, 100f, top = 20f, bottom = 76f))
        assertFalse(inTrack(80f, 100f, top = 20f, bottom = 76f))
        assertFalse(inTrack(310f, 100f, top = 20f, bottom = 76f))
        assertFalse(inTrack(-1f, 100f, top = 20f, bottom = 76f))
        assertFalse(inTrack(450f, 100f, top = 20f, bottom = 76f))
        assertFalse(inTrack(50f, 0f, top = 20f, bottom = 76f))
    }

    @Test
    fun barsAreDrawnInPairsAndMirroredRightToLeft() {
        assertEquals(24f, barWidth(width), 0.001f)
        assertEquals(48f, barWidth(660f), 0.001f)
        assertEquals(2.5f, barLeft(0, width, rtl = false), 0.001f)
        assertEquals(28.5f, barLeft(1, width, rtl = false), 0.001f)
        assertEquals(57.5f, barLeft(2, width, rtl = false), 0.001f)
        assertEquals(303.5f, barLeft(11, width, rtl = false), 0.001f)
        assertEquals(167f, barLeft(3, 660f, rtl = false), 0.001f)
        assertEquals(303.5f, barLeft(0, width, rtl = true), 0.001f)
        assertEquals(2.5f, barLeft(11, width, rtl = true), 0.001f)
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
    fun barsStandWhereTheWindowIsNot() {
        val full = BarPart(0f, 1f)
        assertEquals(full, openPart(14, ninePm, sevenAm))
        assertEquals(full, openPart(41, ninePm, sevenAm))
        assertNull(openPart(13, ninePm, sevenAm))
        assertNull(openPart(42, ninePm, sevenAm))
        assertNull(openPart(0, ninePm, sevenAm))
        // No window: the whole day is open.
        assertEquals(full, openPart(20, 600, 600))
        // 9:10 PM to 7:15 AM: the 9:00 PM bar is open for its first third.
        assertEquals(BarPart(0f, 10f / 30f), openPart(42, ninePm + 10, sevenAm + 15))
        assertEquals(BarPart(0.5f, 1f), openPart(14, ninePm + 10, sevenAm + 15))
    }

    @Test
    fun theGripsAreInTheFirstAndLastOpenBar() {
        assertEquals(14 to 41, openEnds(ninePm, sevenAm))
        assertEquals(30 to 15, openEnds(8 * 60, 15 * 60))
        assertNull(openEnds(600, 600))
        // Half an hour open is too short for two grips.
        assertNull(openEnds(30, 0))
        assertEquals(61f, gripLeft(2, BarPart(0f, 1f), first = true, width = width, rtl = false), 0.001f)
        assertEquals(155f, gripLeft(5, BarPart(0f, 1f), first = false, width = width, rtl = false), 0.001f)
        assertEquals(73f, gripLeft(2, BarPart(0.5f, 1f), first = true, width = width, rtl = false), 0.001f)
        assertEquals(265f, gripLeft(2, BarPart(0f, 1f), first = true, width = width, rtl = true), 0.001f)
    }

    @Test
    fun theBubbleFollowsTheFingerButStaysByTheBars() {
        assertEquals(60f, bubbleLeft(100f, 80f, width, 6f), 0.001f)
        assertEquals(-6f, bubbleLeft(10f, 80f, width, 6f), 0.001f)
        assertEquals(256f, bubbleLeft(320f, 80f, width, 6f), 0.001f)
        assertEquals(-6f, bubbleLeft(100f, 400f, width, 6f), 0.001f)
    }

    @Test
    fun aFingerNearAnEndTakesThatEnd() {
        assertEquals(Pull.Start, grabAt(30, ninePm, sevenAm).pull)
        assertEquals(Pull.Start, grabAt(29, ninePm, sevenAm).pull)
        assertEquals(Pull.End, grabAt(1, ninePm, sevenAm).pull)
        assertEquals(Pull.End, grabAt(2, ninePm, sevenAm).pull)
        // Close to an end the pull starts from where the end is.
        assertEquals(Grab(Pull.End, 1, 2f, 1, ninePm, sevenAm), grabAt(1, ninePm, sevenAm))
        assertEquals(Grab(Pull.Start, 30, 30f, 31, ninePm, sevenAm), grabAt(30, ninePm, sevenAm))
        // The same bars are under the mirrored spot right-to-left.
        assertEquals(Pull.Start, grabAt(cellAt(27f, 250f, width, height, rtl = true), ninePm, sevenAm).pull)
        // An end at midnight is held from the night row.
        assertEquals(Pull.End, grabAt(36, ninePm - 300, 0).pull)
    }

    @Test
    fun aFingerAwayFromBothEndsTakesTheNearerOne() {
        // 2:00 PM is nearer 9:00 PM than 7:00 AM; 11:00 AM and 2:00 AM are nearer 7:00 AM.
        assertEquals(Grab(Pull.Start, 16, 16f, 16, ninePm, sevenAm), grabAt(16, ninePm, sevenAm))
        assertEquals(Grab(Pull.End, 10, 11f, 11, ninePm, sevenAm), grabAt(10, ninePm, sevenAm))
        assertEquals(Grab(Pull.End, 40, 40f, 40, ninePm, sevenAm), grabAt(40, ninePm, sevenAm))
    }

    @Test
    fun aTapMovesTheNearerEndToTheTappedBar() {
        val now = ninePm to sevenAm
        // A closed bar opens.
        assertEquals(ninePm to 6 * 60 + 30, tapped(grabAt(1, ninePm, sevenAm), now))
        assertEquals(ninePm + 30 to sevenAm, tapped(grabAt(30, ninePm, sevenAm), now))
        assertEquals(ninePm to 2 * 60, tapped(grabAt(40, ninePm, sevenAm), now))
        // An open bar closes.
        assertEquals(ninePm to sevenAm + 30, tapped(grabAt(2, ninePm, sevenAm), now))
        assertEquals(ninePm - 30 to sevenAm, tapped(grabAt(29, ninePm, sevenAm), now))
        assertEquals(14 * 60 to sevenAm, tapped(grabAt(16, ninePm, sevenAm), now))
        assertEquals(ninePm to 11 * 60 + 30, tapped(grabAt(10, ninePm, sevenAm), now))
    }

    @Test
    fun aTapRoundsAnExactMinuteButHoldingDoesNot() {
        val now = ninePm + 10 to sevenAm
        val grab = grabAt(30, ninePm + 10, sevenAm)
        assertEquals(Pull.Start, grab.pull)
        assertEquals(ninePm to sevenAm, tapped(grab, now))
        // The finger is down but still on its first bar: 9:10 PM stays 9:10 PM.
        assertEquals(now, pulled(grab, 30, now))
        assertEquals(ninePm + 30 to sevenAm, pulled(grab, 31, now))
        assertEquals(ninePm - 30 to sevenAm, pulled(grab, 29, now))
        // Back on the first bar the exact minute is back too.
        assertEquals(now, pulled(grab, 30, ninePm - 30 to sevenAm))
    }

    @Test
    fun aTapWithNoWindowClosesTheTappedBar() {
        assertEquals(10 * 60 to 10 * 60 + 30, tapped(grabAt(8, 600, 600), 600 to 600))
        assertEquals(10 * 60 to 12 * 60, pulled(grabAt(8, 600, 600), 11, 600 to 600))
    }

    @Test
    fun pullingAnEndMovesOnlyThatEnd() {
        val now = ninePm to sevenAm
        assertEquals(20 * 60 to sevenAm, pulled(grabAt(30, ninePm, sevenAm), 28, now))
        assertEquals(ninePm to 8 * 60, pulled(grabAt(1, ninePm, sevenAm), 3, now))
        // Right-to-left the finger is over the mirrored bars: 193 from the left is the 8:00 PM bar.
        assertEquals(20 * 60 to sevenAm, pulled(grabAt(30, ninePm, sevenAm), cellAt(193f, 250f, width, height, rtl = true), now))
        // From far away the nearer end comes to the finger first, then follows it.
        assertEquals(14 * 60 to sevenAm, pulled(grabAt(16, ninePm, sevenAm), 16, now))
        assertEquals(15 * 60 to sevenAm, pulled(grabAt(16, ninePm, sevenAm), 18, now))
    }

    @Test
    fun pullingAcrossRowsMovesSixHoursARow() {
        val now = ninePm to sevenAm
        // One row up from the evening row, same place in the row.
        assertEquals(15 * 60 to sevenAm, pulled(grabAt(30, ninePm, sevenAm), 18, now))
        assertEquals(ninePm to 13 * 60, pulled(grabAt(2, ninePm, sevenAm), 14, now))
        assertEquals(
            15 * 60 to sevenAm,
            pulled(grabAt(30, ninePm, sevenAm), cellAt(180f, 150f, width, height, rtl = false), now),
        )
    }

    @Test
    fun pullingTheEndBeforeTheStartRunsPastMidnight() {
        val now = ninePm to 23 * 60
        val grab = grabAt(33, ninePm, 23 * 60)
        assertEquals(Pull.End, grab.pull)
        val evening = pulled(grab, 1, now)
        assertEquals(ninePm to sevenAm, evening)
        assertTrue(evening.second < evening.first)
        assertEquals(ninePm to 0, pulled(grab, 35, now))
    }

    @Test
    fun anEndNeverLandsOnTheOtherOne() {
        val evening = ninePm to 23 * 60
        assertEquals(evening, pulled(grabAt(33, ninePm, 23 * 60), 29, evening))
        val night = ninePm to sevenAm
        assertEquals(night, pulled(grabAt(30, ninePm, sevenAm), 2, night))
        // A tap that would do it changes nothing either.
        assertEquals(600 to 630, tapped(grabAt(8, 600, 630), 600 to 630))
    }

    @Test
    fun aWindowNeverFillsTheWholeDay() {
        // 9:10 PM to 9:00 PM would leave ten minutes open; 8:30 PM is the furthest the end goes.
        val now = ninePm + 10 to sevenAm
        val grab = grabAt(2, ninePm + 10, sevenAm)
        assertEquals(now, pulled(grab, 30, now))
        assertEquals(ninePm + 10 to ninePm - 30, pulled(grab, 29, now))
        // Midnight to 11:30 PM is the longest; one more bar would land the end on the start.
        val late = 0 to 23 * 60
        assertEquals(0 to LAST_SLOT_MINUTE, pulled(grabAt(34, 0, 23 * 60), 35, late))
        assertEquals(late, pulled(grabAt(34, 0, 23 * 60), 36, late))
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
