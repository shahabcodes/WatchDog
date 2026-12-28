package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.BatterySample
import com.shahaabapps.core.model.DevicePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class DashboardLogicTest {

    private val now = 1_700_000_000_000L
    private val min = 60_000L

    /** Every permission on the Phone screen granted. */
    private val allGranted = DevicePermissions(
        location = true,
        locationAlways = true,
        accessibility = true,
        usageAccess = true,
        adminActive = true,
        notifications = true,
        batteryUnrestricted = true,
        fullScreenAlarm = true,
        storageAccess = true,
    )

    // --- missingProtections

    @Test
    fun `nothing missing when every protection is on`() {
        assertEquals(emptyList<String>(), missingProtections(allGranted, uninstallWanted = true))
    }

    @Test
    fun `uninstall protection counts only when wanted`() {
        val noAdmin = allGranted.copy(adminActive = false)
        assertEquals(emptyList<String>(), missingProtections(noAdmin, uninstallWanted = false))
        assertEquals(
            listOf("Uninstall protection is off, so Okiddo Kids can be removed."),
            missingProtections(noAdmin, uninstallWanted = true),
        )
    }

    @Test
    fun `missing protections are listed worst first`() {
        val perms = allGranted.copy(
            adminActive = false,
            accessibility = false,
            usageAccess = false,
            clockOk = false,
            gpsGenuine = false,
            adbOff = false,
        )
        assertEquals(
            listOf(
                "Uninstall protection is off, so Okiddo Kids can be removed.",
                "App blocking (accessibility) is off.",
                "Screen-time tracking (usage access) is off.",
                "The date or time was changed by hand.",
                "A fake-location app is being used.",
                "USB debugging is on, so a computer can switch Okiddo Kids' protections off.",
            ),
            missingProtections(perms, uninstallWanted = true),
        )
    }

    // --- missingPermissionCount

    @Test
    fun `no permissions missing when all are granted`() {
        assertEquals(0, missingPermissionCount(allGranted, showStorage = true, uninstallWanted = true))
    }

    @Test
    fun `nothing granted counts every row shown`() {
        val none = DevicePermissions()
        assertEquals(8, missingPermissionCount(none, showStorage = true, uninstallWanted = true))
        // Storage only counts with install control on; admin only when uninstall protection is wanted.
        assertEquals(7, missingPermissionCount(none, showStorage = false, uninstallWanted = true))
        assertEquals(6, missingPermissionCount(none, showStorage = false, uninstallWanted = false))
    }

    @Test
    fun `while-in-use location still counts as missing`() {
        val perms = allGranted.copy(locationAlways = false)
        assertEquals(1, missingPermissionCount(perms, showStorage = true, uninstallWanted = true))
    }

    // --- labels

    @Test
    fun `relativeTime labels`() {
        assertEquals("just now", relativeTime(0L, now))
        assertEquals("just now", relativeTime(now - 59_000L, now))
        assertEquals("1 min ago", relativeTime(now - min, now))
        assertEquals("59 min ago", relativeTime(now - 59 * min, now))
        assertEquals("2 h ago", relativeTime(now - 150 * min, now))
        assertEquals("1 d ago", relativeTime(now - 1440 * min, now))
        assertEquals("3 d ago", relativeTime(now - 3 * 1440 * min, now))
    }

    @Test
    fun `formatDuration labels`() {
        assertEquals("0m", formatDuration(0))
        assertEquals("45m", formatDuration(45))
        assertEquals("1h", formatDuration(60))
        assertEquals("2h 5m", formatDuration(125))
    }

    @Test
    fun `phoneOf names the child's phone`() {
        assertEquals("Emma's phone", phoneOf("Emma"))
        assertEquals("Emma's phone", phoneOf("  Emma "))
        assertEquals("your child's phone", phoneOf(""))
        assertEquals("your child's phone", phoneOf("   "))
    }

    @Test
    fun `tempLabel shows one decimal`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("25.3°C", tempLabel(253))
            assertEquals("40.0°C", tempLabel(400))
        } finally {
            Locale.setDefault(saved)
        }
    }

    // --- batteryInsights

    private val clock = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    private val hour = 60 * min

    private fun series(vararg percents: Int) =
        percents.mapIndexed { i, p -> BatterySample(atMillis = i * hour, percent = p) }

    @Test
    fun `too few readings give no insights`() {
        assertTrue(batteryInsights(series(50), clock).isEmpty())
    }

    @Test
    fun `a charge run and the heaviest drain`() {
        val insights = batteryInsights(series(50, 45, 60, 70, 70, 55), clock)
        assertEquals(
            listOf(
                BatteryInsight(true, "On charge 01:00–04:00 · 45% → 70%"),
                BatteryInsight(false, "Heaviest use 04:00–05:00 · −15%"),
            ),
            insights,
        )
    }

    @Test
    fun `small rises and drops are not insights`() {
        assertTrue(batteryInsights(series(50, 55, 52, 48, 50), clock).isEmpty())
    }
}
