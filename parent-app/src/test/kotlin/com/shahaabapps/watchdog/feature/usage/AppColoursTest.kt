package com.shahaabapps.watchdog.feature.usage

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The colour an app goes by, taken from its own icon. */
class AppColoursTest {
    private val red = 0xFFF04438.toInt()
    private val blue = 0xFF3B82F6.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val clear = 0x00F04438

    private fun icon(vararg parts: Pair<Int, Int>): IntArray =
        parts.flatMap { (colour, count) -> List(count) { colour } }.toIntArray()

    private fun near(expected: Int, got: Color) {
        val want = Color(expected)
        assertEquals(want.red, got.red, 0.02f)
        assertEquals(want.green, got.green, 0.02f)
        assertEquals(want.blue, got.blue, 0.02f)
    }

    @Test
    fun `the strongest colour of the icon is taken, not white or what is see-through`() {
        near(red, iconColour(icon(red to 40, white to 300, blue to 10)))
        near(blue, iconColour(icon(clear to 300, blue to 40, black to 20)))
    }

    @Test
    fun `an icon with no colour of its own is grey`() {
        assertEquals(GREY_ICON, iconColour(icon(black to 200, white to 200)))
        assertEquals(GREY_ICON, iconColour(icon(black to 390, red to 10)))
        assertEquals(GREY_ICON, iconColour(IntArray(0)))
    }

    @Test
    fun `white words can be read on every cover`() {
        listOf(Color(red), Color(blue), Color(0xFFFFFC00), Color(0xFFFBC116), Color(0xFFFF9100), Color.White, GREY_ICON).forEach { colour ->
            val (top, middle) = appCoverColours(colour, closed = false)
            assertTrue(1.05f / (top.luminance() + 0.05f) >= 4f)
            assertTrue(1.05f / (middle.luminance() + 0.05f) >= 2.9f)
        }
    }

    @Test
    fun `a closed app's cover loses most of its colour`() {
        fun spread(c: Color) = maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue)
        val open = appCoverColours(Color(red), closed = false)
        val closed = appCoverColours(Color(red), closed = true)
        open.zip(closed).forEach { (before, after) -> assertTrue(spread(after) < spread(before) / 2) }
    }
}
