package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.shield.enforcement.GrantPass.PageCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GrantPassTest {

    private val missing = DevicePermissions()
    private val granted = DevicePermissions(
        storageAccess = true,
        notifications = true,
        batteryUnrestricted = true,
        fullScreenAlarm = true,
        usageAccess = true,
        locationAlways = true,
    )

    private fun check(perm: String, text: String, perms: DevicePermissions? = missing) =
        GrantPass.pageCheck(perm, text) { perms }

    @Test
    fun `the grant page stays open while the permission is missing`() {
        assertEquals(PageCheck.ALLOW, check("notifications", "Okiddo Kids Notifications"))
        assertEquals(PageCheck.ALLOW, check("battery", "Okiddo Kids  Background usage"))
        assertEquals(PageCheck.ALLOW, check("fullScreenAlarm", "Full screen notifications"))
        assertEquals(PageCheck.ALLOW, check("usageAccess", "Usage access  Okiddo Kids"))
        assertEquals(PageCheck.ALLOW, check("location", "Location permission  Allow all the time"))
    }

    @Test
    fun `once granted the pass ends`() {
        listOf(
            "notifications" to "Notifications",
            "battery" to "Battery",
            "fullScreenAlarm" to "Full-screen alerts",
            "usageAccess" to "Usage access",
            "location" to "Allow all the time",
        ).forEach { (perm, text) -> assertEquals(perm, PageCheck.GRANTED, check(perm, text, granted)) }
    }

    @Test
    fun `app info and switch-off pages stay locked`() {
        assertEquals(PageCheck.DENY, check("location", "Location  Force stop  Uninstall"))
        assertEquals(PageCheck.DENY, check("notifications", "Notifications  Clear data"))
        assertEquals(PageCheck.DENY, check("battery", "Battery  Clear storage"))
        assertEquals(PageCheck.DENY, check("usageAccess", "Usage  Deactivate"))
    }

    @Test
    fun `another permission's page stays locked`() {
        assertEquals(PageCheck.DENY, check("battery", "Notifications  Okiddo Kids"))
        assertEquals(PageCheck.DENY, check("location", "Location  Allow only while using the app"))
    }

    @Test
    fun `an unknown permission never passes`() {
        assertEquals(PageCheck.DENY, check("camera", "Camera  Allow"))
        // File access is no longer asked for, so its page gets no pass.
        assertEquals(PageCheck.DENY, check("storage", "All files access  Okiddo Kids  Allow access to manage all files"))
    }

    @Test
    fun `unreadable permissions keep the lock`() {
        assertEquals(PageCheck.DENY, check("notifications", "Notifications", perms = null))
    }

    @Test
    fun `permissions are only read for a matching page`() {
        var read = false
        GrantPass.pageCheck("battery", "Notifications") { read = true; missing }
        assertFalse(read)
    }
}
