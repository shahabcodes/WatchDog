package com.shahaabapps.shield.enforcement

import com.shahaabapps.shield.enforcement.PictureClassifier.Companion.explicitProbability
import com.shahaabapps.shield.enforcement.PictureClassifier.Companion.fillInput
import com.shahaabapps.shield.enforcement.PictureClassifier.Companion.squares
import com.shahaabapps.shield.enforcement.PictureClassifier.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.FloatBuffer

class PictureCheckTest {
    private val app = "com.example.browser"

    @Test
    fun `one frame over the threshold is not a hit, two in a row are`() {
        val streak = PictureStreak()
        assertFalse(streak.onScore(app, 0.85f))
        assertTrue(streak.suspecting)
        assertTrue(streak.onScore(app, 0.9f))
    }

    @Test
    fun `a clean frame in between starts over`() {
        val streak = PictureStreak()
        assertFalse(streak.onScore(app, 0.85f))
        assertFalse(streak.onScore(app, 0.1f))
        assertFalse(streak.suspecting)
        assertFalse(streak.onScore(app, 0.85f))
    }

    @Test
    fun `a frame the model is sure about is a hit at once`() {
        assertTrue(PictureStreak().onScore(app, 0.99f))
    }

    @Test
    fun `frames from another app don't add up`() {
        val streak = PictureStreak()
        assertFalse(streak.onScore(app, 0.85f))
        assertFalse(streak.onScore("com.example.gallery", 0.85f))
    }

    @Test
    fun `ordinary screens score far below the threshold`() {
        // The model gave Shield's and Watch Dog's own screens 0.07 to 0.16.
        assertFalse(PictureStreak().onScore(app, 0.16f))
    }

    @Test
    fun `a closed app stays closed until its hold runs out`() {
        PictureHolds.clear()
        assertFalse(PictureHolds.any())
        PictureHolds.hold(app, untilElapsedMs = 61_000, nowElapsedMs = 1_000)
        assertTrue(PictureHolds.held(app, 30_000))
        assertFalse(PictureHolds.held("com.example.gallery", 30_000))
        assertFalse(PictureHolds.held(app, 61_000))
        PictureHolds.clear()
    }

    @Test
    fun `a tall screen is checked as its top and bottom squares`() {
        assertEquals(listOf(Square(0, 0, 540), Square(0, 660, 540)), squares(540, 1200))
        assertEquals(listOf(Square(0, 0, 540), Square(660, 0, 540)), squares(1200, 540))
        assertEquals(listOf(Square(0, 0, 384)), squares(384, 384))
        assertTrue(squares(0, 100).isEmpty())
    }

    @Test
    fun `pixels become red, green and blue planes from -1 to 1`() {
        val out = FloatBuffer.allocate(6)
        fillInput(intArrayOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()), out)
        assertEquals(listOf(1f, -1f, -1f, -1f, -1f, 1f), List(6) { out.get(it) })
    }

    @Test
    fun `the two outputs become one probability`() {
        assertEquals(0.5f, explicitProbability(1f, 1f), 0.0001f)
        assertTrue(explicitProbability(4f, -4f) > 0.99f)
        assertTrue(explicitProbability(-4f, 4f) < 0.01f)
    }
}
