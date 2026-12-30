package com.shahaabapps.watchdog.feature.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.watchdog.feature.guide.AppGuidePrefs
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.min

/*
 * "Show me how": a finger drawn over the hour bars that presses a bar, pulls
 * along the row and lets go, twice, then is gone. The bars under it show what
 * such a pull would do, worked out by the same maths as a real finger, but
 * nothing is handed to the page: the times being edited stay as they are.
 */

/** One press, pull and let go lasts this long. */
internal const val DEMO_LOOP_MS = 2100

/** The finger shows the pull this many times, then goes. */
internal const val DEMO_LOOPS = 2

/** The finger comes down this far along the row, and lets go this far along it. */
internal const val DEMO_FROM = 0.12f
internal const val DEMO_TO = 0.62f

/** How far down the bars the finger is: on the second row. */
internal const val DEMO_DOWN = 0.42f

// The parts of one loop, as shares of it.
private const val FADE_IN_END = 0.12f
private const val PRESS_FROM = 0.1f
private const val PRESS_TO = 0.22f
private const val MOVE_FROM = 0.24f
private const val MOVE_TO = 0.7f
private const val LIFT_FROM = 0.74f
private const val LIFT_TO = 0.82f
private const val FADE_OUT_FROM = 0.86f

/** Pressed at least this hard, the finger holds the bars. */
private const val HOLDS = 0.5f

// The smooth step x²(3 − 2x).
private const val SMOOTH_A = 3f
private const val SMOOTH_B = 2f

/** The finger is drawn a little large in the air and smaller when it presses. */
private const val SCALE_UP = 1.18f
private const val SCALE_PRESS = 0.3f

private val FINGER = Color(0x5714213D)
private val HALO = Color(0x99FFD36B)
private val FINGER_RADIUS = 25.dp
private val FINGER_EDGE = 3.dp
private val HALO_SPREAD = 13.dp

/**
 * The finger at one moment of a loop: [along] is how far it got from where it
 * came down to where it lets go, [alpha] how visible it is, [press] how hard it
 * presses, each 0 to 1.
 */
internal data class DemoFrame(val along: Float, val alpha: Float, val press: Float) {
    val holds: Boolean get() = press >= HOLDS
}

/** How far [at] is between [from] and [to], kept to 0..1. */
private fun ramp(at: Float, from: Float, to: Float): Float = ((at - from) / (to - from)).coerceIn(0f, 1f)

private fun smooth(x: Float): Float = x * x * (SMOOTH_A - SMOOTH_B * x)

/** The finger [share] of the way through one loop: it fades in, presses, pulls, lets go and fades out. */
internal fun demoFrame(share: Float): DemoFrame {
    val k = share.coerceIn(0f, 1f)
    return DemoFrame(
        along = smooth(ramp(k, MOVE_FROM, MOVE_TO)),
        alpha = min(ramp(k, 0f, FADE_IN_END), 1f - ramp(k, FADE_OUT_FROM, 1f)),
        press = smooth(ramp(k, PRESS_FROM, PRESS_TO)) * (1f - smooth(ramp(k, LIFT_FROM, LIFT_TO))),
    )
}

/** The share of its loop the demo is at, [loops] loops after it began; null once every loop is done. */
internal fun demoShare(loops: Float): Float? = if (loops < 0f || loops >= DEMO_LOOPS) null else loops - floor(loops)

/** Where the finger is across bars [width] wide. Right-to-left it starts from the right, as the rows do. */
internal fun demoX(along: Float, width: Float, rtl: Boolean): Float {
    val across = (DEMO_FROM + (DEMO_TO - DEMO_FROM) * along) * width
    return if (rtl) width - across else across
}

/**
 * The window the bars show while the demo's finger holds them: what a real pull
 * from where it came down to [x] would give for [start] to [end]. Null when the
 * finger is not holding, so the bars show the window as it is.
 */
