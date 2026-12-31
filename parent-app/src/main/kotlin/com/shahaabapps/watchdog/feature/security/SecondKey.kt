package com.shahaabapps.watchdog.feature.security

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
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
import androidx.compose.ui.unit.sp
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

/** The key goes to its place in 0.52 s, and the page moves on 0.76 s after it is in. */
private const val KEY_FLY_MS = 520
private const val KEY_REST_MS = 760L
private const val KEY_BACK_MS = 420
private val KEY_FLY = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val KEY_BACK = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)

/** Its way there: from a lean of 20 degrees over the top of an arc, where it is biggest and leans the other way. */
private const val FLY_TOP = 0.6f
private const val FLY_LEAN = 20f
private const val FLY_LEAN_TOP = -12f
private const val FLY_GROWS = 0.15f
private const val FLY_SAG = 0.25f
private val FLY_ASIDE = 30.dp
private val FLY_OVER = 10.dp

/** Within this of its place the key is drawn towards it, and let go there it goes in. */
internal val KEY_NEAR = 74.dp
private const val KEY_DRAWN_IN = 0.25f

/** Held, the key rides above the finger and leans the way it is carried. */
private val KEY_ABOVE_FINGER = 40.dp
private const val KEY_LEAN = 14f
private const val KEY_LEAN_MOST = 34f
private const val KEY_LEAN_PER_DP = 1.4f
private const val KEY_LEAN_FOLLOWS = 0.3f

private val KEY_BADGE = 66.dp
private val KEY_BADGE_SHAPE = RoundedCornerShape(20.dp)
private val KEY_ICON = 40.dp
private val KEY_ORANGE = Color(0xFFC77700)

/** The key at home gives a little hop every 2.4 s. */
private const val HOP_MS = 2400
private const val HOP_FROM = 0.7f
private const val HOP_TOP = 0.8f
private const val HOP_DOWN = 0.9f
private const val HOP_UP = -7f
private const val HOP_LEAN = -5f
private const val HOP_DIP = 1f
private const val HOP_DIP_LEAN = 2f

/** The row once its key is in its place: almost gone, but still there. */
private const val ROW_GONE = 0.25f

/** Where the second key is: at home on the sheet, under a finger, on its way, or in its place. */
@Stable
internal class SecondKey {
    /** The middle of the key's home on the sheet, of its place on the sky, and the corner of the layer it is drawn on: in the window. */
    var home by mutableStateOf(Offset.Unspecified)
    var slot by mutableStateOf(Offset.Unspecified)
    var origin by mutableStateOf(Offset.Zero)

    /** How far from home it is, how far it leans, and how much bigger it is. */
    var moved by mutableStateOf(Offset.Zero)
        private set
    var lean by mutableFloatStateOf(0f)
        private set
    var grown by mutableFloatStateOf(1f)
        private set
    var held by mutableStateOf(false)
        private set

    /** It is going to its place, or is in it: nothing else can be pressed. */
    var sent by mutableStateOf(false)
        private set
    var placed by mutableStateOf(false)
        private set

    /** It is drawn over the page instead of in its home. */
    val away: Boolean get() = held || sent || moved != Offset.Zero

    private val known: Boolean get() = slot.isSpecified && home.isSpecified

    /** Whether it is within [reach] of its place. */
    fun near(reach: Float): Boolean = known && (home + moved - slot).getDistance() < reach

    /** Where it is drawn, as far from home: near its place it is drawn three quarters of the way in. */
    fun seen(reach: Float): Offset {
        if (sent || !near(reach)) return moved
        val there = slot - home
        return there + (moved - there) * KEY_DRAWN_IN
    }

    /** Picked up: it rides above the finger. */
    fun pickUp(density: Float) {
        if (sent) return
        held = true
        moved = Offset(0f, -KEY_ABOVE_FINGER.value * density)
        lean = KEY_LEAN
    }

    /** Carried [by] so much more. */
    fun carry(by: Offset, reach: Float, density: Float) {
        if (!held) return
        moved += by
        val to = if (near(reach)) 0f else KEY_LEAN + (by.x / density * KEY_LEAN_PER_DP).coerceIn(-KEY_LEAN_MOST, KEY_LEAN_MOST)
        lean += (to - lean) * KEY_LEAN_FOLLOWS
    }

    /** Flies to its place, rests there a moment, then [then] is told; afterwards it is back home for the next time. */
    suspend fun place(still: Boolean, density: Float, then: () -> Unit) {
        if (sent) return
        val from = seen(KEY_NEAR.value * density)
        sent = true
        held = false
        if (!still && known) {
            fly(from, slot - home, density)
            placed = true
            delay(KEY_REST_MS)
        }
        then()
        delay(KEY_REST_MS)
        placed = false
        sent = false
        moved = Offset.Zero
        lean = 0f
    }

