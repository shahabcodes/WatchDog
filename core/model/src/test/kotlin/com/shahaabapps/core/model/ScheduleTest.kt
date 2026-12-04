package com.shahaabapps.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Focus windows and app time windows, including overnight ones and their days. */
class ScheduleTest {

    private val school = FocusWindow(enabled = true, startMinute = 8 * 60, endMinute = 15 * 60, days = setOf(1, 2, 3, 4, 5))
    private val bedtime = FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60)

    @Test fun disabledWindowIsNeverActive() {
        assertFalse(school.copy(enabled = false).activeAt(9 * 60, 1))
    }

    @Test fun dayWindowIsStartInclusiveEndExclusive() {
        assertFalse(school.activeAt(8 * 60 - 1, 1))
        assertTrue(school.activeAt(8 * 60, 1))
        assertTrue(school.activeAt(15 * 60 - 1, 1))
        assertFalse(school.activeAt(15 * 60, 1))
    }

    @Test fun dayWindowFollowsItsDays() {
        assertTrue(school.activeAt(9 * 60, 5))
        assertFalse(school.activeAt(9 * 60, 6))
        assertFalse(school.activeAt(9 * 60, 7))
    }

    @Test fun overnightWindowSpansMidnight() {
        assertTrue(bedtime.activeAt(21 * 60, 3))
        assertTrue(bedtime.activeAt(23 * 60 + 59, 3))
        assertTrue(bedtime.activeAt(0, 3))
        assertTrue(bedtime.activeAt(7 * 60 - 1, 3))
        assertFalse(bedtime.activeAt(7 * 60, 3))
        assertFalse(bedtime.activeAt(12 * 60, 3))
        assertFalse(bedtime.activeAt(21 * 60 - 1, 3))
    }

    @Test fun overnightWindowChecksTheDayGiven() {
        // FocusWindow checks the day it's asked about, before and after midnight alike.
        val schoolNights = bedtime.copy(days = setOf(1, 2, 3, 4, 5))
        assertTrue(schoolNights.activeAt(22 * 60, 5))
        assertFalse(schoolNights.activeAt(60, 6))
        assertTrue(schoolNights.activeAt(60, 1))
    }

    @Test fun emptyFocusWindowIsNeverActive() {
        val empty = FocusWindow(enabled = true, startMinute = 600, endMinute = 600)
        assertFalse(empty.activeAt(600, 1))
        assertFalse(empty.activeAt(0, 1))
    }

    @Test fun defaultFocusIsOff() {
        val focus = FocusSettings()
        (0 until 1440 step 30).forEach { m -> (1..7).forEach { d -> assertFalse(focus.anyActiveAt(m, d)) } }
    }

    @Test fun anyActiveCoversEverySource() {
        val off = FocusSettings()
        assertTrue(off.copy(bedtime = bedtime).anyActiveAt(23 * 60, 6))
        assertTrue(off.copy(school = school).anyActiveAt(9 * 60, 1))
        assertTrue(off.copy(quietTimes = listOf(school.copy(days = setOf(7)))).anyActiveAt(9 * 60, 7))
        assertTrue(off.copy(schoolTimes = listOf(school)).anyActiveAt(9 * 60, 2))
        assertFalse(off.copy(school = school, schoolTimes = listOf(school)).anyActiveAt(9 * 60, 6))
    }

    // ---- TimeWindow (app hours) ----

    @Test fun emptyTimeWindowContainsNothing() {
        assertFalse(TimeWindow(startMinuteOfDay = 60, endMinuteOfDay = 60).contains(1, 60))
    }

    @Test fun wholeDayWindow() {
        val all = TimeWindow()
        assertTrue(all.contains(1, 0))
        assertTrue(all.contains(7, 1439))
        assertFalse(all.copy(daysOfWeek = setOf(1)).contains(2, 600))
    }

    @Test fun dayTimeWindowBounds() {
        val w = TimeWindow(startMinuteOfDay = 600, endMinuteOfDay = 720, daysOfWeek = setOf(3))
        assertFalse(w.contains(3, 599))
        assertTrue(w.contains(3, 600))
        assertTrue(w.contains(3, 719))
        assertFalse(w.contains(3, 720))
        assertFalse(w.contains(4, 600))
    }

    @Test fun overnightTimeWindowBelongsToItsStartDay() {
        // Friday 22:00 – 07:00.
        val w = TimeWindow(startMinuteOfDay = 22 * 60, endMinuteOfDay = 7 * 60, daysOfWeek = setOf(5))
        assertTrue(w.contains(5, 23 * 60))
        assertTrue(w.contains(6, 6 * 60))
        assertFalse(w.contains(6, 23 * 60))
        assertFalse(w.contains(5, 6 * 60))
        assertFalse(w.contains(6, 7 * 60))
    }

    @Test fun sundayNightRunsIntoMonday() {
        val w = TimeWindow(startMinuteOfDay = 22 * 60, endMinuteOfDay = 7 * 60, daysOfWeek = setOf(7))
        assertTrue(w.contains(1, 60))
        assertFalse(w.contains(7, 60))
    }
}
