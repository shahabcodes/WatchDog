package com.shahaabapps.core.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// The design's motion: short moves that land with a slight overshoot.

/** Content rising into place. */
val RiseEasing = CubicBezierEasing(0.2f, 1.05f, 0.4f, 1f)

/** A letter rising into a title. */
val LetterEasing = CubicBezierEasing(0.2f, 1.2f, 0.4f, 1f)

/** A small thing popping in: a tick, a chip, a dot. */
val PopEasing = CubicBezierEasing(0.3f, 1.8f, 0.5f, 1f)

/** A bigger thing settling: a switch, a tile, a button changing shape. */
val SettleEasing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)

private const val RISE_MS = 550
private const val RISE_STEP_MS = 50
private const val RISE_LAST_STEP = 4
private val RISE_FROM = 24.dp

/**
 * Hands each part of a page its turn to rise: the first at once, the next 50 ms later, up to
 * 200 ms. A part that shows up later (a line saying what is wrong) rises straight away.
 */
class RiseClock {
    private var next = 0
    private val born = SystemClock.uptimeMillis()

    fun nextDelay(): Int {
        val planned = minOf(next++, RISE_LAST_STEP) * RISE_STEP_MS
        return (planned - (SystemClock.uptimeMillis() - born)).coerceAtLeast(0L).toInt()
    }
}

val LocalRiseClock = staticCompositionLocalOf<RiseClock?> { null }

/** A page whose parts rise in one after another each time [page] changes. Still under reduced motion. */
@Composable
fun RisingPage(page: Any?, content: @Composable () -> Unit) {
    val reduced = rememberReducedMotion()
    key(page) {
        val clock = remember(reduced) { if (reduced) null else RiseClock() }
        CompositionLocalProvider(LocalRiseClock provides clock, content = content)
    }
}

/** One part of a [RisingPage]: it comes up 24 dp and fades in. Does nothing outside one. */
@Composable
fun Modifier.rise(): Modifier {
    val clock = LocalRiseClock.current ?: return this
    val delay = remember(clock) { clock.nextDelay() }
    val shown = remember(clock) { Animatable(0f) }
    LaunchedEffect(clock) { shown.animateTo(1f, tween(RISE_MS, delay, RiseEasing)) }
    return graphicsLayer {
        translationY = (1f - shown.value) * RISE_FROM.toPx()
        alpha = shown.value.coerceIn(0f, 1f)
    }
}

private const val SHAKE_MS = 500

/** Shakes side to side, as a head saying no, each time [wrong] turns true or [again] changes while it is. */
@Composable
fun Modifier.shakeWhen(wrong: Boolean, again: Any? = null): Modifier {
    if (rememberReducedMotion()) return this
    val x = remember { Animatable(0f) }
    LaunchedEffect(wrong, again) {
        if (!wrong) return@LaunchedEffect
        x.snapTo(0f)
        x.animateTo(
            0f,
            keyframes {
                durationMillis = SHAKE_MS
                -9f at 75
                8f at 175
                -6f at 275
                4f at 375
            },
        )
    }
    return graphicsLayer { translationX = x.value * density }
}

private const val LETTER_MS = 500
private const val LETTER_STEP_MS = 22
private const val LETTER_START_MS = 120
private const val LETTER_DROP_EM = 0.55f
private const val LETTER_TILT = 7f

/**
 * A title whose letters rise into place one after another, each a little tilted, and again
 * whenever [text] changes. It is one ordinary text underneath: it wraps, reads and is found as one.
 */
@Composable
fun RisingLetters(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    startMs: Int = LETTER_START_MS,
    stepMs: Int = LETTER_STEP_MS,
) {
    val moving = LocalRiseClock.current != null
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val clock = remember(text) { Animatable(if (moving) 0f else Float.MAX_VALUE) }
    if (moving) {
        LaunchedEffect(text) {
            val total = startMs + stepMs * text.length + LETTER_MS
            clock.animateTo(total.toFloat(), tween(total, easing = LinearEasing))
            clock.snapTo(Float.MAX_VALUE)
        }
    }
    Box(modifier) {
        Text(
            text,
            style = style,
            color = color,
            textAlign = textAlign,
            onTextLayout = { layout = it },
            modifier = Modifier.drawWithContent {
                val now = clock.value
                val lines = layout
                if (now == Float.MAX_VALUE || lines == null || lines.layoutInput.text.length != text.length) {
                    // Before the first measure nothing is drawn, so the title never flashes whole.
                    if (now == Float.MAX_VALUE) drawContent()
                    return@drawWithContent
                }
                val drop = style.fontSize.toPx() * LETTER_DROP_EM
                for (i in text.indices) {
                    val t = ((now - startMs - i * stepMs) / LETTER_MS).coerceIn(0f, 1f)
                    if (t <= 0f || text[i].isWhitespace()) continue
                    val box = lines.getBoundingBox(i)
                    val eased = LetterEasing.transform(t)
                    drawIntoCanvas { canvas ->
                        val paint = Paint().apply { alpha = t.coerceIn(0f, 1f) }
                        canvas.saveLayer(Rect(0f, -drop, size.width, size.height + 2 * drop), paint)
                        translate(top = (1f - eased) * drop) {
                            rotate((1f - eased) * LETTER_TILT, pivot = box.center) {
                                clipRect(box.left, box.top, box.right, box.bottom) { this@drawWithContent.drawContent() }
                            }
                        }
                        canvas.restore()
                    }
                }
            },
        )
    }
}

