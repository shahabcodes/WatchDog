package com.shahaabapps.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoAndPairingTest {

    // ---- GeoMath ----

    @Test fun distanceOfOneDegreeOfLatitude() {
        assertEquals(111_195.0, GeoMath.distanceMeters(0.0, 0.0, 1.0, 0.0), 1.0)
        assertEquals(0.0, GeoMath.distanceMeters(25.2, 55.3, 25.2, 55.3), 1e-9)
    }

    @Test fun distanceIsSymmetric() {
        val a = GeoMath.distanceMeters(51.5, -0.12, 48.85, 2.35)
        val b = GeoMath.distanceMeters(48.85, 2.35, 51.5, -0.12)
        assertEquals(a, b, 1e-6)
        assertEquals(343_000.0, a, 3_000.0)
    }

    private val square = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 1.0), GeoPoint(1.0, 1.0), GeoPoint(1.0, 0.0))

    @Test fun pointInPolygon() {
        assertTrue(GeoMath.containsPoint(square, 0.5, 0.5))
        assertFalse(GeoMath.containsPoint(square, 1.5, 0.5))
        assertFalse(GeoMath.containsPoint(square, 0.5, -0.1))
        assertFalse(GeoMath.containsPoint(square.take(2), 0.0, 0.5))
    }

    @Test fun boundingCircleCoversThePoints() {
        val (lat, lon, r) = GeoMath.boundingCircle(square)
        assertEquals(0.5, lat, 1e-9)
        assertEquals(0.5, lon, 1e-9)
        square.forEach { assertTrue(GeoMath.distanceMeters(lat, lon, it.latitude, it.longitude) <= r) }
    }

    @Test fun boundingCircleEdgeCases() {
        assertEquals(Triple(0.0, 0.0, 150f), GeoMath.boundingCircle(emptyList()))
        assertEquals(50f, GeoMath.boundingCircle(listOf(GeoPoint(10.0, 10.0))).third)
    }

    // ---- PairingCodec ----

    @Test fun pairingRoundTrip() {
        val withKey = PairingData("child", "1234", "KEY")
        assertEquals(withKey, PairingCodec.decode(PairingCodec.encode(withKey)))
        val noKey = PairingData("child", "1234")
        assertEquals(noKey, PairingCodec.decode(PairingCodec.encode(noKey)))
    }

    @Test fun pairingRejectsBadCodes() {
        assertNull(PairingCodec.decode(null))
        assertNull(PairingCodec.decode(" "))
        assertNull(PairingCodec.decode("not json"))
        assertNull(PairingCodec.decode("""{"c":"child"}"""))
        assertNull(PairingCodec.decode("""{"k":"1234"}"""))
        assertEquals(PairingData("c", "k", null), PairingCodec.decode("""{"c":"c","k":"k","p":""}"""))
    }
}
