package com.shahaabapps.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloseAppsTest {
    @Test
    fun appsAreClosedOnlyUntilTheChosenTime() {
        val settings = FocusSettings(closedUntilMillis = 1_000L)
        assertTrue(settings.closedAt(999L))
        assertFalse(settings.closedAt(1_000L))
        assertFalse(settings.closedAt(5_000L))
    }

    @Test
    fun nothingIsClosedUnlessAParentPressedIt() {
        assertFalse(FocusSettings().closedAt(0L))
        assertFalse(FocusSettings().closedAt(System.currentTimeMillis()))
    }
}
