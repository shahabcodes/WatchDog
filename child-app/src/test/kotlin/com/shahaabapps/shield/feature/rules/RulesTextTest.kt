package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.ProtectionSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class RulesTextTest {

    @Test
    fun `clock reads in 12-hour time`() {
        assertEquals("12:00 AM", clock(0))
        assertEquals("7:05 AM", clock(7 * 60 + 5))
        assertEquals("12:30 PM", clock(12 * 60 + 30))
        assertEquals("9:00 PM", clock(21 * 60))
        assertEquals("12:00 AM", clock(1440))
    }

    @Test
    fun `days read as a group when they form one`() {
        assertEquals("Every day", daysLabel(setOf(1, 2, 3, 4, 5, 6, 7)))
        assertEquals("Weekdays", daysLabel(setOf(1, 2, 3, 4, 5)))
        assertEquals("Weekends", daysLabel(setOf(6, 7)))
        assertEquals("No days", daysLabel(emptySet()))
        assertEquals("Mon, Wed, Sun", daysLabel(setOf(7, 3, 1)))
    }

    @Test
    fun `place alerts say when the parent is told`() {
        assertEquals("Alerts off", placeDetail(false, GeofenceTrigger.ENTER))
        assertEquals("Your parent is told when you arrive", placeDetail(true, GeofenceTrigger.ENTER))
        assertEquals("Your parent is told when you leave", placeDetail(true, GeofenceTrigger.EXIT))
    }

    @Test
    fun `new apps choice follows the parent's setting`() {
        assertEquals(2, newAppsChoice(ProtectionSettings(blockNewApps = false, newAppsBlocked = true)))
        assertEquals(0, newAppsChoice(ProtectionSettings(blockNewApps = true, newAppsBlocked = true)))
        assertEquals(1, newAppsChoice(ProtectionSettings(blockNewApps = true, newAppsBlocked = false)))
    }

    @Test
    fun `a focus time that is off says so`() {
        assertEquals("Off", focusSubtitle(FocusWindow(enabled = false)) { it })
    }

    @Test
    fun `a focus time lists its hours, days and the apps left open by name`() {
        val w = FocusWindow(
            enabled = true,
            startMinute = 21 * 60,
            endMinute = 7 * 60,
            days = setOf(1, 2, 3, 4, 5),
            allowedPackages = setOf("com.b", "com.a"),
        )
        val names = mapOf("com.a" to "zoom", "com.b" to "Alarm")
        assertEquals(
            "9:00 PM – 7:00 AM · Weekdays\nApps pause, except Alarm, zoom",
            focusSubtitle(w) { names.getValue(it) },
        )
        assertEquals("9:00 PM – 7:00 AM · Weekdays\nApps pause", focusSubtitle(w.copy(allowedPackages = emptySet())) { it })
    }
}
