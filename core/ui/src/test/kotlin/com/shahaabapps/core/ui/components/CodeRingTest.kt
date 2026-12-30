package com.shahaabapps.core.ui.components

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The ring a code's boxes fly on while it is checked: where each box is, and how the ring moves in time. */
class CodeRingTest {

    private val centre = Offset(160f, 30f)
    private val top = (-PI / 2).toFloat()
    private val frame = 1f / 60f

    private fun home(index: Int) = Offset(27f + 62f * index, 94f)

    private fun pose(lift: Float, join: Float, angle: Float, index: Int) = codeRingPose(lift, join, angle, index, home(index), centre)

    /** Where the box is drawn, from the same corner as its place. */
    private fun at(pose: CodeRingPose, index: Int) = Offset(home(index).x + pose.x, home(index).y + pose.y)

    private fun run(from: CodeRingMotion, phase: CodeRingPhase, seconds: Float): CodeRingMotion {
        var now = from
        repeat((seconds / frame).roundToInt()) { now = advanceCodeRing(now, phase, frame) }
        return now
    }

    private fun secondsToRest(from: CodeRingMotion, phase: CodeRingPhase): Float {
        var now = from
        var frames = 0
        while (!now.resting && frames < 600) {
            now = advanceCodeRing(now, phase, frame)
            frames++
        }
        return frames * frame
    }

    @Test fun atRestEveryBoxIsInItsPlace() {
        repeat(6) { assertEquals(CodeRingPose.Home, pose(0f, 0f, 1f, it)) }
    }

    @Test fun boxesLeaveOneAfterAnother() {
        val early = (0 until 6).map { pose(0.3f, 0f, top, it) }
        assertTrue(early[0] != CodeRingPose.Home)
        assertEquals(CodeRingPose.Home, early[5])
        // The further along the row, the less far gone.
        for (i in 1 until 6) assertTrue(early[i].size >= early[i - 1].size)
    }

    @Test fun liftedTheySitOnTheRingASixthOfATurnApart() {
        val angles = (0 until 6).map { i ->
            val p = pose(1f, 0f, top, i)
            val where = at(p, i)
            assertEquals(CODE_RING_RADIUS, hypot(where.x - centre.x, where.y - centre.y), 0.01f)
            assertEquals(0.92f, p.size, 0.001f)
            assertEquals(1f, p.alpha, 0.001f)
            atan2(where.y - centre.y, where.x - centre.x)
        }
        for (i in 1 until 6) {
            val step = (angles[i] - angles[i - 1]).mod((2 * PI).toFloat())
            assertEquals((PI / 3).toFloat(), step, 0.001f)
        }
    }

    @Test fun aBoxLiesAlongTheRing() {
        // Upright at the top, on its side a quarter of the way round, never turned more than half a turn.
        assertEquals(0f, pose(1f, 0f, top, 0).turn, 0.01f)
        assertEquals(90f, pose(1f, 0f, 0f, 0).turn, 0.01f)
        assertEquals(-90f, pose(1f, 0f, PI.toFloat(), 0).turn, 0.01f)
        repeat(6) { i -> assertTrue(abs(pose(1f, 0f, 5.9f, i).turn) <= 180f) }
    }

    @Test fun onTheWayItArcsUp() {
        // Half-way gone, with nowhere to go, the box is a whole arc above its place.
        val p = codeRingPose(1f / 3f, 0f, 0f, 0, Offset(10f, 10f), Offset(10f, 10f), radius = 0f)
        assertEquals(0f, p.x, 0.01f)
        assertEquals(-CODE_RING_ARC, p.y, 0.01f)
    }

    @Test fun aRightCodeEndsInTheCentreSmallAndGone() {
        repeat(6) { i ->
            val p = pose(1f, 1f, 2f, i)
            val where = at(p, i)
            assertEquals(centre.x, where.x, 0.01f)
            assertEquals(centre.y, where.y, 0.01f)
            assertEquals(0.2f, p.size, 0.001f)
            assertEquals(0f, p.alpha, 0.001f)
        }
    }

    @Test fun checkingLiftsInUnderASecondAndKeepsTurning() {
        val up = run(CodeRingMotion(), CodeRingPhase.Checking, 1f)
        assertEquals(1f, up.lift, 0f)
        assertEquals(0f, up.join, 0f)
        val later = run(up, CodeRingPhase.Checking, 0.5f)
        val turned = (later.angle - up.angle).mod((2 * PI).toFloat())
        assertEquals(2.7f * 0.5f, turned, 0.05f)
    }

    @Test fun aCodeTakenAwayComesHome() {
        val up = run(CodeRingMotion(), CodeRingPhase.Checking, 1f)
        assertEquals(0.6f, secondsToRest(up, CodeRingPhase.Idle), 0.05f)
    }

