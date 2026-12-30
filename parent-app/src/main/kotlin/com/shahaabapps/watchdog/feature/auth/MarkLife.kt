package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shahaabapps.core.ui.components.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.abs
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

/**
 * What the mark is doing for the page it is on, beyond its idle life: it looks at what is typed, leans
 * that way, shuts its eyes for a hidden password, shakes its head at a mistake and hops when poked.
 * The page sets these; the mark springs to them. It holds no word of what was typed.
 */
@Stable
internal class MarkMood {
    /** Where the eyes look: -1 towards the start of what is typed, 1 towards its end, 0 straight ahead. */
    var look by mutableFloatStateOf(0f)

    /** How far the head leans, in degrees. */
    var lean by mutableFloatStateOf(0f)

    /** A hidden password is being typed: it does not look. */
    var eyesClosed by mutableStateOf(false)

    /** How many times it has been told no, been poked, and felt a key. */
    var shakes by mutableIntStateOf(0)
        private set
    var pokes by mutableIntStateOf(0)
        private set
    var nudges by mutableIntStateOf(0)
        private set

    /** It shakes its head. */
    fun shake() {
        shakes++
    }

    /** It hops. */
    fun poke() {
        pokes++
    }

    /** A key was typed: the head gives a little. */
    fun nudge() {
        nudges++
    }

    /** It looks at a line of [length] characters being typed: at its start while it is short, then at its end. */
    fun follow(length: Int, side: Int = 1) {
        val along = (length / FOLLOW_FULL).coerceIn(0f, 1f)
        val to = if (along < FOLLOW_TURNS) -1f else 1f
        look = to * side
        lean = to * side * (FOLLOW_LEAN - FOLLOW_LEAN_LESS * abs(along - FOLLOW_MIDDLE)) * HEAD_SHARE
        eyesClosed = false
    }

    /** A password is being typed: eyes shut while it is [hidden], a peek while it is shown. */
    fun password(hidden: Boolean) {
        look = 0f
        lean = (if (hidden) HIDING_LEAN else PEEK_LEAN) * HEAD_SHARE
        eyesClosed = hidden
    }

    /** Nothing is being typed. */
    fun rest() {
        look = 0f
        lean = 0f
        eyesClosed = false
    }
}

/** The prototype counts a line as full at 22 characters, and the eyes cross over at 42% of that. */
private const val FOLLOW_FULL = 22f
private const val FOLLOW_TURNS = 0.42f
private const val FOLLOW_MIDDLE = 0.5f
private const val FOLLOW_LEAN = 26f
private const val FOLLOW_LEAN_LESS = 6f

/** The head turns by this share of what the prototype calls its lean. */
private const val HEAD_SHARE = 0.22f
private const val HIDING_LEAN = 9f
private const val PEEK_LEAN = -5f

/** A head-shake: three quarters of a second, the eyes flicking from side to side, the head held a little aside. */
internal const val MARK_SHAKE_S = 0.75f
private const val SHAKE_FLICK = 19f
internal const val MARK_SHAKE_LEAN = 4f * HEAD_SHARE

/** Which way the eyes are flicked [seconds] into a head-shake: -1 or 1. */
internal fun markShakeLook(seconds: Float): Float = if (sin(SHAKE_FLICK * seconds) > 0f) 1f else -1f

/** A hop is a throw: up at 330 a second against a pull of 1500, so it is back down after 0.44 s. */
private const val HOP_LAUNCH = 330f
private const val HOP_PULL = 750f
internal const val MARK_HOP_S = HOP_LAUNCH / HOP_PULL

/** How far a hop has it off the ground [seconds] in, in the prototype's own units (36 at the top). */
internal fun markHop(seconds: Float): Float {
    if (seconds <= 0f || seconds >= MARK_HOP_S) return 0f
    return HOP_LAUNCH * seconds - HOP_PULL * seconds * seconds
}
