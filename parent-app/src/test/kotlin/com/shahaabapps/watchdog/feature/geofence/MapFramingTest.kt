package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapFramingTest {
    private val now = 1_700_000_000_000L

    @Test fun centerPrefersChildThenPlaceThenEvent() {
        assertEquals(1.0 to 1.0, initialMapCenter(1.0 to 1.0, 2.0 to 2.0, 3.0 to 3.0))
        assertEquals(2.0 to 2.0, initialMapCenter(null, 2.0 to 2.0, 3.0 to 3.0))
        assertEquals(3.0 to 3.0, initialMapCenter(null, null, 3.0 to 3.0))
    }

    @Test fun centerFallsBackToDoha() {
        assertEquals(25.2854 to 51.5310, initialMapCenter(null, null, null))
    }

    @Test fun fitPointsTakeTrailStopsThenChild() {
        val trail = listOf(TrailPoint(1.0, 2.0, 10), TrailPoint(3.0, 4.0, 20))
        val stops = listOf(TravelStopItem(
            stop = TravelStop(id = "s", latitude = 5.0, longitude = 6.0, arrivalMillis = 1, departureMillis = 2),
            placeName = null,
        ))
        assertEquals(listOf(1.0 to 2.0, 3.0 to 4.0, 5.0 to 6.0, 7.0 to 8.0), dayFitPoints(trail, stops, 7.0 to 8.0))
        assertEquals(listOf(1.0 to 2.0, 3.0 to 4.0), dayFitPoints(trail, emptyList(), null))
    }

    @Test fun fixAgeIsNullWhenUnknown() {
        assertNull(fixAgeMs(null, now))
        assertNull(fixAgeMs(0, now))
        assertEquals(90_000L, fixAgeMs(now - 90_000, now))
    }

    @Test fun staleAfterFiveMinutes() {
        assertFalse(isStaleFix(null))
        assertFalse(isStaleFix(STALE_FIX_MS))
        assertTrue(isStaleFix(STALE_FIX_MS + 1))
    }

    @Test fun pinInitial() {
        assertEquals("L", childInitialOf(" leo"))
        assertEquals("?", childInitialOf("   "))
        assertEquals("?", childInitialOf(null))
    }

    @Test fun pinsAtTheSameSpotStandSideBySide() {
        // Two children in one place: each moves half its room away from the middle, 8 px apart.
        val xs = spreadPins(listOf(PinSpot(100f, 50f, 30f), PinSpot(100f, 50f, 40f)), sameLine = 90f, gap = 8f)
        assertEquals(listOf(56f, 134f), xs)
    }

    @Test fun pinsWithRoomKeepTheirPlace() {
        val apart = listOf(PinSpot(100f, 50f, 30f), PinSpot(300f, 50f, 30f))
        assertEquals(listOf(100f, 300f), spreadPins(apart, sameLine = 90f, gap = 8f))
        // One above the other: their names don't meet, so neither moves.
        val stacked = listOf(PinSpot(100f, 50f, 30f), PinSpot(110f, 400f, 30f))
        assertEquals(listOf(100f, 110f), spreadPins(stacked, sameLine = 90f, gap = 8f))
    }

    @Test fun pinsKeepTheOrderGivenWhenSpread() {
        // The pin further right stays right, whatever order they were given in.
        val xs = spreadPins(listOf(PinSpot(120f, 0f, 30f), PinSpot(100f, 0f, 30f)), sameLine = 90f, gap = 10f)
        assertEquals(listOf(145f, 75f), xs)
    }

    @Test fun aChildIsMovingWhenTheirLatestPositionsLieApart() {
        val minute = 60_000L
        // 0.001 of a degree of latitude is about 111 m.
        val walking = listOf(TrailPoint(25.0, 51.0, now - 2 * minute), TrailPoint(25.001, 51.0, now - minute))
        assertTrue(isMoving(walking, now))
        // The order they are given in doesn't matter.
        assertTrue(isMoving(walking.reversed(), now))
        // One position alone, or none, says nothing.
        assertFalse(isMoving(walking.takeLast(1), now))
        assertFalse(isMoving(emptyList(), now))
    }

    @Test fun aChildWhoIsStillOrLastSeenLongAgoIsNotMoving() {
        val minute = 60_000L
        // About 22 m apart: the phone's position wandering, not a walk.
        val still = listOf(TrailPoint(25.0, 51.0, now - 2 * minute), TrailPoint(25.0002, 51.0, now - minute))
        assertFalse(isMoving(still, now))
        // They walked, but the latest position is older than three minutes: nobody knows what they do now.
        val old = listOf(TrailPoint(25.0, 51.0, now - 6 * minute), TrailPoint(25.001, 51.0, now - 4 * minute))
        assertFalse(isMoving(old, now))
        // They were far away ten minutes ago and have been at one spot since.
        val arrived = listOf(
            TrailPoint(25.01, 51.0, now - 10 * minute),
            TrailPoint(25.0, 51.0, now - 2 * minute),
            TrailPoint(25.0, 51.0, now - minute),
        )
        assertFalse(isMoving(arrived, now))
        // 111 m is not a move when the position is only sure to 200 m.
        val rough = listOf(TrailPoint(25.0, 51.0, now - 2 * minute), TrailPoint(25.001, 51.0, now - minute))
        assertFalse(isMoving(rough, now, accuracyMeters = 200f))
    }
}
