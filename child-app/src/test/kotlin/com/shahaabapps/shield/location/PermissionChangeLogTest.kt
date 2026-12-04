package com.shahaabapps.shield.location

import com.shahaabapps.core.model.DevicePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionChangeLogTest {

    private fun weaker(vararg changed: Pair<String, Boolean>) = PermissionChangeLog.isWeaker(mapOf(*changed))

    @Test
    fun `a protection turning off is a warning`() {
        assertTrue(weaker("accessibility" to false))
        assertTrue(weaker("admin" to false))
        assertTrue(weaker("locationServicesOn" to false))
        assertTrue(weaker("adbOff" to false))
    }

    @Test
    fun `a protection turning on is info`() {
        assertFalse(weaker("accessibility" to true))
        assertFalse(weaker("usageAccess" to true, "battery" to true))
    }

    @Test
    fun `battery saver going on or off is info`() {
        assertFalse(weaker("powerSave" to true))
        assertFalse(weaker("powerSave" to false))
    }

    @Test
    fun `background restriction turning on is a warning, turning off is info`() {
        assertTrue(weaker("backgroundRestricted" to true))
        assertFalse(weaker("backgroundRestricted" to false))
    }

    @Test
    fun `any weaker change among several is a warning`() {
        assertTrue(weaker("powerSave" to true, "location" to false, "accessibility" to true))
    }

    @Test
    fun `flags name location services by being on`() {
        val flags = PermissionChangeLog.flagsOf(DevicePermissions(locationServicesOff = true, powerSaveMode = true))
        assertEquals(false, flags["locationServicesOn"])
        assertEquals(true, flags["powerSave"])
        assertEquals(14, flags.size)
    }
}
