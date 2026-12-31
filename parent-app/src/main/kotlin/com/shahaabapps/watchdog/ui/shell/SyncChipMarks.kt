package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The moving parts of the sync chip. Each one stands still when the phone asks
 * for reduced motion: the caller passes [moving] = false.
 */

/** A small square standing on its corner that turns over and over: something is on its way. */
@Composable
internal fun TurningSquare(color: Color, moving: Boolean, modifier: Modifier = Modifier) {
    val turn = rememberInfiniteTransition(label = "syncSquare")
    val angle by turn.animateFloat(
        initialValue = ON_CORNER,
        targetValue = if (moving) ON_CORNER + HALF_TURN else ON_CORNER,
        animationSpec = infiniteRepeatable(tween(TURN_MS, easing = TURN), RepeatMode.Restart),
        label = "angle",
    )
    Box(
        modifier
            .padding(3.dp)
            .size(18.dp)
            .graphicsLayer { rotationZ = angle }
            .clip(RoundedCornerShape(3.dp))
            .background(color),
    )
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

/** How the square turns: from corner to corner, half way round each time. */
private const val ON_CORNER = 45f
private const val HALF_TURN = 180f
private const val TURN_MS = 1_100
private val TURN = CubicBezierEasing(0.6f, 0f, 0.3f, 1f)

private const val TICK_MS = 260
private const val TICK_AFTER_MS = 120L
private const val TICK_STROKE = 0.13f
private const val TICK_X0 = 0.28f
private const val TICK_Y0 = 0.52f
private const val TICK_X1 = 0.44f
private const val TICK_Y1 = 0.67f
private const val TICK_X2 = 0.72f
private const val TICK_Y2 = 0.36f
