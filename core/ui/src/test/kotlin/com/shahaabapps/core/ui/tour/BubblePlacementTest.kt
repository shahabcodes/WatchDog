package com.shahaabapps.core.ui.tour

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BubblePlacementTest {

    private val room = BubbleRoom(width = 1000, top = 100, bottom = 1900, margin = 40, gap = 10, arrowInset = 50)
    private val bubble = IntSize(600, 300)
    private val arrow = IntSize(50, 25)

    private fun place(hole: Rect) = placeBubble(hole, room, bubble, arrow)

    @Test fun goesBelowATargetNearTheTop() {
        val p = place(Rect(400f, 200f, 600f, 300f))
        assertTrue(p.below)
        assertTrue(p.showArrow)
        assertEquals(335, p.y) // target bottom + gap + arrow
        assertEquals(200, p.x) // centred on the target
        assertEquals(475, p.arrowX) // target centre - half the arrow
        assertEquals(310, p.arrowY) // just above the bubble
    }

    @Test fun goesAboveATargetNearTheBottom() {
        val p = place(Rect(400f, 1700f, 600f, 1800f))
        assertFalse(p.below)
        assertTrue(p.showArrow)
        assertEquals(1365, p.y) // target top - gap - arrow - bubble
        assertEquals(1665, p.arrowY) // just under the bubble
    }

    @Test fun floatsWithoutAnArrowWhenNeitherSideFits() {
        val p = place(Rect(0f, 50f, 1000f, 1950f))
        assertFalse(p.showArrow)
        assertEquals(1600, p.y) // bottom - bubble
    }

    @Test fun clampsToTheMarginAndKeepsTheArrowOffTheCorner() {
        val p = place(Rect(0f, 200f, 40f, 300f))
        assertEquals(40, p.x)
        assertEquals(65, p.arrowX) // x + inset - half the arrow
    }

    @Test fun clampsToTheRightMargin() {
        val p = place(Rect(960f, 200f, 1000f, 300f))
        assertEquals(360, p.x) // width - margin - bubble
        assertEquals(885, p.arrowX) // x + bubble - inset - half the arrow
    }
}