internal fun demoWindow(frame: DemoFrame, size: Pair<Float, Float>, rtl: Boolean, start: Int, end: Int): Pair<Int, Int>? {
    if (!frame.holds) return null
    val (width, height) = size
    val y = DEMO_DOWN * height
    val grab = grabAt(cellAt(demoX(0f, width, rtl), y, width, height, rtl), start, end)
    return pulled(grab, cellAt(demoX(frame.along, width, rtl), y, width, height, rtl), start to end)
}

/** The end of the window the demo's finger takes hold of. */
internal fun demoPull(size: Pair<Float, Float>, rtl: Boolean, start: Int, end: Int): Pull =
    grabAt(cellAt(demoX(0f, size.first, rtl), DEMO_DOWN * size.second, size.first, size.second, rtl), start, end).pull

/** The pages whose bars show the finger by themselves once, as the phone remembers them. */
internal const val DEMO_PAGE_BEDTIME = "bedtime"
internal const val DEMO_PAGE_SCHOOL = "school"
internal const val DEMO_PAGE_APP = "app"

/** A page stands this long, untouched, before the finger comes by itself. */
internal const val DEMO_WAIT_MS = 1_500L

/**
 * Whether the finger plays by itself: only the first time the page is seen ([seen] is the phone's memory of it),
 * while its bars are on the page and nothing has been touched yet ([ready]), never with animations removed in
 * the phone's settings ([still]) and not over a guide that is walking through the page ([guideRunning]).
 */
internal fun demoPlaysByItself(seen: Boolean, still: Boolean, ready: Boolean, guideRunning: Boolean): Boolean =
    !seen && !still && ready && !guideRunning

/**
 * Plays "Show me how" by itself the first time [page] is seen on this phone: once the bars have stood there
 * [ready] for a moment it calls [play], and remembers that it did. "Show me how" plays it again at any time.
 */
@Composable
internal fun DemoOnFirstVisit(page: String, ready: Boolean, play: () -> Unit) {
    val context = LocalContext.current
    val still = rememberReducedMotion()
    val guideRunning = LocalTour.current?.active == true
    val start by rememberUpdatedState(play)
    LaunchedEffect(page, ready, still, guideRunning) {
        val prefs = AppGuidePrefs(context)
        if (!demoPlaysByItself(prefs.hoursDemoSeen(page), still, ready, guideRunning)) return@LaunchedEffect
        delay(DEMO_WAIT_MS)
        prefs.markHoursDemoSeen(page)
        start()
    }
}

/**
 * Runs the demo while [playing]: gives the loops gone so far, and calls [onEnd]
 * when the last one is done. Null while it is not playing.
 */
@Composable
internal fun rememberDemoShare(playing: Boolean, onEnd: () -> Unit): Float? {
    val loops = remember { Animatable(0f) }
    val end by rememberUpdatedState(onEnd)
    LaunchedEffect(playing) {
        loops.snapTo(0f)
        if (playing) {
            loops.animateTo(DEMO_LOOPS.toFloat(), tween(DEMO_LOOPS * DEMO_LOOP_MS, easing = LinearEasing))
            end()
        }
    }
    return if (playing) demoShare(loops.value) else null
}

/** The finger: a round grey mark with a white edge, and a gold ring that grows as it presses. Never mirrored. */
@Composable
internal fun DemoFinger(frame: DemoFrame, rtl: Boolean, trackMiddle: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier.clearAndSetSemantics { }) {
        val row = rowAt(DEMO_DOWN * size.height, size.height)
        val at = Offset(demoX(frame.along, size.width, rtl), row * size.height / ROWS + trackMiddle())
        val radius = FINGER_RADIUS.toPx() * (SCALE_UP - frame.press * SCALE_PRESS)
        val edge = FINGER_EDGE.toPx()
        val halo = HALO_SPREAD.toPx() * frame.press
        if (halo > 0f) drawCircle(HALO, radius + halo / 2, at, alpha = frame.alpha, style = Stroke(halo))
        drawCircle(FINGER, radius, at, alpha = frame.alpha)
        drawCircle(Color.White, radius - edge / 2, at, alpha = frame.alpha, style = Stroke(edge))
    }
}
