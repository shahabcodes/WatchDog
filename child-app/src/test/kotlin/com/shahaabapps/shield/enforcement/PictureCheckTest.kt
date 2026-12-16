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

    @Test
    fun `a screen counts as hidden after three seconds of hidden looks`() {
        val streak = HiddenStreak()
        // Three quick looks are not enough: the child gets a few seconds to leave a private tab.
        val quick = listOf(0L, 500L, 1_000L, 2_900L, 3_000L)
        assertEquals(listOf(false, false, false, false, true), quick.map { streak.onLook(app, true, it) })
        streak.reset()
        assertEquals(listOf(false, false), listOf(0L, 5_000L).map { streak.onLook(app, true, it) })
        streak.reset()
        // A look that sees the screen, or another app, starts the count again.
        val looks = listOf(true to 0L, true to 2_000L, false to 2_500L, true to 4_000L, true to 5_000L, true to 6_000L)
        assertEquals(listOf(false, false, false, false, false, false), looks.map { streak.onLook(app, it.first, it.second) })
        assertFalse(streak.onLook("com.example.other", hidden = true, nowMs = 9_000L))
    }

    @Test
    fun `a screen's print changes with the picture, and a plain screen is told apart`() {
        val screen = IntArray(40_000) { 0xFF000000.toInt() or it }
        assertEquals(ScreenPrint.of(screen), ScreenPrint.of(screen.copyOf()))
        assertFalse(ScreenPrint.of(screen) == ScreenPrint.of(screen.copyOf().also { it[22_000] = 0 }))
        assertFalse(ScreenPrint.plain(screen))
        // Shield's cover: one colour between the system bars.
        val cover = IntArray(40_000) { 0xFF080B14.toInt() }.also { for (i in 0 until 2_000) it[i] = 0xFFFFFFFF.toInt() }
        assertTrue(ScreenPrint.plain(cover))
    }

    @Test
    fun `the model gets two to four threads`() {
        assertEquals(listOf(2, 2, 3, 4, 4), listOf(1, 4, 6, 8, 16).map { PictureClassifier.threads(it) })
    }

    @Test
    fun `a window drawn all black is a hidden screen, a dark page is not`() {
        val black = IntArray(40_000) { 0xFF000000.toInt() }
        assertTrue(HiddenStreak.blackedOut(black))
        assertTrue(HiddenStreak.blackedOut(IntArray(40_000) { 0xFF020202.toInt() }))
        // A dark page: one line of text or a grey toolbar is enough to tell.
        assertFalse(HiddenStreak.blackedOut(black.copyOf().also { for (i in 0 until 400) it[i] = 0xFFFFFFFF.toInt() }))
        assertFalse(HiddenStreak.blackedOut(IntArray(40_000) { 0xFF202124.toInt() }))
        assertFalse(HiddenStreak.blackedOut(IntArray(0)))
    }

    @Test
    fun `a hold for a hidden screen is told apart from one for a picture`() {
        PictureHolds.clear()
        PictureHolds.hold(app, untilElapsedMs = 5_000, nowElapsedMs = 0, hidden = true)
        assertTrue(PictureHolds.forHiddenScreen(app) && PictureHolds.held(app, 1_000))
        PictureHolds.hold(app, untilElapsedMs = 60_000, nowElapsedMs = 0)
        assertFalse(PictureHolds.forHiddenScreen(app))
        assertTrue(isPictureBlock(HIDDEN_REASON))
        PictureHolds.clear()
    }
}
