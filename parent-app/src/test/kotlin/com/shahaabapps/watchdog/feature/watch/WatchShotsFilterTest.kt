package com.shahaabapps.watchdog.feature.watch

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchShotsFilterTest {

    @Test
    fun showAppFilter_needsTwoAppsOrAPickedOne() {
        assertFalse(showAppFilter(appCount = 0, appSelected = false))
        assertFalse(showAppFilter(appCount = 1, appSelected = false))
        assertTrue(showAppFilter(appCount = 2, appSelected = false))
        // A picked app keeps its chip, so the filter can be cleared.
        assertTrue(showAppFilter(appCount = 1, appSelected = true))
        assertFalse(showAppFilter(appCount = 0, appSelected = true))
    }
}
