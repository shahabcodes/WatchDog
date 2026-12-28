package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.BatterySample
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.LocationStatus
import com.shahaabapps.watchdog.feature.screenshot.shotCaption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale

class DashboardFixesTest {

    private val min = 60_000L

    @Test
    fun `weekly average counts every day shown`() {
        val start = LocalDate.of(2026, 12, 1)
        val days = (0 until 7).map { DayUsage(start.plusDays(it.toLong()), if (it >= 5) 960 else 0, it == 6) }
        assertEquals(1920 / 7, weeklyAverage(days))
        assertEquals(0, weeklyAverage(emptyList()))
    }

    @Test
    fun `protection gaps keep their order and request keys`() {
        val perms = DevicePermissions(adminActive = false, accessibility = true, usageAccess = true, adbOff = false)
        val gaps = protectionGaps(perms, uninstallWanted = true)
        assertEquals(listOf(ProtectionGap.UNINSTALL, ProtectionGap.USB_DEBUGGING), gaps)
        assertEquals("admin", gaps.first().requestKey)
        assertEquals(null, gaps.last().requestKey)
    }

    @Test
    fun `stale precise location mentions a newer map location`() {
        val now = 1_700_000_000_000L
        val status = LocationStatus(state = "tracking", lastFixMillis = now - 50 * min, updatedAtMillis = now)
        val h = locationHealth(true, now, now - 15 * min, null, status, now)
        assertEquals(
            "Okiddo Kids is running, but the phone's last precise location was 50 min ago; the map shows a rougher network " +
                "location from 15 min ago. Location (GPS) may be off, or the signal blocked.",
            h.exact,
        )
    }

    @Test
    fun `phone screen leaves permission rows to the permissions card`() {
        val now = 1_700_000_000_000L
        val perms = DevicePermissions(locationAlways = false, batteryUnrestricted = false)
        assertEquals(2, locationHealth(true, now, now, perms, null, now).hints.size)
        assertTrue(locationHealth(true, now, now, perms, null, now, skipPermissionRows = true).hints.isEmpty())
    }

    @Test
    fun `battery readings list highest, lowest and a few spread readings`() {
        val series = listOf(80, 70, 60, 50, 40, 30, 20, 90, 85, 75).mapIndexed { i, p -> BatterySample(i * 3_600_000L, p) }
        val rows = batteryReadings(series)
        assertEquals("Highest" to series[7], rows[0])
        assertEquals("Lowest" to series[6], rows[1])
        assertTrue(rows.size <= 6)
        assertEquals(series.last(), rows.last().second)
    }

    @Test
    fun `screenshot captions say the day and time`() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 7, 18, 0, 0) }.timeInMillis
        val today = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 7, 15, 20, 0) }.timeInMillis
        val sat = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 5, 15, 20, 0) }.timeInMillis
        val old = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 12, 9, 5, 0) }.timeInMillis
        assertEquals("Today 3:20 PM", shotCaption(today, now, Locale.US))
        assertEquals("Sat 3:20 PM", shotCaption(sat, now, Locale.US))
        assertEquals("12 Nov 9:05 AM", shotCaption(old, now, Locale.US))
    }
}
