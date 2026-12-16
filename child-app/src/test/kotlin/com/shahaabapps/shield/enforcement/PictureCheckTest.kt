package com.shahaabapps.shield.enforcement

import com.shahaabapps.shield.enforcement.PictureClassifier.Companion.closer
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
    fun `a tall screen is checked as its top, middle and bottom squares`() {
        assertEquals(listOf(Square(0, 0, 540), Square(0, 330, 540), Square(0, 660, 540)), squares(540, 1200))
        assertEquals(listOf(Square(0, 0, 540), Square(330, 0, 540), Square(660, 0, 540)), squares(1200, 540))
        assertEquals(listOf(Square(0, 0, 384)), squares(384, 384))
        assertTrue(squares(0, 100).isEmpty())
    }

    @Test
    fun `a doubtful square is checked again in smaller squares around it`() {
        val close = closer(540, 1200, Square(0, 330, 540))
        assertTrue(close.all { it.side == 405 && it.x in setOf(0, 135) })
        assertEquals(listOf(195, 397, 599, 600), close.map { it.y }.distinct())
        // Stays on the screen at either end, and works sideways too.
        assertTrue(closer(540, 1200, Square(0, 0, 540)).all { it.y >= 0 })
        assertTrue(closer(540, 1200, Square(0, 660, 540)).all { it.y + it.side <= 1200 })
        assertTrue(closer(1200, 540, Square(330, 0, 540)).all { it.x + it.side <= 1200 && it.y in setOf(0, 135) })
    }

    @Test
    fun `each level counts lower scores than the one before`() {
        fun twice(score: Float, level: Int) =
            PictureStreak().run { onScore("a", score, PictureStreak.limitsFor(level)); onScore("a", score, PictureStreak.limitsFor(level)) }
        assertEquals(listOf(false, true, true), (0..2).map { twice(0.7f, it) })
        assertEquals(listOf(false, false, true), (0..2).map { twice(0.5f, it) })
        assertEquals(listOf(false, false, false), (0..2).map { twice(0.3f, it) })
        // One frame is enough once the level's "sure" score is reached.
        assertEquals(listOf(false, true, true), (0..2).map { PictureStreak().onScore("a", 0.92f, PictureStreak.limitsFor(it)) })
        assertEquals(PictureStreak.limitsFor(2), PictureStreak.limitsFor(9))
    }

    @Test
    fun `the block screen says how long the app stays closed`() {
        assertTrue(isPictureBlock(pictureReason(60_000)))
        assertTrue(pictureReason(60_000).endsWith("You can open it again in 1 min."))
        assertTrue(pictureReason(4 * 60_000 + 1).endsWith("in 5 min."))
        assertTrue(pictureReason(60 * 60_000).endsWith("in 1 h."))
        assertEquals(240_000, PictureHolds.run { clear(); hold(app, 300_000, 0); remainingMs(app, 60_000) })
        PictureHolds.clear()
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
