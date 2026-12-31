package com.shahaabapps.core.ui.tour

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class BubblePlacementTest {

    private val room = BubbleRoom(top = 100, bottom = 1900)

    private fun place(top: Float, bottom: Float, height: Int = 300) = placeBubble(Rect(0f, top, 1000f, bottom), room, height)

    @Test fun sitsAtTheBottomForATargetNearTheTop() {
        assertEquals(1600, place(200f, 300f))
    }

    @Test fun staysAtTheBottomForATargetInTheMiddle() {
        assertEquals(1600, place(900f, 1500f))
    }

    @Test fun goesToTheTopWhenItWouldCoverATargetNearTheBottom() {
        assertEquals(100, place(1700f, 1800f))
    }

    @Test fun staysAtTheBottomWhenATargetFillsTheScreen() {
        assertEquals(1600, place(50f, 1950f))
    }

    @Test fun takesTheEndThatCoversLess() {
        assertEquals(100, place(300f, 1900f))
        assertEquals(1600, place(100f, 1700f))
    }

    @Test fun aCardTallerThanTheRoomStartsAtItsTop() {
        assertEquals(100, place(200f, 300f, height = 2500))
    }
}
