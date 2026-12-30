package com.shahaabapps.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// A code being checked: its boxes leave their places one after another and circle a point (the
// page's mark) for as long as the answer takes. On the ring each box is a petal, pointing away from
// the mark. A right code spirals into that point; a wrong one flies back to its places, a box again.
// One clock drives all of it; the geometry is in plain functions.

/** What is happening to the code whose boxes these are. */
enum class CodeRingPhase {
    /** Being typed, or nothing at all. */
    Idle,

    /** Sent, and no answer yet. */
    Checking,

    /** The answer came: it was right. */
    Accepted,

    /** The answer came: it was wrong. */
    Rejected,
}

/**
 * The longest a page stays after a right code. It goes sooner: [CODE_RING_WELCOME_MS] after its boxes
 * have spiralled into the mark (see [CodeRingState.closed]).
 */
const val CODE_RING_ACCEPT_MS = 3500

/** How long a page stays once a right code is all the way in, the mark swollen and ticked. */
const val CODE_RING_WELCOME_MS = 900

/** Leaving their places takes this long; coming back, [RING_LAND_S]; spiralling in, [RING_JOIN_S]. */
private const val RING_LIFT_S = 0.95f
private const val RING_LAND_S = 0.6f
private const val RING_JOIN_S = 0.6f

/**
 * After a wrong answer that came sooner than the lift, the boxes keep circling this long at most, so
 * the motion is seen. With [RING_LAND_S] it keeps a wrong code's shake within a second of its answer.
 */
private const val RING_ANSWER_WAIT_S = 0.35f

/**
 * A right code's boxes are seen circling: they do not start to spiral in until this long after they
 * began to leave their places, however soon the answer came. With [RING_JOIN_S] and
 * [CODE_RING_WELCOME_MS] the page has gone on well inside [CODE_RING_ACCEPT_MS] of the answer.
 */
private const val RING_SHOW_S = 1.6f

/** The ring turns this fast, in radians a second, and this much faster as a right code spirals in. */
private const val RING_TURN = 2.7f
private const val RING_TURN_MORE = 5f

/** Where the first box joins the ring (-0.83 of a half turn), and how far apart the boxes sit on it (a sixth of a turn), in radians. */
private const val RING_START = -2.6075f
private const val RING_STEP = 1.0471976f
private const val HALF_CIRCLE = 3.1415927f
private const val FULL_CIRCLE = 6.2831855f

/** Each box starts a tenth of the way after the one before; the lift is stretched so the last one arrives. */
private const val RING_STAGGER = 0.1f
private const val RING_REACH = 1.5f

/** The ring's radius and how high a box arcs on its way, in the unit the centres are given in (dp). */
const val CODE_RING_RADIUS = 66f
const val CODE_RING_ARC = 26f

/** A box on the ring is a little smaller; spiralled in, much smaller, and it fades over the last of the way. */
private const val RING_SHRINK = 0.08f
private const val JOIN_SHRINK = 0.72f
private const val JOIN_FADE_FROM = 0.6f

private const val HALF_WAY = 0.5f
private const val CUBIC_RISE = 4f
private const val CUBIC_POWER = 3
private const val SMOOTH_A = 3f
private const val SMOOTH_B = 2f
private const val QUARTER_TURN = 90f
private const val HALF_TURN = 180f
private const val WHOLE_TURN = 360f

/** How far in the mark starts to swell, and how far in it shows that the code was right. */
private const val JOIN_SWELLS = 0.5f
private const val JOIN_DONE = 0.75f

private const val NANOS = 1_000_000_000f

/** A frame that took longer than this (the app was away) counts as this long, so nothing jumps. */
private const val LONGEST_FRAME_S = 0.05f

/**
 * Where the ring is: [lift] 0 (boxes in their places) to 1 (all on the ring), [join] 0 to 1 (spiralled
 * into the centre), the ring's [angle] in radians, [waited], the seconds since the answer came, and
 * [aloft], the seconds since the first box began to leave its place.
 */
