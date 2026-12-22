package com.shahaabapps.watchdog.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class CoordinatesTest {

    @Test
    fun coordinatesShowFiveDecimals() {
        assertEquals("37.77493, -122.41942", coordinatesText(37.774929, -122.419416))
        assertEquals("0.00000, 0.00000", coordinatesText(0.0, 0.0))
        assertEquals("-33.86880, 151.20930", coordinatesText(-33.8688, 151.2093))
    }

    @Test
    fun theLinkUsesDotsWhateverThePhonesLanguage() {
        val before = Locale.getDefault()
        try {
            // German writes decimals with a comma, which would break the link.
            Locale.setDefault(Locale.GERMANY)
            assertEquals("37.77493, -122.41942", coordinatesText(37.774929, -122.419416))
            assertEquals(
                "https://www.google.com/maps/search/?api=1&query=37.77493,-122.41942",
                googleMapsUrl(37.774929, -122.419416),
            )
        } finally {
            Locale.setDefault(before)
        }
    }
}
