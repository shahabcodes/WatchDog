package com.shahaabapps.core.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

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
