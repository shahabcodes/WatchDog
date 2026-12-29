package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.DevicePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "Starting with the phone" on the Phone page. */
class BootRowTest {

    @Test
    fun `a phone that has not said shows no row`() {
        assertNull(bootRow(null))
        // An older Okiddo Kids, or a document stored before the field existed.
        assertNull(bootRow(DevicePermissions().startsOnBoot))
    }

    @Test
    fun `on is a plain row`() {
        assertEquals(BootRow(on = true, detail = ""), bootRow(true))
    }

    @Test
    fun `off says what it costs`() {
        assertEquals(
            BootRow(on = false, detail = "Off. After a restart, Okiddo Kids may not work until it is opened."),
            bootRow(false),
        )
    }

    @Test
    fun `it is not counted as a missing permission`() {
        val granted = DevicePermissions(
            locationAlways = true, adminActive = true, accessibility = true, usageAccess = true,
            notifications = true, batteryUnrestricted = true, fullScreenAlarm = true, storageAccess = true,
        )
        assertEquals(0, missingPermissionCount(granted.copy(startsOnBoot = false), showStorage = true, uninstallWanted = true))
        assertEquals(0, missingPermissionCount(granted, showStorage = true, uninstallWanted = true))
    }
}
