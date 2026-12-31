package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * A small square standing on its corner that turns over and over: something is on its way.
 * It stands still when the phone asks for reduced motion: the caller passes [moving] = false.
 */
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

/** How the square turns: from corner to corner, half way round each time. */
private const val ON_CORNER = 45f
private const val HALF_TURN = 180f
private const val TURN_MS = 1_100
private val TURN = CubicBezierEasing(0.6f, 0f, 0.3f, 1f)
