package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.watchdog.feature.travel.landmarkOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeroPlaceTest {

    @Test
    fun theHeroSaysWhatTheChildIsNear() {
        assertEquals("Near Lafayette Park", heroPlaceTitle("Lafayette Park"))
        assertEquals("Near 12 Ortega Avenue", heroPlaceTitle(" 12 Ortega Avenue "))
        assertEquals("Outside known areas", heroPlaceTitle(null))
        assertEquals("Outside known areas", heroPlaceTitle("  "))
    }

    @Test
    fun aLandmarkIsANameNotAPieceOfTheAddress() {
        val parts = listOf("Ortega Avenue", "12", "Sunset", "San Francisco", "California", "United States", "94122")
        assertEquals("Lafayette Park", landmarkOf("Lafayette Park", parts))
        // House numbers, plus codes and the street itself are not landmarks.
        assertNull(landmarkOf("12", parts))
        assertNull(landmarkOf("8QX9+2M", parts))
        assertNull(landmarkOf("ortega avenue", parts))
        assertNull(landmarkOf("San Francisco", parts))
        assertNull(landmarkOf("Unit 4", parts))
        assertNull(landmarkOf(null, parts))
        assertNull(landmarkOf("", parts))
    }
}
