package com.shahaabapps.watchdog.feature.home

import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import kotlin.math.abs

// The picture at the top of the Ring sheet while a phone rings: a large bell hanging on a thin
// line, swinging, with two amber squares on their corners spreading out behind it.

/** A bell on its line: where it hangs now, and how fast it is swinging. */
@Stable
private class BellSwing {
    /** How far it hangs from straight down; 1 is about 57 degrees. */
    var angle by mutableFloatStateOf(0f)
        private set
    private var speed = 0f

    /** A tap gives it a push. */
    fun push() {
        speed = PUSH
    }

    /** Swings it frame by frame; while it [rings] it is kept going, otherwise it comes to rest. */
    suspend fun swing(rings: Boolean) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / NANOS_PER_SECOND).coerceAtMost(LONGEST_STEP)
            last = now
            if (rings && abs(angle) < KEPT_GOING_UNDER) speed += (if (speed < 0f) -1f else 1f) * dt * KEEP_GOING
            speed += (-angle * PULL_BACK - speed * SLOWING) * dt
            angle += speed * dt
        }
    }
}

/**
 * The swinging bell and the squares spreading behind it, while [ringing]. A tap on the bell pushes it.
 * With reduced motion the bell hangs still and nothing spreads. It is a picture: the words under it say what rings.
 */
@Composable
internal fun RingingBell(ringing: Boolean, modifier: Modifier = Modifier) {
    val still = rememberReducedMotion()
    val bell = remember { BellSwing() }
    if (!still) LaunchedEffect(ringing) { bell.swing(ringing) }
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = LINE_ALPHA)
    Box(modifier.fillMaxWidth().height(BLOCK_HEIGHT).clearAndSetSemantics { }, contentAlignment = Alignment.TopCenter) {
        if (ringing && !still) {
            Wave(startMs = 0)
            Wave(startMs = WAVE_MS / 2)
        }
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .padding(top = BELL_FROM)
                .size(BELL_WIDTH, BELL_HEIGHT)
                .graphicsLayer {
                    // It hangs from the middle of its top edge.
                    transformOrigin = TransformOrigin(HALF, 0f)
                    rotationZ = bell.angle * DEGREES
                }
                .drawBehind {
                    val wide = LINE_WIDTH.toPx()
                    drawRect(line, Offset((size.width - wide) / 2f, -LINE_ABOVE.toPx()), Size(wide, LINE_LENGTH.toPx()))
                }
                .pointerInput(bell) { detectTapGestures { bell.push() } },
        ) {
            Icon(OkIcons.Bell, contentDescription = null, tint = AppTheme.colors.destructive, modifier = Modifier.size(BELL_SIZE))
        }
    }
}

/** One amber square on its corner, growing from small to a little past the bell and fading as it goes, over and over. */
@Composable
private fun Wave(startMs: Int) {
    val spread by rememberInfiniteTransition(label = "ringWave").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WAVE_MS, easing = EaseOut), RepeatMode.Restart, StartOffset(startMs)),
        label = "spread",
    )
    Box(
        Modifier
            .padding(top = WAVE_FROM)
            .size(WAVE_SIZE)
            .graphicsLayer {
                rotationZ = WAVE_TURN
                scaleX = WAVE_SMALL + (WAVE_BIG - WAVE_SMALL) * spread
                scaleY = scaleX
                alpha = WAVE_ALPHA * (1f - spread)
            }
            .border(5.dp, WAVE_COLOR, RoundedCornerShape(WAVE_CORNER)),
    )
}

/** The room the picture takes, and where the bell and the squares stand in it. */
private val BLOCK_HEIGHT = 216.dp
private val BELL_FROM = 10.dp
private val BELL_WIDTH = 170.dp
private val BELL_HEIGHT = 190.dp
private val BELL_SIZE = 156.dp
private val LINE_WIDTH = 2.5.dp
private val LINE_ABOVE = 40.dp
private val LINE_LENGTH = 72.dp
private const val LINE_ALPHA = 0.6f
private const val HALF = 0.5f

private val WAVE_FROM = 22.dp
private val WAVE_SIZE = 190.dp
private val WAVE_CORNER = 42.dp
private val WAVE_COLOR = Color(0xFFFFB01F)
private const val WAVE_MS = 1400
private const val WAVE_TURN = 45f
private const val WAVE_SMALL = 0.4f
private const val WAVE_BIG = 1.2f
private const val WAVE_ALPHA = 0.9f

/** The swing: how hard it is pulled back to straight down, how it slows, how it is kept going while it rings, and a tap's push. */
private const val PULL_BACK = 62f
private const val SLOWING = 0.9f
private const val KEEP_GOING = 26f
private const val KEPT_GOING_UNDER = 0.3f
private const val PUSH = 6f
private const val DEGREES = 57.3f
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val LONGEST_STEP = 0.05f