data class CodeRingMotion(
    val lift: Float = 0f,
    val join: Float = 0f,
    val angle: Float = RING_START,
    val waited: Float = 0f,
    val aloft: Float = 0f,
) {
    /** Every box is in its place. */
    val resting: Boolean get() = lift <= 0f && join <= 0f
}

/**
 * The ring [seconds] later. While [CodeRingPhase.Checking] the boxes lift and circle. A wrong answer
 * that comes before they are all up lets them go on a moment ([RING_ANSWER_WAIT_S] at most); then it,
 * or a code taken away, comes back down. A right code goes on circling until it has been seen
 * ([RING_SHOW_S] from the start of the lift), and then spirals in.
 */
fun advanceCodeRing(now: CodeRingMotion, phase: CodeRingPhase, seconds: Float): CodeRingMotion {
    val waited = waitedOn(now, phase, seconds)
    val settled = waited >= RING_ANSWER_WAIT_S
    val up = when (phase) {
        CodeRingPhase.Checking, CodeRingPhase.Accepted -> true
        CodeRingPhase.Rejected -> now.lift > 0f && !settled
        CodeRingPhase.Idle -> false
    }
    val lift = (now.lift + if (up) seconds / RING_LIFT_S else -seconds / RING_LAND_S).coerceIn(0f, 1f)
    val aloft = if (up || lift > 0f) now.aloft + seconds else 0f
    val joining = phase == CodeRingPhase.Accepted && now.lift >= 1f && aloft >= RING_SHOW_S
    val join = (now.join + (if (joining) seconds else -seconds) / RING_JOIN_S).coerceIn(0f, 1f)
    return CodeRingMotion(lift, join, turnedOn(now.angle, lift, join, seconds), waited, aloft)
}

/** How long the ring has had its answer, [seconds] on; a ring that is already up has waited long enough. */
private fun waitedOn(now: CodeRingMotion, phase: CodeRingPhase, seconds: Float): Float {
    val answered = phase == CodeRingPhase.Accepted || phase == CodeRingPhase.Rejected
    return when {
        !answered -> 0f
        now.lift >= 1f -> maxOf(now.waited + seconds, RING_ANSWER_WAIT_S)
        else -> now.waited + seconds
    }
}

/** The ring's angle [seconds] on: it turns with the lift, faster as it closes, and starts over once every box is home. */
private fun turnedOn(angle: Float, lift: Float, join: Float, seconds: Float): Float {
    if (lift <= 0f) return RING_START
    val turned = angle + seconds * (RING_TURN + RING_TURN_MORE * join) * lift
    return if (turned > HALF_CIRCLE) turned - FULL_CIRCLE else turned
}

/** Where one box is drawn: moved by [x] and [y] from its place, turned [turn] degrees, [size] times as big, [alpha] solid. */
data class CodeRingPose(val x: Float, val y: Float, val turn: Float, val size: Float, val alpha: Float) {
    companion object {
        /** In its place, untouched. */
        val Home = CodeRingPose(0f, 0f, 0f, 1f, 1f)
    }
}

/** Slow, fast, slow: a cubic ease in and out. */
private fun easeInOut(x: Float): Float {
    if (x < HALF_WAY) return CUBIC_RISE * x * x * x
    val rest = 2f - 2f * x
    var cube = 1f
    repeat(CUBIC_POWER) { cube *= rest }
    return 1f - cube / 2f
}

private fun smooth(x: Float): Float = x * x * (SMOOTH_A - SMOOTH_B * x)

/** The turn that keeps a box lying along the ring at [angle] radians: upright at the top, between -180 and 180 degrees. */
private fun alongRing(angle: Float): Float {
    val degrees = (Math.toDegrees(angle.toDouble()).toFloat() + QUARTER_TURN).mod(WHOLE_TURN)
    return if (degrees > HALF_TURN) degrees - WHOLE_TURN else degrees
}