    /** The arc from [from] to [to]: over the higher of the two, a little aside, biggest near the top. */
    private suspend fun fly(from: Offset, to: Offset, density: Float) {
        val top = Offset(
            (from.x + to.x) / 2f + FLY_ASIDE.value * density,
            minOf(from.y, to.y) - FLY_OVER.value * density + (from.y - to.y) * FLY_SAG,
        )
        animate(0f, 1f, animationSpec = tween(KEY_FLY_MS, easing = KEY_FLY)) { k, _ ->
            if (k < FLY_TOP) {
                val f = k / FLY_TOP
                moved = from + (top - from) * f
                lean = FLY_LEAN + (FLY_LEAN_TOP - FLY_LEAN) * f
                grown = 1f + FLY_GROWS * f
            } else {
                val f = (k - FLY_TOP) / (1f - FLY_TOP)
                moved = top + (to - top) * f
                lean = FLY_LEAN_TOP * (1f - f)
                grown = 1f + FLY_GROWS * (1f - f)
            }
        }
    }

    /** Let go away from its place: it springs back home. Picked up again on the way, it stays with the finger. */
    suspend fun goHome() {
        if (sent) return
        held = false
        val from = moved
        val leant = lean
        animate(1f, 0f, animationSpec = tween(KEY_BACK_MS, easing = KEY_BACK)) { left, _ ->
            if (!held && !sent) {
                moved = from * left
                lean = leant * left
            }
        }
        if (!held && !sent) moved = Offset.Zero
    }
}

/** The key alone, as it lies at home. */
@Composable
private fun KeyIcon(modifier: Modifier = Modifier) {
    Icon(OkIcons.Key, contentDescription = null, tint = KEY_ORANGE, modifier = modifier.size(KEY_ICON))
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
    val hop by rememberInfiniteTransition(label = "keyHop").animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(HOP_MS, easing = LinearEasing)),
        label = "keyHopAt",
    )
    val here by animateFloatAsState(if (key.placed) ROW_GONE else 1f, label = "keyRow")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        // The button under it does the same for a screen reader.
        modifier = Modifier
            .rise()
            .fillMaxWidth()
            .graphicsLayer { alpha = here }
            .clip(KEY_ROW)
            .background(AppTheme.colors.card)
            .border(1.5.dp, AppTheme.colors.strongLine, KEY_ROW)
            .heightIn(min = 84.dp)
            .padding(horizontal = 18.dp, vertical = 11.dp)
            .clearAndSetSemantics { },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 92.dp, height = 62.dp)
                .onGloballyPositioned { key.home = it.centreInWindow() }
                .pointerInput(key) {
                    val reach = KEY_NEAR.toPx()
                    detectDragGestures(
                        onDragStart = { key.pickUp(density) },
                        onDragEnd = {
                            val goesIn = key.near(reach)
                            if (key.held) {
                                scope.launch { if (goesIn) key.place(still = false, density = density, then = onPlaced) else key.goHome() }
                            }
                        },
                        onDragCancel = { scope.launch { key.goHome() } },
                    ) { change, by ->
                        change.consume()
                        key.carry(by, reach, density)
                    }
                },
        ) {
            KeyIcon(
                Modifier.graphicsLayer {
                    alpha = if (key.away) 0f else 1f
                    val at = keyHop(hop)
                    translationY = at.x.dp.toPx()
                    rotationZ = at.y
                },
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                str(R.string.qi_drag_it_up_to_its_place),
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                str(R.string.qi_or_press_the_button),
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

private val KEY_ROW = RoundedCornerShape(22.dp)

/** The key's hop, [k] of the way through its 2.4 s: how far down it is, in dp, and how far it leans. */
private fun keyHop(k: Float): Offset {
    val up = Offset(HOP_UP, HOP_LEAN)
    val dip = Offset(HOP_DIP, HOP_DIP_LEAN)
    return when {
        k < HOP_FROM -> Offset.Zero
        k < HOP_TOP -> up * ((k - HOP_FROM) / (HOP_TOP - HOP_FROM))
        k < HOP_DOWN -> up + (dip - up) * ((k - HOP_TOP) / (HOP_DOWN - HOP_TOP))
        else -> dip * ((1f - k) / (1f - HOP_DOWN))
    }
}

/** The key while it is away from home, on its white badge, drawn over the whole page so the sheet's edge does not cut it. */
@Composable
internal fun BoxScope.SecondKeyLayer(key: SecondKey) {
    Box(Modifier.fillMaxSize().onGloballyPositioned { key.origin = it.positionInWindow() }, AbsoluteAlignment.TopLeft) {
        if (key.away && !key.placed && key.home.isSpecified) {
            // On its way home it is the bare key again; carried or sent, it rides on a white badge.
            val badge = key.held || key.sent
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    // Placed from the left in every language, as its places were measured.
                    .absoluteOffset {
                        val at = key.home + key.seen(KEY_NEAR.toPx()) - key.origin
                        val half = KEY_BADGE.toPx() / 2f
                        IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt())
                    }
                    .size(KEY_BADGE)
                    .graphicsLayer {
                        scaleX = key.grown
                        scaleY = key.grown
                        rotationZ = key.lean
                        shadowElevation = if (badge) KEY_SHADOW.toPx() else 0f
                        shape = KEY_BADGE_SHAPE
                        clip = badge
                    }
                    .background(if (badge) Color.White else Color.Transparent),
            ) {
                KeyIcon()
            }
        }
    }
}

private val KEY_SHADOW = 8.dp
