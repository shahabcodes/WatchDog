package com.shahaabapps.watchdog.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapStyleTest {

    @Test
    fun nightRunsFromSixPmToSixAm() {
        assertTrue(isNightHour(0))
        assertTrue(isNightHour(5))
        assertFalse(isNightHour(6))
        assertFalse(isNightHour(17))
        assertTrue(isNightHour(18))
        assertTrue(isNightHour(23))
    }

    @Test
    fun autoGoesDarkAtNight() {
        assertEquals(OPENFREEMAP_DARK_STYLE, MapStyle.AUTO.resolvedStyleUrl(appDark = false, night = true))
        assertEquals(OPENFREEMAP_STYLE, MapStyle.AUTO.resolvedStyleUrl(appDark = false, night = false))
    }

    @Test
    fun fixedStylesIgnoreTheTime() {
        listOf(true, false).forEach { night ->
            assertEquals(OPENFREEMAP_STYLE, MapStyle.THREE_D.resolvedStyleUrl(false, night))
            assertEquals(OPENFREEMAP_STYLE, MapStyle.LIBERTY.resolvedStyleUrl(false, night))
            assertEquals(OPENFREEMAP_DARK_STYLE, MapStyle.DARK.resolvedStyleUrl(false, night))
            assertEquals("https://tiles.openfreemap.org/styles/bright", MapStyle.BRIGHT.resolvedStyleUrl(false, night))
        }
    }

    @Test
    fun everyStyleIsDarkWhileTheAppIsDark() {
        MapStyle.entries.forEach { style ->
            listOf(true, false).forEach { night ->
                assertEquals(OPENFREEMAP_DARK_STYLE, style.resolvedStyleUrl(appDark = true, night = night))
            }
        }
        // The tilt is the style's own, dark or not.
        assertEquals(MAP_TILT_DEGREES, MapStyle.THREE_D.tiltDegrees, 0.0)
    }

    @Test
    fun cacheTokenChangesWhenTheMapGoesDark() {
        assertEquals("AUTO-dark", MapStyle.AUTO.cacheToken(appDark = false, night = true))
        assertEquals("AUTO", MapStyle.AUTO.cacheToken(appDark = false, night = false))
        assertEquals("POSITRON", MapStyle.POSITRON.cacheToken(appDark = false, night = true))
        assertEquals("POSITRON-dark", MapStyle.POSITRON.cacheToken(appDark = true, night = false))
    }

    @Test
    fun onlyThreeDIsTilted() {
        assertEquals(MAP_TILT_DEGREES, MapStyle.THREE_D.tiltDegrees, 0.0)
        MapStyle.entries.filter { it != MapStyle.THREE_D }.forEach { assertEquals(0.0, it.tiltDegrees, 0.0) }
    }

    @Test
    fun fromFallsBackToTheDefault() {
        assertEquals(MapStyle.DARK, MapStyle.from("DARK"))
        assertEquals(MapStyle.THREE_D, MapStyle.from(null))
        assertEquals(MapStyle.THREE_D, MapStyle.from("dark"))
        assertEquals(MapStyle.DEFAULT, MapStyle.from("NOT_A_STYLE"))
    }

    @Test
    fun distanceOfOneDegreeAtTheEquator() {
        assertEquals(0.0, distanceMeters(51.5, -0.12, 51.5, -0.12), 1e-6)
        assertEquals(111_195.0, distanceMeters(0.0, 0.0, 0.0, 1.0), 1.0)
        assertEquals(111_195.0, distanceMeters(0.0, 0.0, 1.0, 0.0), 1.0)
    }

    @Test
    fun snapshotSpanCoversTheWorldAtZoomZero() {
        val (dLat, dLng) = snapshotHalfSpanDegrees(lat = 0.0, zoom = 0.0, widthPx = 256, heightPx = 256)
        assertEquals(180.0, dLat, 0.01)
        assertEquals(180.0, dLng, 0.01)
    }

    @Test
    fun snapshotSpanHalvesPerZoomLevelAndWidensTowardThePoles() {
        val (lat10, _) = snapshotHalfSpanDegrees(lat = 0.0, zoom = 10.0, widthPx = 400, heightPx = 200)
        val (lat11, _) = snapshotHalfSpanDegrees(lat = 0.0, zoom = 11.0, widthPx = 400, heightPx = 200)
        assertEquals(lat10 / 2, lat11, 1e-9)
        val (dLat, dLng) = snapshotHalfSpanDegrees(lat = 60.0, zoom = 12.0, widthPx = 300, heightPx = 300)
        assertEquals(2.0, dLng / dLat, 1e-6)
    }
}
