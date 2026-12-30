package com.shahaabapps.watchdog.feature.security

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// "Add a second key": the key lies on the sheet and can be dragged up to its empty place on the
// sky, or the button sends it there. Either way it only asks for the same thing the button asks.

/** The key goes to its place in 0.52 s, and the page moves on 0.76 s after it set off. */
private const val KEY_FLY_MS = 520
private const val KEY_REST_MS = 240L
private const val KEY_BACK_MS = 420
private val KEY_FLY = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val KEY_BACK = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)

/** Let go within this of its place, the key goes in; held, it is this much bigger and leans this far at most. */
private val KEY_NEAR = 74.dp
private const val KEY_HELD_SCALE = 1.15f
private const val KEY_LEAN_MOST = 34f
private const val KEY_LEAN_PER_PX = 0.12f
private val KEY_SIZE = 52.dp
private val KEY_AMBER = Color(0xFFFFB01F)
private val KEY_INK = Color(0xFF14213D)

/** Where the second key is: at home on the sheet, under a finger, on its way, or in its place. */
@Stable
internal class SecondKey {
    /** The middle of the key's home on the sheet, of its place on the sky, and the corner of the layer it is drawn on: in the window. */
    var home by mutableStateOf(Offset.Unspecified)
    var slot by mutableStateOf(Offset.Unspecified)
    var origin by mutableStateOf(Offset.Zero)

    /** How far from home it is. */
    val moved = Animatable(Offset.Zero, Offset.VectorConverter)
    var held by mutableStateOf(false)

    /** It is going to its place, or is in it: nothing else can be pressed. */
    var sent by mutableStateOf(false)
    var placed by mutableStateOf(false)

    /** It is drawn over the page instead of in its home. */
    val away: Boolean get() = held || sent || moved.value != Offset.Zero

    /** Whether it is within [reach] of its place. */
    fun near(reach: Float): Boolean =
        slot.isSpecified && home.isSpecified && (home + moved.value - slot).getDistance() < reach

    /** Flies to its place, rests there a moment, then [then] is told; afterwards it is back home for the next time. */
    suspend fun place(still: Boolean, then: () -> Unit) {
        if (sent) return
        sent = true
        held = false
        if (!still && slot.isSpecified && home.isSpecified) {
            moved.animateTo(slot - home, tween(KEY_FLY_MS, easing = KEY_FLY))
            placed = true
            delay(KEY_REST_MS)
        }
        then()
        delay(KEY_REST_MS)
        placed = false
        sent = false
        moved.snapTo(Offset.Zero)
    }

    /** Let go away from its place: it springs back home. */
    suspend fun goHome() {
        held = false
        moved.animateTo(Offset.Zero, tween(KEY_BACK_MS, easing = KEY_BACK))
    }
}

/** The key as it is drawn: a round amber badge. */
@Composable
private fun KeyBadge(modifier: Modifier = Modifier) {
    Box(modifier.size(KEY_SIZE).clip(CircleShape).background(KEY_AMBER), contentAlignment = Alignment.Center) {
        Icon(OkIcons.Key, contentDescription = null, tint = KEY_INK, modifier = Modifier.size(26.dp))
    }
}

/**
 * The key at home on the sheet with "Drag it up to its place / or press the button". Dragged to
 * within reach of its place and let go, it goes in and [onPlaced] is told: the same as the button.
 * Not shown under reduced motion, where the button alone does it.
 */
@Composable
internal fun SecondKeyRow(key: SecondKey, onPlaced: () -> Unit) {
    if (rememberReducedMotion()) return
    val scope = rememberCoroutineScope()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        // The button under it does the same for a screen reader.
        modifier = Modifier.rise().clearAndSetSemantics { },
    ) {
        KeyBadge(
            Modifier
                .onGloballyPositioned { key.home = it.centreInWindow() }
                .graphicsLayer { alpha = if (key.away) 0f else 1f }
                .pointerInput(key) {
                    detectDragGestures(
                        onDragStart = { if (!key.sent) key.held = true },
                        onDragEnd = {
                            scope.launch { if (key.near(KEY_NEAR.toPx())) key.place(still = false, then = onPlaced) else key.goHome() }
                        },
                        onDragCancel = { scope.launch { key.goHome() } },
                    ) { change, by ->
                        change.consume()
                        if (key.held) scope.launch { key.moved.snapTo(key.moved.value + by) }
                    }
                },
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(str(R.string.qi_drag_it_up_to_its_place), style = OkType.label, color = MaterialTheme.colorScheme.onBackground)
            Text(str(R.string.qi_or_press_the_button), style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
    }
}

/** The key while it is away from home, drawn over the whole page so the sheet's edge does not cut it. */
@Composable
internal fun BoxScope.SecondKeyLayer(key: SecondKey) {
    Box(Modifier.fillMaxSize().onGloballyPositioned { key.origin = it.positionInWindow() }) {
        if (key.away && !key.placed && key.home.isSpecified) {
            val big by animateFloatAsState(if (key.held || key.sent) KEY_HELD_SCALE else 1f, label = "secondKey")
            KeyBadge(
                Modifier
                    .offset {
                        val at = key.home + key.moved.value - key.origin
                        val half = KEY_SIZE.toPx() / 2f
                        IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt())
                    }
                    .graphicsLayer {
                        scaleX = big
                        scaleY = big
                        // It leans the way it is carried.
                        rotationZ = (key.moved.value.x * KEY_LEAN_PER_PX).coerceIn(-KEY_LEAN_MOST, KEY_LEAN_MOST)
                    },
            )
        }
    }
}
