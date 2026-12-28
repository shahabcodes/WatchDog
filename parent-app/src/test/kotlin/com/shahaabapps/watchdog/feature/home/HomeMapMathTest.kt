package com.shahaabapps.watchdog.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
