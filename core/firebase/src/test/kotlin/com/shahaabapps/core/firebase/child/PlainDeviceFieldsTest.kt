package com.shahaabapps.core.firebase.child

import com.shahaabapps.core.model.BatterySample
import com.shahaabapps.core.model.DeviceGuard
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.DevicePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainDeviceFieldsTest {

    @Test fun permissionsReadTheirFlagsAndDefaultToOff() {
        val p = PlainDeviceFields.permissions(mapOf("location" to true, "usageAccess" to true, "reportedAtMillis" to 5L))
        assertTrue(p.location)
        assertTrue(p.usageAccess)
        assertFalse(p.accessibility)
        assertFalse(p.notifications)
        assertEquals(5L, p.reportedAtMillis)
    }

    @Test fun aDocumentWithoutTheDeviceFactsReadsThemAsUnknown() {
        val p = PlainDeviceFields.permissions(mapOf("location" to true, "reportedAtMillis" to 5L))
        assertNull(p.startsOnBoot)
        assertNull(p.deviceKind)
        assertNull(p.lastUsedMillis)
    }

    @Test fun whenItWasLastUsedReadsAsANumberOrNotAtAll() {
        assertEquals(1_700L, PlainDeviceFields.permissions(mapOf("lastUsedMillis" to 1_700L)).lastUsedMillis)
        assertNull(PlainDeviceFields.permissions(mapOf("lastUsedMillis" to "today")).lastUsedMillis)
    }

    @Test fun theDeviceFactsReadWhatThePhoneSaid() {
        val on = PlainDeviceFields.permissions(mapOf("startsOnBoot" to true, "deviceKind" to "tablet"))
        assertEquals(true, on.startsOnBoot)
        assertEquals(DeviceKind.TABLET, on.deviceKind)
        val off = PlainDeviceFields.permissions(mapOf("startsOnBoot" to false, "deviceKind" to "phone"))
        assertEquals(false, off.startsOnBoot)
        assertEquals(DeviceKind.PHONE, off.deviceKind)
    }

    @Test fun deviceFactsOfTheWrongShapeAreUnknown() {
        val p = PlainDeviceFields.permissions(mapOf("startsOnBoot" to "yes", "deviceKind" to "watch"))
        assertNull(p.startsOnBoot)
        assertNull(p.deviceKind)
    }

    @Test fun guardFlagsLeaveTheDeviceFactsAlone() {
        val p = DevicePermissions(startsOnBoot = true, deviceKind = DeviceKind.TABLET)
        val merged = PlainDeviceFields.withGuardFlags(p, mapOf("admin" to false))
        assertEquals(true, merged.startsOnBoot)
        assertEquals(DeviceKind.TABLET, merged.deviceKind)
    }

    @Test fun batteryStatsReadFirestoreLongs() {
        val s = PlainDeviceFields.batteryStats(
            mapOf(
                "lastChargeStartMillis" to 10L,
                "lastChargeFromPercent" to 20L,
                "hourly" to listOf(mapOf("t" to 1L, "p" to 50L, "c" to 300L)),
                "tempHistory" to listOf(mapOf("t" to 2L, "c" to 310L)),
            ),
        )
        assertEquals(10L, s.lastChargeStartMillis)
        assertEquals(20, s.lastChargeFromPercent)
        assertEquals(0, s.lastChargeToPercent)
        assertEquals(listOf(BatterySample(1L, 50, 300)), s.hourly)
        assertEquals(listOf(BatterySample(atMillis = 2L, tempTenthsC = 310)), s.temperatureHistory)
    }

    @Test fun guardFlagsOverrideOnlyWhatTheGuardSays() {
        val p = DevicePermissions(adminActive = true)
        val merged = PlainDeviceFields.withGuardFlags(p, mapOf("admin" to false, "gpsGenuine" to false))
        assertFalse(merged.adminActive)
        assertFalse(merged.gpsGenuine)
        assertEquals(p.clockOk, merged.clockOk)
    }

    @Test fun missingGuardFlagsCountAsOn() {
        assertEquals(DeviceGuard(), PlainDeviceFields.guard(emptyMap<String, Any>()))
        val g = PlainDeviceFields.guard(mapOf("admin" to false, "tz" to "Europe/London"))
        assertFalse(g.admin)
        assertTrue(g.accessibility)
        assertEquals("Europe/London", g.phoneZone)
    }
}