    @Test fun aRightCodeSpiralsInWithinItsHold() {
        // All the way in, with the moment the page then stays, inside the longest the page may stay.
        val hold = (CODE_RING_ACCEPT_MS - CODE_RING_WELCOME_MS) / 1000f
        // The answer came before a box had moved, half-way through the lift, and after it.
        for (lifted in listOf(0f, 0.5f, 1f)) {
            val start = run(CodeRingMotion(), CodeRingPhase.Checking, lifted * 0.95f)
            val end = run(start, CodeRingPhase.Accepted, hold)
            assertEquals(1f, end.join, 0f)
        }
    }

    @Test fun aRightCodeIsSeenCirclingFirst() {
        // However soon the answer, the boxes circle until 1.6 s after they began to leave; then 0.6 s in.
        val soon = run(CodeRingMotion(), CodeRingPhase.Checking, 0.2f)
        assertEquals(0f, run(soon, CodeRingPhase.Accepted, 1.3f).join, 0f)
        val closing = run(soon, CodeRingPhase.Accepted, 1.7f)
        assertTrue(closing.join > 0f && closing.join < 1f)
        assertEquals(1f, run(soon, CodeRingPhase.Accepted, 2.1f).join, 0f)
        // An answer that took longer than that closes at once.
        val late = run(CodeRingMotion(), CodeRingPhase.Checking, 2f)
        assertTrue(run(late, CodeRingPhase.Accepted, 0.05f).join > 0f)
    }

    @Test fun theTimeAloftStartsOverOnceEveryBoxIsHome() {
        val up = run(CodeRingMotion(), CodeRingPhase.Checking, 1f)
        assertEquals(1f, up.aloft, 0.02f)
        assertEquals(0f, run(up, CodeRingPhase.Idle, 1f).aloft, 0f)
    }

    @Test fun aBoxIsAPetalOnceItIsAThirdOfTheWayOut() {
        repeat(6) { i ->
            assertTrue(!codeRingPetal(0f, i))
            assertTrue(codeRingPetal(1f, i))
        }
        // They turn one after another, like they leave.
        assertTrue(codeRingPetal(0.4f, 0) && !codeRingPetal(0.4f, 5))
        assertTrue(codeRingGone(0.4f, 0) > CODE_RING_PETAL_FROM)
    }

    @Test fun thePetalGrowsOutOfTheWholeBox() {
        val box = codePetalPoints(0f)
        val petal = codePetalPoints(1f)
        assertEquals(8, box.size)
        // The whole box: every point on its edge. The tip and the foot stay where they are.
        box.forEach { assertTrue(it.x == 0f || it.x == 1f || it.y == 0f || it.y == 1f) }
        assertEquals(Offset(0.5f, 0f), petal[0])
        assertEquals(Offset(0.5f, 1f), petal[4])
        // The same on both sides of its length, and widest a little below the middle.
        for (i in 1..3) {
            assertEquals(1f - petal[i].x, petal[8 - i].x, 0.0001f)
            assertEquals(petal[i].y, petal[8 - i].y, 0.0001f)
        }
        assertEquals(0.8f, petal[2].x, 0.0001f)
        assertEquals(0.56f, petal[2].y, 0.0001f)
        // Half-way there, half-way between.
        val half = codePetalPoints(0.5f)
        assertEquals(0.9f, half[2].x, 0.0001f)
        assertEquals(0.53f, half[2].y, 0.0001f)
        // Never past either end.
        assertEquals(box, codePetalPoints(-1f))
        assertEquals(petal, codePetalPoints(2f))
    }

    @Test fun aRightCodeTurnsFaster() {
        val closed = run(CodeRingMotion(lift = 1f, aloft = 2f), CodeRingPhase.Accepted, 0.7f)
        val later = run(closed, CodeRingPhase.Accepted, 0.25f)
        val turned = (later.angle - closed.angle).mod((2 * PI).toFloat())
        assertEquals(7.7f * 0.25f, turned, 0.1f)
    }

    @Test fun aWrongCodeIsHomeWithinASecondOfItsAnswer() {
        for (step in 1..20) {
            val lifted = step / 20f
            val took = secondsToRest(CodeRingMotion(lift = lifted), CodeRingPhase.Rejected)
            assertTrue("from $lifted it took $took s", took <= 1f)
        }
    }

    @Test fun aWrongCodeThatNeverLeftStaysPut() {
        val end = run(CodeRingMotion(), CodeRingPhase.Rejected, 1f)
        assertTrue(end.resting)
    }

    @Test fun aWrongCodeNeverCloses() {
        var now = CodeRingMotion(lift = 0.4f)
        repeat(120) {
            now = advanceCodeRing(now, CodeRingPhase.Rejected, frame)
            assertEquals(0f, now.join, 0f)
        }
    }
}
