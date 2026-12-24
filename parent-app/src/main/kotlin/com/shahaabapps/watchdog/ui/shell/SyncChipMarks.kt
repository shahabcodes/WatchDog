package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * The moving parts of the sync chip. Each one stands still when the phone asks
 * for reduced motion: the caller passes [moving] = false.
 */

/** Two arcs chasing each other round a circle, stretching and shrinking as they go. */
@Composable
internal fun SyncingArcs(color: Color, moving: Boolean, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val turn = rememberInfiniteTransition(label = "syncArcs")
    val angle by turn.animateFloat(
        initialValue = 0f,
        targetValue = if (moving) FULL_TURN else 0f,
        animationSpec = infiniteRepeatable(tween(TURN_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "angle",
    )
    val sweep by turn.animateFloat(
        initialValue = if (moving) ARC_SHORT else ARC_LONG,
        targetValue = ARC_LONG,
        animationSpec = infiniteRepeatable(tween(STRETCH_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sweep",
    )
    Canvas(modifier.size(size)) {
        val stroke = this.size.minDimension * ARC_STROKE
        val box = Size(this.size.width - stroke, this.size.height - stroke)
        val corner = Offset(stroke / 2f, stroke / 2f)
        rotate(angle) {
            for (start in listOf(0f, HALF_TURN)) {
                drawArc(color, start, sweep, false, corner, box, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
    }
}

/** Three dots after "Syncing" that rise and fall one after the other. */
@Composable
internal fun SyncingDots(color: Color, moving: Boolean, modifier: Modifier = Modifier) {
    val wave = rememberInfiniteTransition(label = "syncDots")
    val phase by wave.animateFloat(
        initialValue = 0f,
        targetValue = if (moving) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(DOTS_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier.size(width = 14.dp, height = 12.dp)) {
        val radius = size.width / DOT_SLOTS / 2f
        repeat(DOT_COUNT) { i ->
            // Each dot is a third of a beat behind the one before it.
            val lift = if (moving) dotLift(phase - i * DOT_LAG) else 0f
            drawCircle(
                color = color.copy(alpha = DOT_REST_ALPHA + (1f - DOT_REST_ALPHA) * lift),
                radius = radius,
                center = Offset(
                    x = radius + i * (size.width - 2 * radius) / (DOT_COUNT - 1),
                    y = size.height - radius - lift * (size.height - 2 * radius) * DOT_RISE,
                ),
            )
        }
    }
}

/** How far up a dot is, 0–1, at [phase] of the beat: up and down in the first half, resting in the second. */
internal fun dotLift(phase: Float): Float {
    val t = ((phase % 1f) + 1f) % 1f
    return if (t < DOT_ACTIVE) sin(t / DOT_ACTIVE * PI).toFloat() else 0f
}

/** A filled circle that pops in, then a tick that draws itself across it. */
@Composable
internal fun SyncedTick(color: Color, moving: Boolean, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val pop = remember { Animatable(if (moving) 0f else 1f) }
    val draw = remember { Animatable(if (moving) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!moving) return@LaunchedEffect
        // Together, the tick a beat behind: a spring takes about a second to
        // come fully to rest, and waiting for that left a bare green dot.
        launch { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
        delay(TICK_AFTER_MS)
        draw.animateTo(1f, tween(TICK_MS, easing = FastOutSlowInEasing))
    }
    val whole = remember { Path() }
    val drawn = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        drawCircle(color, radius = s / 2f * pop.value)
        whole.reset()
        whole.moveTo(s * TICK_X0, s * TICK_Y0)
        whole.lineTo(s * TICK_X1, s * TICK_Y1)
        whole.lineTo(s * TICK_X2, s * TICK_Y2)
        measure.setPath(whole, false)
        drawn.reset()
        measure.getSegment(0f, measure.length * draw.value, drawn, true)
        drawPath(drawn, Color.White, style = Stroke(s * TICK_STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * A soft band of [color] that travels left to right across the chip while it is
 * sending, so the whole chip reads as busy and not only its small icon.
 */
@Composable
internal fun Modifier.syncSweep(color: Color, on: Boolean): Modifier {
    val travel = rememberInfiniteTransition(label = "syncSweep")
    val at by travel.animateFloat(
        initialValue = 0f,
        targetValue = if (on) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(SWEEP_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "at",
    )
    if (!on) return this
    return drawWithContent {
        val band = size.width * SWEEP_WIDTH
        val left = -band + (size.width + band) * at
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, color.copy(alpha = SWEEP_ALPHA), Color.Transparent),
                startX = left,
                endX = left + band,
            ),
            cornerRadius = CornerRadius(size.height / 2f),
        )
        drawContent()
    }
}

private const val FULL_TURN = 360f
private const val HALF_TURN = 180f
private const val TURN_MS = 1_100
private const val STRETCH_MS = 650
private const val ARC_SHORT = 35f
private const val ARC_LONG = 140f
private const val ARC_STROKE = 0.15f

private const val DOTS_MS = 1_050
private const val DOT_COUNT = 3
private const val DOT_SLOTS = 4.2f
private const val DOT_LAG = 0.16f
private const val DOT_ACTIVE = 0.5f
private const val DOT_RISE = 0.55f
private const val DOT_REST_ALPHA = 0.35f

private const val TICK_MS = 260
private const val TICK_AFTER_MS = 120L
private const val TICK_STROKE = 0.13f
private const val TICK_X0 = 0.28f
private const val TICK_Y0 = 0.52f
private const val TICK_X1 = 0.44f
private const val TICK_Y1 = 0.67f
private const val TICK_X2 = 0.72f
private const val TICK_Y2 = 0.36f

private const val SWEEP_MS = 1_400
private const val SWEEP_WIDTH = 0.6f
private const val SWEEP_ALPHA = 0.14f
