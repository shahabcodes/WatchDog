package com.shahaabapps.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Small model rules: reasons, install guard, tracking, protection and rule flags. */
class PolicyModelsTest {

    @Test fun blockAttemptReasonByName() {
        BlockAttemptReason.entries.forEach { assertEquals(it, BlockAttemptReason.of(it.name)) }
        assertEquals(BlockAttemptReason.BLOCKED, BlockAttemptReason.of("SOMETHING_NEW"))
        assertEquals(BlockAttemptReason.BLOCKED, BlockAttemptReason.of(null))
        assertEquals(BlockAttemptReason.BLOCKED, BlockAttemptReason.of("limit"))
    }

    @Test fun disabledGuardBlocksNothing() {
        assertFalse(InstallGuard(enabled = false, packages = listOf("a")).blocks("a"))
        assertFalse(InstallGuard(enabled = false, allowlist = true).blocks("a"))
    }

    @Test fun blocklistBlocksListedOnly() {
        val guard = InstallGuard(enabled = true, allowlist = false, packages = listOf("a"))
        assertTrue(guard.blocks("a"))
        assertFalse(guard.blocks("b"))
        assertFalse(InstallGuard(enabled = true).blocks("a"))
    }

    @Test fun allowlistBlocksEverythingElse() {
        val guard = InstallGuard(enabled = true, allowlist = true, packages = listOf("a"))
        assertFalse(guard.blocks("a"))
        assertTrue(guard.blocks("b"))
        assertTrue(InstallGuard(enabled = true, allowlist = true).blocks("a"))
    }

    @Test fun trackingModeByName() {
        assertEquals(TrackingMode.ADAPTIVE, TrackingMode.DEFAULT)
        TrackingMode.entries.forEach { assertEquals(it, TrackingMode.from(it.name)) }
        assertEquals(TrackingMode.DEFAULT, TrackingMode.from(null))
        assertEquals(TrackingMode.DEFAULT, TrackingMode.from("high"))
    }

    @Test fun multiWindowBlockByWire() {
        MultiWindowBlock.entries.forEach { assertEquals(it, MultiWindowBlock.from(it.wire)) }
        assertEquals(MultiWindowBlock.OFF, MultiWindowBlock.from("ALWAYS"))
        assertEquals(MultiWindowBlock.OFF, MultiWindowBlock.from(null))
    }

    @Test fun pinFlags() {
        assertFalse(ProtectionSettings().hasPin)
        assertFalse(ProtectionSettings().needsPinMigration)
        assertTrue(ProtectionSettings(pinSet = true).hasPin)
        assertFalse(ProtectionSettings(pinSet = true).needsPinMigration)
        assertTrue(ProtectionSettings(pinHash = "h").hasPin)
        assertTrue(ProtectionSettings(pinHash = "h").needsPinMigration)
        assertTrue(ProtectionSettings(legacyPin = "1").hasPin)
        assertTrue(ProtectionSettings(legacyPin = "1").needsPinMigration)
    }

    @Test fun watchedOnlyWhenNotBlocked() {
        assertFalse(AppRule().watched)
        assertTrue(AppRule(watchEverySeconds = 60).watched)
        assertFalse(AppRule(watchEverySeconds = 60, blocked = true).watched)
    }

    @Test fun childAccountGrouping() {
        val alone = ChildAccount(childId = "phone")
        assertFalse(alone.isLinked)
        assertEquals("phone", alone.kidKey)
        val grouped = ChildAccount(childId = "phone", linkedParents = listOf("p"), kid = KidLink(id = "kid"))
        assertTrue(grouped.isLinked)
        assertEquals("kid", grouped.kidKey)
    }

    @Test fun travelStopDuration() {
        assertEquals(5L, TravelStop(arrivalMillis = 0, departureMillis = 5 * 60_000L + 59_999).durationMinutes)
        assertEquals(0L, TravelStop(arrivalMillis = 10_000, departureMillis = 0).durationMinutes)
    }
}