/** How far box number [index] has gone from its place to its seat on the ring, 0 to 1, for a ring at [lift]. */
fun codeRingGone(lift: Float, index: Int): Float = easeInOut((lift * RING_REACH - index * RING_STAGGER).coerceIn(0f, 1f))

/** A box that has gone further than this from its place ([codeRingGone]) is a petal; nearer, a box again. */
const val CODE_RING_PETAL_FROM = 0.32f

/** Whether box number [index] is a petal, for a ring at [lift]. */
fun codeRingPetal(lift: Float, index: Int): Boolean = codeRingGone(lift, index) > CODE_RING_PETAL_FROM

/**
 * The petal, in shares of its box across and down, from its tip round by the right: pointed at both
 * ends, widest a little below the middle. Under it, the eight points of the whole box it grows from.
 */
private val PETAL = floatArrayOf(0.5f, 0f, 0.72f, 0.26f, 0.8f, 0.56f, 0.62f, 0.84f, 0.5f, 1f, 0.38f, 0.84f, 0.2f, 0.56f, 0.28f, 0.26f)
private val PETAL_BOX = floatArrayOf(0.5f, 0f, 1f, 0f, 1f, 0.5f, 1f, 1f, 0.5f, 1f, 0f, 1f, 0f, 0.5f, 0f, 0f)

/**
 * The outline that cuts a box into a petal, [morph] of the way there (0 = the whole box, 1 = the
 * petal): eight points, in shares of the box across and down.
 */
fun codePetalPoints(morph: Float): List<Offset> {
    val m = morph.coerceIn(0f, 1f)
    return List(PETAL.size / 2) { i ->
        val x = PETAL_BOX[2 * i] + (PETAL[2 * i] - PETAL_BOX[2 * i]) * m
        val y = PETAL_BOX[2 * i + 1] + (PETAL[2 * i + 1] - PETAL_BOX[2 * i + 1]) * m
        Offset(x, y)
    }
}

/**
 * A box of [size] with [corner] round corners turning into a petal, [morph] of the way there: the
 * round box, cut by [codePetalPoints]. The whole round box at 0, the petal alone at 1.
 */
fun codePetalPath(size: Size, corner: Float, morph: Float): Path {
    val box = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(corner))) }
    if (morph <= 0f) return box
    val cut = Path().apply {
        codePetalPoints(morph).forEachIndexed { i, at ->
            if (i == 0) moveTo(at.x * size.width, at.y * size.height) else lineTo(at.x * size.width, at.y * size.height)
        }
        close()
    }
    return if (morph >= 1f) cut else Path.combine(PathOperation.Intersect, box, cut)
}

/**
 * Fills this box as [codePetalPath] has it at [morph], in [color]. As it becomes a petal one half of
 * it, down its length, takes on [facet], so the petal reads as folded.
 */
fun DrawScope.drawCodePetal(morph: Float, corner: Float, color: Color, facet: Color) {
    val path = codePetalPath(size, corner, morph)
    drawPath(path, color)
    if (morph <= 0f) return
    clipPath(path) { drawRect(facet, size = Size(size.width / 2f, size.height), alpha = morph.coerceIn(0f, 1f)) }
}

/**
 * Box number [index] of a code, for a ring at [lift], [join] and [angle] (see [CodeRingMotion]). Its
 * place is [home] and the ring's centre is [centre], both in the unit of [radius] and [arc]; so is
 * the answer. A box goes from its place to its seat on the ring in a small arc, turning to lie along
 * the ring and shrinking a little; with [join] the ring closes on its centre and the boxes shrink away.
 */
