package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.TrackingMode
import org.junit.Assert.assertEquals
import org.junit.Test

class OverviewTextTest {

    @Test
    fun addedLocksTitle_singularAndPlural() {
        assertEquals("1 restriction added in Okiddo Kids", addedLocksTitle(1))
        assertEquals("3 restrictions added in Okiddo Kids", addedLocksTitle(3))
    }

    @Test
    fun addedLocksSubtitle_listsTwoThenMore() {
        assertEquals("Block YouTube. Only you can remove it.", addedLocksSubtitle(listOf("Block YouTube")))
        assertEquals("A, B. Only you can remove them.", addedLocksSubtitle(listOf("A", "B")))
        assertEquals("A, B and more. Only you can remove them.", addedLocksSubtitle(listOf("A", "B", "C")))
    }

    @Test
    fun phoneDetailsSummary_batteryTrackingAndPermissions() {
        assertEquals(
            "80% battery, charging · Balanced tracking · permissions OK",
            phoneDetailsSummary(80, charging = true, trackingMode = TrackingMode.ADAPTIVE, missingPerms = 0),
        )
        assertEquals(
            "40% battery · Saver tracking · 1 permission missing",
            phoneDetailsSummary(40, charging = false, trackingMode = TrackingMode.SAVER, missingPerms = 1),
        )
    }

    @Test
    fun phoneDetailsSummary_unknownBatteryIsLeftOut() {
        assertEquals(
            "High tracking · 2 permissions missing",
            phoneDetailsSummary(0, charging = false, trackingMode = TrackingMode.HIGH, missingPerms = 2),
        )
    }
}
