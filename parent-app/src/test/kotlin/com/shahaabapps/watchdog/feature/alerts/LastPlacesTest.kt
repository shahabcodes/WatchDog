package com.shahaabapps.watchdog.feature.alerts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastPlacesTest {

    private val now = 1_700_000_000_000L
    private val minute = 60_000L

    @Test
    fun aSavedPlaceComesBeforeTheStreet() {
        assertEquals(SeenAt(saved = true, name = "School"), seenAt("School", "Al Sadd St", now - minute, now))
        assertEquals(SeenAt(saved = false, name = "Al Sadd St"), seenAt(null, "Al Sadd St", now - minute, now))
        assertEquals(SeenAt(saved = false, name = "Al Sadd St"), seenAt("  ", " Al Sadd St ", now - minute, now))
    }

    @Test
    fun nothingKnownSaysNothing() {
        assertNull(seenAt(null, null, now - minute, now))
        assertNull(seenAt("", " ", now - minute, now))
    }

    @Test
    fun anOldPositionSaysNothingOfWhereTheyAreNow() {
        assertNull(seenAt("School", "Al Sadd St", now - SEEN_FRESH_MS - 1, now))
        assertEquals(SeenAt(saved = true, name = "School"), seenAt("School", null, now - SEEN_FRESH_MS, now))
        // The two phones' clocks differ a little: a position stamped just after the call still counts.
        assertEquals(SeenAt(saved = true, name = "School"), seenAt("School", null, now + minute, now))
        assertNull(seenAt("School", null, now + SEEN_FRESH_MS + 1, now))
        // A position with no time is not known to be from now.
        assertNull(seenAt("School", null, 0L, now))
    }

    @Test
    fun whatHomeLastReadOfADeviceIsReadBack() {
        LastPlaces.clear()
        assertNull(LastPlaces.at("phone", now))
        LastPlaces.remember("phone", null, "Corniche", now - minute)
        assertEquals(SeenAt(saved = false, name = "Corniche"), LastPlaces.at("phone", now))
        assertNull(LastPlaces.at("other", now))
        LastPlaces.clear()
        assertNull(LastPlaces.at("phone", now))
    }
}
