package com.shahaabapps.watchdog.feature.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class FocusFormatTest {

    @Test
    fun clockUsesTwelveHourTime() {
        assertEquals("12:00 AM", clock(0))
        assertEquals("9:30 AM", clock(9 * 60 + 30))
        assertEquals("12:00 PM", clock(12 * 60))
        assertEquals("1:05 PM", clock(13 * 60 + 5))
        assertEquals("11:59 PM", clock(23 * 60 + 59))
    }

    @Test
    fun clockWrapsPastMidnight() {
        assertEquals("12:00 AM", clock(24 * 60))
        assertEquals("1:15 AM", clock(25 * 60 + 15))
    }

    @Test
    fun daysSummaryNamesCommonSets() {
        assertEquals("Every day", daysSummary((1..7).toSet()))
        assertEquals("Weekdays", daysSummary(setOf(1, 2, 3, 4, 5)))
        assertEquals("Weekends", daysSummary(setOf(6, 7)))
        assertEquals("No days", daysSummary(emptySet()))
    }

    @Test
    fun daysSummaryListsOtherDaysInOrder() {
        assertEquals("Tue, Thu", daysSummary(setOf(4, 2)))
        assertEquals("Mon, Sat", daysSummary(setOf(6, 1)))
    }

    @Test
    fun zoneGmtLabelIsShortAndDropsEmptyMinutes() {
        assertEquals("GMT", zoneGmtLabel("UTC"))
        assertEquals("GMT+4", zoneGmtLabel("Asia/Dubai"))
        assertEquals("GMT+5:30", zoneGmtLabel("Asia/Kolkata"))
        assertEquals("GMT-5", zoneGmtLabel("America/Bogota"))
        assertEquals("", zoneGmtLabel("Not/AZone"))
    }

    @Test
    fun zoneOffsetLabelShowsUtcOffset() {
        assertEquals("UTC", zoneOffsetLabel("UTC"))
        assertEquals("UTC+04:00", zoneOffsetLabel("Asia/Dubai"))
        assertEquals("UTC+05:30", zoneOffsetLabel("Asia/Kolkata"))
        assertEquals("", zoneOffsetLabel("Not/AZone"))
    }

    @Test
    fun zoneCityUsesCurrentNames() {
        assertEquals("Dubai", zoneCity("Asia/Dubai"))
        assertEquals("New York", zoneCity("America/New_York"))
        assertEquals("Kolkata", zoneCity("Asia/Calcutta"))
        assertEquals("Kyiv", zoneCity("Europe/Kiev"))
    }

    @Test
    fun pickableZonesDropsOldAndTechnicalIds() {
        val ids = listOf("Europe/London", "Etc/GMT+1", "SystemV/AST4", "UTC", "Asia/Calcutta", "Asia/Dubai")
        assertEquals(listOf("Asia/Dubai", "Europe/London"), pickableZones(ids))
    }

    @Test
    fun pickableZonesKeepsCurrentSpellingsOfRealZones() {
        val zones = pickableZones(ZoneId.getAvailableZoneIds())
        assertTrue("Asia/Kolkata" in zones)
        assertFalse("Asia/Calcutta" in zones)
        assertEquals(zones.sorted(), zones)
    }

    @Test
    fun filterZonesMatchesIdOrCity() {
        val all = listOf("America/New_York", "Asia/Dubai", "Asia/Kolkata")
        assertEquals(all, filterZones(all, "  "))
        assertEquals(listOf("Asia/Kolkata"), filterZones(all, " kolkata "))
        assertEquals(listOf("America/New_York"), filterZones(all, "new york"))
        assertEquals(listOf("Asia/Dubai", "Asia/Kolkata"), filterZones(all, "ASIA"))
        assertEquals(emptyList<String>(), filterZones(all, "Paris"))
    }
}