fun codeRingPose(
    lift: Float,
    join: Float,
    angle: Float,
    index: Int,
    home: Offset,
    centre: Offset,
    radius: Float = CODE_RING_RADIUS,
    arc: Float = CODE_RING_ARC,
): CodeRingPose {
    val gone = codeRingGone(lift, index)
    if (gone <= 0f) return CodeRingPose.Home
    val joined = smooth(join.coerceIn(0f, 1f))
    val at = angle + index * RING_STEP
    val reach = radius * (1f - joined)
    val fade = ((joined - JOIN_FADE_FROM) / (1f - JOIN_FADE_FROM)).coerceIn(0f, 1f)
    return CodeRingPose(
        x = (centre.x + cos(at) * reach - home.x) * gone,
        y = (centre.y + sin(at) * reach - home.y) * gone - sin(gone * PI).toFloat() * arc,
        turn = alongRing(at) * gone,
        size = 1f - RING_SHRINK * gone - JOIN_SHRINK * joined * gone,
        alpha = 1f - fade * gone,
    )
}

/** The ring of one code page: where it is now. Kept by the page, so that it lives on when the page is drawn again. */
@Stable
class CodeRingState {
    var motion by mutableStateOf(CodeRingMotion())
        private set

    /** Some box is out of its place. Changes only as the first leaves and the last lands. */
    val flying: Boolean by derivedStateOf { !motion.resting }

    /** A right code is far enough in for the mark to swell. */
    val joined: Boolean by derivedStateOf { motion.join > JOIN_SWELLS }

    /** A right code is all but in: the mark may show that it was right. */
    val done: Boolean by derivedStateOf { motion.join > JOIN_DONE }

    /** A right code has begun to spiral in: the page may say so. */
    val closing: Boolean by derivedStateOf { motion.join > 0f }

    /** A right code is all the way in. The page goes on [CODE_RING_WELCOME_MS] after this. */
    val closed: Boolean by derivedStateOf { motion.join >= 1f }

    /** Box number [index] is far enough from its place to be a petal. Changes only as it becomes one, and a box again. */
    fun petal(index: Int): Boolean = codeRingPetal(motion.lift, index)

    internal fun step(phase: CodeRingPhase, seconds: Float) {
        motion = advanceCodeRing(motion, phase, seconds)
    }

    /** Every box back in its place, at once. */
    fun rest() {
        motion = CodeRingMotion()
    }
}

/**
 * Runs [ring] for a code in [phase], frame by frame, for as long as there is something to move. The
 * boxes never leave their places under reduced motion. A page that opens with nothing being checked
 * starts with its boxes at rest, whatever the ring last did.
 */
@Composable
fun CodeRingClock(ring: CodeRingState, phase: CodeRingPhase) {
    val still = rememberReducedMotion()
    DisposableEffect(ring) {
        if (phase == CodeRingPhase.Idle) ring.rest()
        onDispose {}
    }
    LaunchedEffect(ring, phase, still) {
        if (still) {
            ring.rest()
            return@LaunchedEffect
        }
        val rising = phase == CodeRingPhase.Checking || phase == CodeRingPhase.Accepted
        var last = 0L
        while (rising || ring.motion.lift > 0f || ring.motion.join > 0f) {
            withFrameNanos { now ->
                val seconds = if (last == 0L) 0f else ((now - last) / NANOS).coerceAtMost(LONGEST_FRAME_S)
                last = now
                ring.step(phase, seconds)
            }
        }
    }
}

/**
 * Draws box number [index] where [ring] has it. [home] is the box's centre and [centre] the ring's,
 * both in dp from the same corner. Only the drawing moves: the box keeps its place in the layout,
 * and nothing is said of the flight to a screen reader.
 */
fun Modifier.codeRingTile(ring: CodeRingState, index: Int, home: Offset, centre: Offset): Modifier = graphicsLayer {
    val motion = ring.motion
    if (motion.resting) return@graphicsLayer
    val pose = codeRingPose(motion.lift, motion.join, motion.angle, index, home, centre)
    translationX = pose.x * density
    translationY = pose.y * density
    rotationZ = pose.turn
    scaleX = pose.size
    scaleY = pose.size
    alpha = pose.alpha
}
