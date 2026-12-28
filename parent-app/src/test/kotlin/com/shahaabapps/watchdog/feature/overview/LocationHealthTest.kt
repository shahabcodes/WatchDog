package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.LocationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationHealthTest {

    private val now = 1_700_000_000_000L
    private val min = 60_000L

    /** Everything a healthy phone reports. */
    private val goodPerms = DevicePermissions(
        location = true,
        locationAlways = true,
        batteryUnrestricted = true,
    )

    @Test
    fun `online with a fresh fix and no report is healthy`() {
        val h = locationHealth(true, now, now - 5 * min, goodPerms, null, now)
        assertTrue(h.healthy)
        assertNull(h.exact)
        assertTrue(h.hints.isEmpty())
        assertFalse(h.needsAttention)
    }

    @Test
    fun `a recent publish reads as updating normally`() {
        val status = LocationStatus(state = "tracking", lastPublishMillis = now - 3 * min, updatedAtMillis = now - min)
        val h = locationHealth(true, now, now, goodPerms, status, now)
        assertTrue(h.healthy)
        assertEquals("Location is updating normally — last sent 3 min ago.", h.exact)
        assertFalse(h.needsAttention)
    }

    @Test
    fun `no permission is the exact cause`() {
        val status = LocationStatus(state = "no_permission", updatedAtMillis = now)
        val h = locationHealth(true, now, now, goodPerms, status, now)
        assertFalse(h.healthy)
        assertEquals("Okiddo Kids doesn't have location permission on the device, so it can't get a fix.", h.exact)
        assertTrue(h.needsAttention)
    }

    @Test
    fun `a stale report means the service stopped running`() {
        val status = LocationStatus(state = "tracking", updatedAtMillis = now - 2 * 60 * min)
        val h = locationHealth(true, now, now, goodPerms, status, now)
        assertTrue(h.exact!!.startsWith("Okiddo Kids' location service stopped running 2 hr ago"))
        assertTrue(h.needsAttention)
    }

    @Test
    fun `swiped away names when`() {
        val status = LocationStatus(state = "stopped_app_removed", updatedAtMillis = now - 10 * min)
        val h = locationHealth(true, now, now, goodPerms, status, now)
        assertEquals(
            "Okiddo Kids' location service was stopped 10 min ago because the app was swiped away from recent apps.",
            h.exact,
        )
    }

    @Test
    fun `mock locations are reported`() {
        val status = LocationStatus(state = "tracking", lastOutcome = "rejected_mock", updatedAtMillis = now)
        val h = locationHealth(true, now, now, goodPerms, status, now)
        assertTrue(h.exact!!.startsWith("Okiddo Kids is ignoring fake locations"))
    }

    @Test
    fun `offline with no report gives an offline hint`() {
        val h = locationHealth(false, now - 3 * 24 * 60 * min, 0L, goodPerms, null, now)
        assertFalse(h.healthy)
        assertNull(h.exact)
        assertEquals(listOf("Device looks offline — last seen 3 days ago. It may be off or without internet."), h.hints)
        assertTrue(h.needsAttention)
    }

    @Test
    fun `device state hints list what to fix`() {
        val perms = DevicePermissions(
            locationAlways = false,
            batteryUnrestricted = false,
            powerSaveMode = true,
            locationServicesOff = true,
            backgroundRestricted = true,
        )
        val h = locationHealth(true, now, now, perms, null, now)
        assertEquals(5, h.hints.size)
        assertEquals("Location (GPS) is turned off on the device.", h.hints.first())
        assertFalse(h.healthy)
        assertTrue(h.needsAttention)
    }

    @Test
    fun `online but an old fix and no report hints at it`() {
        val h = locationHealth(true, now, now - 45 * min, goodPerms, null, now)
        assertEquals(listOf("The phone is online, but location last updated 45 min ago."), h.hints)
        assertTrue(h.needsAttention)
    }

    @Test
    fun `not healthy without causes or hints does not need attention`() {
        // A report with nothing conclusive in it: neither healthy nor actionable.
        val status = LocationStatus(state = "tracking", updatedAtMillis = now)
        val h = locationHealth(true, now, now, goodPerms, status, now)
        assertFalse(h.healthy)
        assertNull(h.exact)
        assertFalse(h.needsAttention)
    }

    @Test
    fun `healthAgo labels`() {
        assertEquals("a while ago", healthAgo(0L, now))
        assertEquals("just now", healthAgo(now - 30_000L, now))
        assertEquals("1 min ago", healthAgo(now - min, now))
        assertEquals("59 min ago", healthAgo(now - 59 * min, now))
        assertEquals("1 hr ago", healthAgo(now - 60 * min, now))
        assertEquals("23 hr ago", healthAgo(now - (24 * 60 - 1) * min, now))
        assertEquals("1 day ago", healthAgo(now - 24 * 60 * min, now))
    }
}
