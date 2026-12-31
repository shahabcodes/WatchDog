package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * An ask waiting for an answer (prototype "Inbox"): a card in the child's colour
 * with their face, what they ask for and how long ago, then Not now beside the
 * wider Approve. The top of the card opens the ask's own page ([onOptions], when there is
 * one). An ask that Approve answers in one tap ([swipe]) can also be pulled aside.
 */
@Composable
internal fun RequestCard(
    request: TimeRequest,
    childKey: String,
    now: Long,
    approveLabel: String,
    onApprove: () -> Unit,
    onOptions: (() -> Unit)?,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
    swipe: Boolean = onOptions != null,
) {
    val asker = LocalAsker.current
    val dark = AppTheme.colors.dark
    val tint = childColorOf(childKey)
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .fillMaxWidth()
            .swipeToAnswer(request.id, enabled = swipe, onApprove = onApprove, onNotNow = onNotNow)
            .clip(ASK_SHAPE)
            .background(Brush.linearGradient(listOf(tint.from(dark), lerp(tint.from(dark), tint.to(dark), ASK_BLEND))))
            .padding(bottom = 13.dp),
    ) {
        // The top of the card opens the ask's page (other lengths, until a time, for good), as the prototype's does.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .then(
                    if (onOptions != null) {
                        Modifier.clickable(onClickLabel = str(R.string.p_other_options), role = Role.Button, onClick = onOptions)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            // Their picture or character, as on Home, standing on the card's white plate.
            ChildFace(asker, childKey, size = 58.dp, ground = Color.White.copy(alpha = FACE_PLATE))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    askLine(asker, request.kind, request.appLabel, request.minutes),
                    style = OkType.label.copy(fontSize = 17.sp, lineHeight = 21.sp),
                    fontWeight = OkWeight.Title,
                    color = ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    askWhen(request.createdAtMillis, now, request.phone),
                    style = OkType.small.copy(fontSize = 14.5.sp),
                    color = if (dark) AppTheme.colors.secondaryLabel else ASK_SECOND,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(start = 13.dp, top = 6.dp, end = 13.dp)) {
            AskButton(str(R.string.p_not_now), if (dark) AppTheme.colors.card else Color.White, ink, onNotNow, Modifier.weight(1f))
            AskButton(approveLabel, AppTheme.colors.primary, AppTheme.colors.onPrimary, onApprove, Modifier.weight(APPROVE_WIDTH))
        }
    }
}

/**
 * The card follows a finger pulled sideways. Past 50 dp it wears a ring that says what letting go
 * will do: green towards Approve, red towards Not now. Let go past 120 dp, it flies off, fading, and
 * gives the answer of the button on that side: Approve towards the end, Not now towards the start.
 * Let go sooner, it springs back a little past its place. Only for an ask that Approve answers in
 * one tap, and not with animations turned off; a pull up or down still scrolls the list.
 */
@Composable
private fun Modifier.swipeToAnswer(ask: String, enabled: Boolean, onApprove: () -> Unit, onNotNow: () -> Unit): Modifier {
    if (!enabled || rememberReducedMotion()) return this
    val x = remember(ask) { Animatable(0f) }
    val fade = remember(ask) { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val away = with(density) { SWIPE_AWAY.toPx() }
    val hint = with(density) { SWIPE_HINT.toPx() }
    val far = with(density) { SWIPE_FLY.toPx() }
    val approve by rememberUpdatedState(onApprove)
    val notNow by rememberUpdatedState(onNotNow)
    val pull = rememberDraggableState { delta -> scope.launch { x.snapTo(x.value + delta) } }
    return graphicsLayer {
        translationX = x.value
        alpha = fade.value
    }
        .drawWithContent {
            drawContent()
            val at = x.value
            if (abs(at) > hint) {
                val ring = SWIPE_RING.toPx()
                drawRoundRect(
                    color = if ((at > 0f) != rtl) SWIPE_YES else SWIPE_NO,
                    topLeft = Offset(-ring / 2, -ring / 2),
                    size = Size(size.width + ring, size.height + ring),
                    cornerRadius = CornerRadius(ASK_CORNER.toPx() + ring / 2),
                    style = Stroke(ring),
                )
            }
        }
        .draggable(
            state = pull,
            orientation = Orientation.Horizontal,
            onDragStopped = {
                val at = x.value
                if (abs(at) > away) {
                    launch { fade.animateTo(SWIPE_FADE, tween(SWIPE_FLY_MS, easing = EaseIn)) }
                    x.animateTo(sign(at) * far, tween(SWIPE_FLY_MS, easing = EaseIn))
                    if ((at > 0f) != rtl) approve() else notNow()
                    // An answer that could not be sent leaves the ask in the list: the card comes back.
                    delay(SWIPE_WAIT_MS)
                    fade.snapTo(1f)
                }
                x.animateTo(0f, tween(SWIPE_BACK_MS, easing = SWIPE_BACK))
            },
        )
}

/** One of an ask's two answers: 50 dp tall, as the prototype's pair. It shrinks a little while pressed. */
@Composable
private fun AskButton(text: String, fill: Color, ink: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(50.dp)
            .pressBounce(interaction)
            .clip(ASK_BUTTON_SHAPE)
            .background(fill)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Text(text, style = OkType.label.copy(fontSize = 17.sp), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val ASK_CORNER = 26.dp
private val ASK_SHAPE = RoundedCornerShape(ASK_CORNER)
private val ASK_BUTTON_SHAPE = RoundedCornerShape(18.dp)

/** How far the card's fill runs from the child's first colour towards the second. */
private const val ASK_BLEND = 0.6f

/** The white plate behind the face. */
private const val FACE_PLATE = 0.65f

/** Approve is this much wider than Not now (prototype: 1fr 1.55fr). */
private const val APPROVE_WIDTH = 1.55f

/** A card let go this far from its place gives its answer. */
private val SWIPE_AWAY = 120.dp

/** Past this far the card wears the ring of the answer it would give. */
private val SWIPE_HINT = 50.dp
private val SWIPE_RING = 4.dp
private val SWIPE_YES = Color(0xFF19A373)
private val SWIPE_NO = Color(0xFFE0463A)

/** How far it flies: clear of the screen. */
private val SWIPE_FLY = 460.dp
private const val SWIPE_FLY_MS = 200

/** How faint the card is when it has flown off. */
private const val SWIPE_FADE = 0.4f
private const val SWIPE_BACK_MS = 260

/** Springing back, the card runs a little past its place and settles. */
private val SWIPE_BACK = CubicBezierEasing(0.2f, 1.4f, 0.4f, 1f)

/** How long a card that flew off waits for its ask to leave the list before it comes back. */
private const val SWIPE_WAIT_MS = 3000L

/** The second line on the light card. */
private val ASK_SECOND = Color(0xFF46526B)
