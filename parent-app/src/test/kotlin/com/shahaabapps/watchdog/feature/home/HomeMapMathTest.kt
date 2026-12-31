package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.TrailPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMapMathTest {
    private val home = MapPoint(25.2854, 51.5310)
    private val school = MapPoint(25.3200, 51.4900)

    @Test fun noPointsNoCamera() {
        assertNull(fitCamera(emptyList(), 800, 600))
    }

    @Test fun oneChildIsShownAtStreetLevel() {
        val camera = fitCamera(listOf(home), 800, 600)!!
        assertEquals(MAX_ZOOM, camera.zoom, 0.0)
        assertEquals(home.lat, camera.lat, 0.0002)
    }

    @Test fun everyChildFallsInsideTheInnerArea() {
        val w = 1080
        val h = 900
        val innerW = 700
        val innerH = 400
        val camera = fitCamera(listOf(home, school), innerW, innerH)!!
        for (point in listOf(home, school)) {
            val spot = spotOf(point, camera, w, h)
            assertTrue(spot.x in (w - innerW) / 2f - 40..(w + innerW) / 2f + 40)
            assertTrue(spot.y in (h - innerH) / 2f - 40..(h + innerH) / 2f + 40)
        }
    }

    @Test fun aFewMetresOfDriftKeepTheSamePicture() {
        val a = fitCamera(listOf(home, school), 700, 400)
        val b = fitCamera(listOf(home.copy(lat = home.lat + 0.00003), school), 700, 400)
        assertEquals(a, b)
    }

    @Test fun aCameraPutsAPlaceWhereThePageWantsIt() {
        val camera = cameraWith(home, 800f, 500f, 1080, 860)!!
        val spot = spotOf(home, camera, 1080, 860)
        assertEquals(800f, spot.x, 12f)
        assertEquals(500f, spot.y, 12f)
    }

    @Test fun northIsUpAndEastIsRight() {
        val camera = MapCamera(home.lat, home.lng, 14.0)
        val spot = spotOf(MapPoint(home.lat + 0.001, home.lng + 0.001), camera, 1000, 1000)
        assertTrue(spot.x > 500f)
        assertTrue(spot.y < 500f)
    }

    @Test fun childrenAtOnePlaceShareAPin() {
        val spots = listOf("leo" to PinSpot(100f, 100f), "emma" to PinSpot(110f, 104f), "omar" to PinSpot(400f, 300f))
        val pins = groupPins(spots, within = 60f)
        assertEquals(2, pins.size)
        assertEquals(listOf("leo", "emma"), pins[0].first)
        assertEquals(105f, pins[0].second.x, 0.01f)
        assertEquals(listOf("omar"), pins[1].first)
    }

    private val minute = 60_000L
    private val now = 1_700_000_000_000L

    private fun fix(point: MapPoint, at: Long, accuracy: Float = 10f) = ChildLocation(point.lat, point.lng, accuracy, at)

    @Test fun aPositionSeenIsKeptAtTheEnd() {
        val seen = withFix(withFix(emptyList(), fix(home, now - minute)), fix(school, now))
        assertEquals(listOf(now - minute, now), seen.map { it.timestampMillis })
        assertEquals(school.lat, seen.last().latitude, 0.0)
    }

    @Test fun theSamePositionReadAgainAddsNothing() {
        val seen = withFix(emptyList(), fix(home, now))
        assertSame(seen, withFix(seen, fix(home, now)))
        // No position, or one with no time, adds nothing either.
        assertSame(seen, withFix(seen, null))
        assertSame(seen, withFix(seen, fix(school, 0L)))
    }

    @Test fun onlyTheLastFewPositionsAreKept() {
        var seen = emptyList<TrailPoint>()
        repeat(SEEN_FIXES + 3) { i -> seen = withFix(seen, fix(home, now + i)) }
        assertEquals(SEEN_FIXES, seen.size)
        assertEquals(now + SEEN_FIXES + 2, seen.last().timestampMillis)
    }

    @Test fun aChildSeenInOnePlaceOnlyIsNotOnTheMove() {
        val seen = mapOf("phone" to withFix(emptyList(), fix(home, now)))
        assertEquals(emptySet<String>(), movingKeys(mapOf("leo" to ("phone" to fix(home, now))), seen, now))
        // Nothing seen at all says nothing.
        assertEquals(emptySet<String>(), movingKeys(mapOf("leo" to ("phone" to fix(home, now))), emptyMap(), now))
    }

    @Test fun aChildSeenInTwoPlacesAMinuteApartIsOnTheMove() {
        val seen = mapOf(
            "phone" to withFix(withFix(emptyList(), fix(home, now - minute)), fix(school, now)),
            "tablet" to withFix(withFix(emptyList(), fix(home, now - minute)), fix(home, now)),
        )
        val shown = mapOf("leo" to ("phone" to fix(school, now)), "emma" to ("tablet" to fix(home, now)))
        assertEquals(setOf("leo"), movingKeys(shown, seen, now))
    }

    @Test fun aChildWhoStoppedAWhileAgoIsNotOnTheMove() {
        val seen = mapOf("phone" to withFix(withFix(emptyList(), fix(home, now - minute)), fix(school, now)))
        val shown = mapOf("leo" to ("phone" to fix(school, now)))
        assertEquals(emptySet<String>(), movingKeys(shown, seen, now + 4 * minute))
    }

    @Test fun theOtherDeviceMovingDoesNotMoveTheChildShown() {
        // Leo is shown where his phone is; his tablet travelling in a bag says nothing of that pin.
        val seen = mapOf(
            "phone" to withFix(emptyList(), fix(home, now)),
            "tablet" to withFix(withFix(emptyList(), fix(home, now - minute)), fix(school, now)),
        )
        assertEquals(emptySet<String>(), movingKeys(mapOf("leo" to ("phone" to fix(home, now))), seen, now))
    }
}
