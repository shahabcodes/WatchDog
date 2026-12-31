package com.shahaabapps.watchdog.feature.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.exp

/*
 * How the hour bars move. When they first show, the open bars stand up from the
 * ground one after another; a half hour that opens later springs up and one that
 * closes sinks, each taking its colour on the way. Under a finger the bars of its
 * row swell a little. The bubble over the finger fades in and out. With animations turned off in the phone's settings there is
 * no motion: the bars and the bubble are simply there.
 */

/** The page stands this long before its first bar rises. */
private const val RISE_WAIT_MS = 50L

/** Each bar starts to rise this long after the one before it. */
private const val RISE_STEP_MS = 11L

/** The spring a bar stands up on: it lands a little over its height, then settles. */
private const val BAR_STIFFNESS = 420f

/** The design's damping of 19 on that stiffness, as a share of the damping that would stop any bounce. */
private const val BAR_DAMPING = 0.46f

/** A bar takes this long to take or lose its colour. */
private const val TINT_MS = 180

/** The bubble takes this long to come or go. */
private const val BUBBLE_MS = 140

/** A bar a finger brings up or down is given this push, in bar heights a second. */
private const val KICK_UP = 6f
private const val KICK_DOWN = -5f

/** The bars take about this long to swell under a finger, and to settle once it is gone. */
private const val SWELL_MS = 260

/** How fast the swelling falls off away from the finger, on the design's 330-wide row. */
private const val SWELL_REACH = 1300f

/** Swollen less than this, a bar is drawn as it is. */
private const val SWELL_LEAST = 0.01f

/** Room round the bubble for its shadow, so that fades with it. */
internal val BUBBLE_SHADOW_ROOM = 10.dp

/** One bar as it is drawn right now. */
internal class BarFrame(
    /** The part of the half hour the bar stands over, or null for none. */
    val part: BarPart?,
    /** How far it stands: 0 flat, 1 its full height, a little over as it lands. */
    val rise: Float,
    /** How much of its own colour it has, 0 to 1. */
    private val colour: Float,
) {
    /** The bar's colour on its way from the stub's [idle] to its [own]. */
    fun tint(idle: Color, own: Color): Color = if (colour >= 1f) own else lerp(idle, own, colour.coerceAtLeast(0f))
}

/** How far each of the day's 48 bars stands and how much colour it has, by cell (counted from 6 AM). */
@Stable
internal class BarMotion {
    private val lift = List(SLOTS) { Animatable(0f) }
    private val tint = List(SLOTS) { Animatable(0f) }
    private val up = BooleanArray(SLOTS)
    private val moves = arrayOfNulls<Job>(SLOTS)

    /** The part each bar last stood over, drawn while it sinks. */
    private val last = arrayOfNulls<BarPart>(SLOTS)
    private var shown = false

    /** Bar [cell] this frame, [open] being the part of it that is open now. Read while drawing, so only the drawing follows it. */
    fun frame(cell: Int, open: BarPart?): BarFrame {
        val rise = lift[cell].value.coerceAtLeast(0f)
        val part = open ?: last[cell].takeIf { rise > 0f }
        return BarFrame(part, rise, tint[cell].value)
    }

    /**
     * Sends every bar towards what [parts] says, by cell. The first time, the bars start one after another;
     * with a finger on them ([held]) a bar is pushed up or down.
     */
    fun show(parts: List<BarPart?>, scope: CoroutineScope, held: Boolean) {
        val first = !shown
        shown = true
        parts.forEachIndexed { cell, part ->
            if (part != null) last[cell] = part
            val stands = part != null
            if (stands == up[cell]) return@forEachIndexed
            up[cell] = stands
            moves[cell]?.cancel()
            moves[cell] = scope.launch {
                if (first) delay(RISE_WAIT_MS + cell * RISE_STEP_MS)
                val to = if (stands) 1f else 0f
                launch { tint[cell].animateTo(to, tween(TINT_MS)) }
                val push = if (!held) 0f else if (stands) KICK_UP else KICK_DOWN
                lift[cell].animateTo(to, spring(BAR_DAMPING, BAR_STIFFNESS), initialVelocity = lift[cell].velocity + push)
            }
        }
    }
}

