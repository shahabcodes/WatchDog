package com.shahaabapps.watchdog.feature.childphoto

import org.junit.Assert.assertEquals
import org.junit.Test

class ChildPhotoCropTest {
    @Test
    fun `a wide picture is cropped to its middle`() {
        assertEquals(Triple(100, 0, 200), centreSquare(400, 200))
    }

    @Test
    fun `a tall picture is cropped to its middle`() {
        assertEquals(Triple(0, 150, 300), centreSquare(300, 600))
    }

    @Test
    fun `a square picture is kept whole`() {
        assertEquals(Triple(0, 0, 256), centreSquare(256, 256))
    }
}
