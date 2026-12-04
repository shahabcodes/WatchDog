package com.shahaabapps.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DayTimeTest {

    @Test fun daySetsMatchTheIsoNumbers() {
        assertEquals(setOf(1, 2, 3, 4, 5, 6, 7), IsoDays.ALL)
        assertEquals(setOf(1, 2, 3, 4, 5), IsoDays.WEEKDAYS)
        assertEquals(setOf(6, 7), IsoDays.WEEKEND)
        assertEquals(IsoDays.ALL, IsoDays.RANGE.toSet())
    }

    @Test fun minutesOfDay() {
        assertEquals(1440, DayTime.MINUTES_PER_DAY)
        assertEquals(1439, DayTime.LAST_MINUTE_OF_DAY)
    }

    @Test fun defaultsAreUnchanged() {
        assertEquals(TimeWindow(0, 1440, setOf(1, 2, 3, 4, 5, 6, 7)), TimeWindow())
        val focus = FocusSettings()
        assertEquals(21 * 60 to 7 * 60, focus.bedtime.startMinute to focus.bedtime.endMinute)
        assertEquals(8 * 60 to 15 * 60, focus.school.startMinute to focus.school.endMinute)
        assertEquals(setOf(1, 2, 3, 4, 5), focus.school.days)
    }
}
