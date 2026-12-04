package com.shahaabapps.watchdog.feature.geofence

import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackTest {

    private val min = 60_000L

    private fun p(lat: Double, lng: Double, t: Long) = TrailPoint(lat, lng, t)

    private fun stop(id: String, arrive: Long, leave: Long, place: String? = null, current: Boolean = false) =
        TravelStopItem(
            stop = TravelStop(id = id, latitude = 1.0, longitude = 2.0, arrivalMillis = arrive, departureMillis = leave),
            placeName = place,
            current = current,
        )

    @Test
    fun `a trail breaks into segments only at long gaps`() {
        val trail = listOf(p(0.0, 0.0, 0), p(0.0, 0.1, 5 * min), p(0.0, 0.2, 10 * min + 1), p(0.0, 0.3, 12 * min))
        val segments = splitTrailSegments(trail)
        assertEquals(listOf(trail.take(2), trail.drop(2)), segments)
        assertEquals(emptyList<List<TrailPoint>>(), splitTrailSegments(emptyList()))
        assertEquals(listOf(trail.take(1)), splitTrailSegments(trail.take(1)))
    }

    @Test
    fun `the dot is interpolated along the trail and held at its ends`() {
        val trail = listOf(p(0.0, 0.0, 1_000), p(10.0, 20.0, 2_000))
        assertNull(positionAt(emptyList(), 5))
        assertEquals(0.0 to 0.0, positionAt(trail, 0))
        assertEquals(10.0 to 20.0, positionAt(trail, 9_999))
        assertEquals(5.0 to 10.0, positionAt(trail, 1_500))
        assertEquals(2.5 to 5.0, positionAt(trail, 1_250))
    }

    @Test
    fun `distance and centre come from the trail's points`() {
        assertEquals(0.0, trailDistanceKm(emptyList()), 0.0)
        // One degree of latitude is about 111 km.
        val km = trailDistanceKm(listOf(p(0.0, 0.0, 0), p(0.5, 0.0, 1), p(1.0, 0.0, 2)))
        assertEquals(111.2, km, 0.5)
        assertNull(trailCenter(emptyList()))
        assertEquals(1.0 to 3.0, trailCenter(listOf(p(0.0, 2.0, 0), p(2.0, 4.0, 1))))
    }

    @Test
    fun `stops are numbered by arrival, leaving out where they are now`() {
        val stops = listOf(
            stop("now", 900, 900, current = true),
            stop("b", 500, 600),
            stop("a", 100, 200),
        )
        assertEquals(mapOf("a" to 1, "b" to 2), numberStops(stops))
    }

    @Test
    fun `stop ticks sit where each stop falls in the day, and stepping moves between them`() {
        val stops = listOf(stop("b", 750, 800), stop("a", 250, 300), stop("now", 900, 900, current = true))
        val fractions = stopTimelineFractions(stops, startMs = 0, rangeMs = 1_000)
        assertEquals(listOf(0.25f, 0.75f), fractions)
        assertEquals(emptyList<Float>(), stopTimelineFractions(stops, startMs = 0, rangeMs = 0))
        assertEquals(listOf(0f), stopTimelineFractions(listOf(stop("x", -50, 0)), startMs = 0, rangeMs = 100))

        assertEquals(0.25f, previousStopFraction(fractions, 0.5f))
        assertEquals(0.25f, previousStopFraction(fractions, 0.75f))
        assertEquals(0f, previousStopFraction(fractions, 0.25f))
        assertEquals(0.75f, nextStopFraction(fractions, 0.5f))
        assertEquals(0.75f, nextStopFraction(fractions, 0.25f))
        assertEquals(1f, nextStopFraction(fractions, 0.75f))
    }

    @Test
    fun `playback time follows the progress through the day`() {
        assertEquals(1_000L, playbackTime(1_000, 0f, 600))
        assertEquals(1_300L, playbackTime(1_000, 0.5f, 600))
        assertEquals(1_600L, playbackTime(1_000, 1f, 600))
    }

    @Test
    fun `near names the place being visited, else one arrived at within ten minutes`() {
        val stops = listOf(
            stop("home", 0, 30 * min, place = "Home"),
            stop("cafe", 60 * min, 70 * min),
            stop("school", 120 * min, 180 * min, place = "School"),
            stop("now", 200 * min, 200 * min, place = "Park", current = true),
        )
        assertEquals("Home", nearPlaceName(stops, 10 * min))
        assertEquals("School", nearPlaceName(stops, 150 * min))
        // Between stops, close to School's arrival.
        assertEquals("School", nearPlaceName(stops, 112 * min))
        // Visiting a stop that isn't a saved place: the nearest saved arrival, if close.
        assertNull(nearPlaceName(stops, 65 * min))
        // The live "now" row never counts.
        assertNull(nearPlaceName(stops, 200 * min))
    }

    @Test
    fun `playback takes about a hundredth of the day, within a watchable range`() {
        // A short errand is stretched to 12 s; a long day capped at 4 min.
        assertEquals(12_000, playbackDurationMs(rangeMs = 10 * min, remaining = 1f, speed = 1f))
        assertEquals(240_000, playbackDurationMs(rangeMs = 24 * 60 * min, remaining = 1f, speed = 1f))
        // A one-hour window plays in 36 s; faster speeds and less left take less.
        assertEquals(36_000, playbackDurationMs(rangeMs = 60 * min, remaining = 1f, speed = 1f))
        assertEquals(9_000, playbackDurationMs(rangeMs = 60 * min, remaining = 0.5f, speed = 2f))
        assertEquals(1, playbackDurationMs(rangeMs = 60 * min, remaining = 0f, speed = 4f))
    }
}