/**
 * The finger on the bars: how much each bar of its row swells, most right under it. Nothing swells
 * with animations turned off ([still]).
 */
@Stable
internal class FingerSwell(private val scope: CoroutineScope, private val still: Boolean) {
    private val strength = Animatable(0f)
    private var x by mutableFloatStateOf(0f)
    private var row by mutableIntStateOf(0)

    /** Whether a finger is on the bars now. */
    var held = false
        private set

    /** The finger is at [x] pixels from the left, over [row]. */
    fun at(x: Float, row: Int) {
        this.x = x
        this.row = row
        if (!held) ease(true)
    }

    /** The finger is gone. */
    fun up() {
        if (held) ease(false)
    }

    private fun ease(on: Boolean) {
        held = on
        if (!still) scope.launch { strength.animateTo(if (on) 1f else 0f, tween(SWELL_MS, easing = LinearOutSlowInEasing)) }
    }

    /** How much the bar of [row] whose middle is [middle] pixels along swells, 0 to 1, in a row [width] wide. Read while drawing. */
    fun near(row: Int, middle: Float, width: Float): Float {
        val now = strength.value
        if (now < SWELL_LEAST || row != this.row || width <= 0f) return 0f
        return swell((middle - x) / barUnit(width)) * now
    }
}

/** How much a bar [away] from the finger swells, on the design's 330-wide row: 1 right under it, none far off. */
internal fun swell(away: Float): Float = exp(-(away * away) / SWELL_REACH)

@Composable
internal fun rememberFingerSwell(): FingerSwell {
    val scope = rememberCoroutineScope()
    val still = rememberReducedMotion()
    return remember(scope, still) { FingerSwell(scope, still) }
}

/**
 * The motion of the bars showing [parts] (one for each cell), or null when the phone has animations turned off.
 * [swell] tells whether a finger is moving them.
 */
@Composable
internal fun rememberBarMotion(parts: List<BarPart?>, swell: FingerSwell): BarMotion? {
    if (rememberReducedMotion()) return null
    val motion = remember { BarMotion() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(parts) { motion.show(parts, scope, swell.held) }
    return motion
}

/** Bar [cell] this frame: moving with [this], or simply standing over its [open] part when there is no motion. */
internal fun BarMotion?.frameOf(cell: Int, open: BarPart?): BarFrame =
    this?.frame(cell, open) ?: BarFrame(open, rise = 1f, colour = 1f)

/** A bubble being shown, and how strongly: [alpha] is read while drawing. */
internal class FadingBubble<T>(val value: T, val alpha: () -> Float)

/** The last bubble there was, kept to fade out once it is gone. */
private class Kept<T>(var value: T?)

/** The bubble to draw for [bubble]: it fades in, and when it turns null what it last showed fades out. Null once nothing shows. */
@Composable
internal fun <T : Any> rememberFadingBubble(bubble: T?): FadingBubble<T>? {
    val kept = remember { Kept(bubble) }
    if (bubble != null) kept.value = bubble
    val still = rememberReducedMotion()
    val shown = animateFloatAsState(if (bubble != null) 1f else 0f, if (still) snap() else tween(BUBBLE_MS), label = "bubble")
    val showing = bubble != null || shown.value > 0f
    return kept.value?.takeIf { showing }?.let { FadingBubble(it) { shown.value } }
}

/** Holds a bubble with room for its shadow, so the two fade as one. It is [BUBBLE_SHADOW_ROOM] bigger on every side. */
@Composable
internal fun BubbleFade(alpha: () -> Float, content: @Composable () -> Unit) {
    Box(Modifier.graphicsLayer { this.alpha = alpha() }.padding(BUBBLE_SHADOW_ROOM)) { content() }
}
