package com.shahaabapps.shield.feature.kid

import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Test

class MyAppsTextTest {

    @Test
    fun `limits read as hours, hours and minutes, or minutes`() {
        assertEquals("1h", formatLimit(60))
        assertEquals("2h", formatLimit(120))
        assertEquals("1h 30m", formatLimit(90))
        assertEquals("45m", formatLimit(45))
    }

    @Test
    fun `time windows are joined with commas`() {
        val windows = listOf(
            TimeWindow(startMinuteOfDay = 8 * 60, endMinuteOfDay = 11 * 60),
            TimeWindow(startMinuteOfDay = 14 * 60, endMinuteOfDay = 16 * 60 + 30),
        )
        assertEquals("8:00 AM – 11:00 AM, 2:00 PM – 4:30 PM", hoursText(windows))
    }

    @Test
    fun `watch frequency is described in the child's words`() {
        assertEquals("about every 5 minutes", watchOften(300))
        assertEquals("about every 10 minutes", watchOften(600))
        assertEquals("about once a minute", watchOften(60))
        assertEquals("about once a minute", watchOften(120))
        assertEquals("about 4 times a minute", watchOften(15))
    }
}