// Typing a code: a number pops as it lands, the box that waits breathes, a right code turns green box by box.

private const val POP_MS = 220
private const val POP_FROM = 0.86f

/**
 * Pops a little, as a number landing in its box, each time [landed] becomes something new.
 * Not for what is already there when it is first drawn, and not when it is taken away.
 */
@Composable
fun Modifier.popWhen(landed: Any?, from: Float = POP_FROM): Modifier {
    if (rememberReducedMotion()) return this
    val size = remember { Animatable(1f) }
    val seen = remember { arrayOf(landed) }
    LaunchedEffect(landed) {
        val fresh = landed != null && landed != seen[0]
        seen[0] = landed
        if (!fresh) return@LaunchedEffect
        size.snapTo(from)
        size.animateTo(1f, tween(POP_MS, easing = PopEasing))
    }
    return graphicsLayer {
        scaleX = size.value
        scaleY = size.value
    }
}

private const val BREATH_MS = 800

/** How faint the breathing edge is at its faintest. */
private const val BREATH_REST = 0.4f

/**
 * The slow breath of the box that waits for the next number: 0 to 1 and back, for as long as it is
 * [active]. It rests at 0 when it is not, and stays at 1 under reduced motion.
 */
@Composable
fun waitingBreath(active: Boolean): State<Float> {
    val still = rememberReducedMotion()
    if (!active || still) return rememberUpdatedState(if (active) 1f else 0f)
    return rememberInfiniteTransition(label = "waiting").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BREATH_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
}

/** An edge drawn inside a box's rim that fades and returns with [breath]: [color], [width] wide, on [corner] corners. */
fun Modifier.breathingEdge(breath: State<Float>, color: Color, width: Dp, corner: Dp): Modifier = drawWithContent {
    drawContent()
    val stroke = width.toPx()
    val inset = stroke / 2
    drawRoundRect(
        color = color.copy(alpha = color.alpha * (BREATH_REST + (1f - BREATH_REST) * breath.value.coerceIn(0f, 1f))),
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius((corner.toPx() - inset).coerceAtLeast(0f)),
        style = Stroke(stroke),
    )
}

private const val GOOD_MS = 200
private const val GOOD_STEP_MS = 45
private const val GOOD_REST_MS = 140

/**
 * How far box number [index] has turned to the good colour once the code is [good]: 0 to 1, each box
 * a moment after the one before it. All at once under reduced motion, and when it is taken back.
 */
@Composable
fun goodTurn(good: Boolean, index: Int): State<Float> = animateFloatAsState(
    targetValue = if (good) 1f else 0f,
    animationSpec = if (good && !rememberReducedMotion()) tween(GOOD_MS, index * GOOD_STEP_MS, FastOutSlowInEasing) else snap(),
    label = "goodTurn",
)

/** How long [boxes] boxes take to turn good one after another, with a moment to see them. */
fun goodWaveMillis(boxes: Int): Int = GOOD_MS + GOOD_STEP_MS * (boxes - 1).coerceAtLeast(0) + GOOD_REST_MS

private class Kept<T>(val value: T)

private class Lingering<T>(var last: T) {
    var kept: Kept<T>? by mutableStateOf(null)
}

/**
 * [now], except that for [ms] after it changes it stays what it was, when [linger] says the change is
 * one to dwell on: a code that was right, before its page goes. With [done] it stays only until what
 * it dwells on is over ([done] says so) and [restMs] more, and never longer than [ms]. It never
 * dwells under reduced motion.
 */
@Composable
fun <T> lingering(now: T, ms: Int, done: (() -> Boolean)? = null, restMs: Int = 0, linger: (from: T, to: T) -> Boolean): T {
    val still = rememberReducedMotion()
    val hold = remember { Lingering(now) }
    if (now != hold.last) {
        if (!still && hold.kept == null && linger(hold.last, now)) hold.kept = Kept(hold.last)
        hold.last = now
    }
    val kept = hold.kept
    val over by rememberUpdatedState(done)
    LaunchedEffect(kept) {
        if (kept != null) {
            withTimeoutOrNull(ms.toLong()) {
                if (over == null) {
                    delay(ms.toLong())
                } else {
                    snapshotFlow { over?.invoke() == true }.first { it }
                    delay(restMs.toLong())
                }
            }
            hold.kept = null
        }
    }
    return if (kept != null) kept.value else now
}
