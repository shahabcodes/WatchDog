package com.shahaabapps.watchdog.feature.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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

/*
 * How the hour bars move. When they first show, the open bars stand up from the
 * ground one after another; a half hour that opens later springs up and one that
 * closes sinks, each taking its colour on the way. The bubble over the finger
 * fades in and out. With animations turned off in the phone's settings there is
 * no motion: the bars and the bubble are simply there.
 */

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

/** A bar shows its grip once it has all but stood up. */
private const val GRIP_FROM = 0.9f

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
    /** Whether a grip may be drawn on it. */
    val grips: Boolean,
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
        return BarFrame(part, rise, tint[cell].value, grips = open != null && rise >= GRIP_FROM)
    }

    /** Sends every bar towards what [parts] says, by cell. The first time, the bars start one after another. */
    fun show(parts: List<BarPart?>, scope: CoroutineScope) {
        val first = !shown
        shown = true
        parts.forEachIndexed { cell, part ->
            if (part != null) last[cell] = part
            val stands = part != null
            if (stands == up[cell]) return@forEachIndexed
            up[cell] = stands
            moves[cell]?.cancel()
            moves[cell] = scope.launch {
                if (first) delay(cell * RISE_STEP_MS)
                val to = if (stands) 1f else 0f
                launch { tint[cell].animateTo(to, tween(TINT_MS)) }
                lift[cell].animateTo(to, spring(BAR_DAMPING, BAR_STIFFNESS))
            }
        }
    }
}

/** The motion of the bars showing [parts] (one for each cell), or null when the phone has animations turned off. */
@Composable
internal fun rememberBarMotion(parts: List<BarPart?>): BarMotion? {
    if (rememberReducedMotion()) return null
    val motion = remember { BarMotion() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(parts) { motion.show(parts, scope) }
    return motion
}

/** Bar [cell] this frame: moving with [this], or simply standing over its [open] part when there is no motion. */
internal fun BarMotion?.frameOf(cell: Int, open: BarPart?): BarFrame =
    this?.frame(cell, open) ?: BarFrame(open, rise = 1f, colour = 1f, grips = open != null)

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
