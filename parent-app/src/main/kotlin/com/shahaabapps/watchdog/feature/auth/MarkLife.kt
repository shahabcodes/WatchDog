package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import com.shahaabapps.core.ui.components.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.sin

// The mark is alive while it waits, as in the prototype: it sways a little, blinks every few
// seconds and now and then looks aside. All of it is drawn from one clock that runs in seconds.

/** The clock starts again after this long: a whole number of sways, blinks and glances, so nothing jumps. */
private const val LIFE_LOOP_S = 22.2f
private const val MILLIS = 1000

/** A blink every 3.7 s, done in a sixth of a second; the eyes close almost all the way. */
private const val BLINK_EVERY_S = 3.7f
private const val BLINK_S = 0.16f
private const val BLINK_SHUT = 0.92f

/** A look aside for about a second, every 5.55 s, easing there and back. */
private const val GLANCE_EVERY_S = 5.55f
private const val GLANCE_S = 1.1f
private const val GLANCE_EASE_S = 0.2f

/** One slow sway every 7.4 s, a little over a degree each way. */
private const val SWAY_EVERY_S = 7.4f
private const val SWAY_DEGREES = 1.3f

/** Smoothstep's own numbers: 3x² - 2x³. */
private const val SMOOTH_A = 3f
private const val SMOOTH_B = 2f

/**
 * The mark's idle clock, in seconds, or null when it should stay still: under reduced motion, or
 * when the mark is told not to be [alive].
 */
@Composable
internal fun rememberMarkLife(alive: Boolean = true): State<Float>? {
    if (!alive || rememberReducedMotion()) return null
    return rememberInfiniteTransition(label = "markLife").animateFloat(
        initialValue = 0f,
        targetValue = LIFE_LOOP_S,
        animationSpec = infiniteRepeatable(tween((LIFE_LOOP_S * MILLIS).toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "markClock",
    )
}

/** How open the eyes are at [seconds] on the idle clock: 1, but for a quick blink every few seconds. */
internal fun markBlink(seconds: Float): Float {
    val into = seconds % BLINK_EVERY_S
    return if (into >= BLINK_S) 1f else 1f - BLINK_SHUT * sin(PI * into / BLINK_S).toFloat()
}

/** Where the eyes look at [seconds]: 0 straight ahead, down to -1 for a look aside, eased there and back. */
internal fun markGlance(seconds: Float): Float {
    val into = seconds % GLANCE_EVERY_S
    val from = GLANCE_EVERY_S - GLANCE_S
    if (into < from) return 0f
    val edge = (minOf(into - from, GLANCE_EVERY_S - into) / GLANCE_EASE_S).coerceIn(0f, 1f)
    return -(edge * edge * (SMOOTH_A - SMOOTH_B * edge))
}

/** How far the mark leans at [seconds], in degrees: a slow sway from side to side. */
internal fun markSway(seconds: Float): Float = SWAY_DEGREES * sin(2 * PI * seconds / SWAY_EVERY_S).toFloat()
