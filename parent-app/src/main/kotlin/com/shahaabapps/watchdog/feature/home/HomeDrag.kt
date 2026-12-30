package com.shahaabapps.watchdog.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.SettleEasing
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.R
import kotlin.math.hypot
import kotlin.math.roundToInt

// Home's quick actions can be picked up: press and hold one, carry it to a child's card and let go.
// Letting go there opens the same sheet a tap opens, already on that child. A tap is still a tap.

/** One of Home's quick actions: the sheet it opens, its name and how it is drawn. */
internal class QuickAction(
    val sheet: HomeSheet,
    val label: String,
    val icon: ImageVector,
    val color: ChildColor,
    /** The third action while every child's apps are closed: it opens them. */
    val opens: Boolean = false,
)

/** What letting go will do, said over the held action: "Give time to Leo", "Ring Leo". */
internal fun dropLabel(action: QuickAction, name: String): String = when (action.sheet) {
    HomeSheet.GIVE -> str(R.string.qc_give_time_to_x, name)
    HomeSheet.RING -> str(R.string.p_ring_x, name)
    HomeSheet.CLOSE -> str(if (action.opens) R.string.qc_open_apps_for_x else R.string.qc_close_apps_for_x, name)
    HomeSheet.SCREEN -> str(R.string.qc_see_the_screen_of_x, name)
    HomeSheet.NONE -> ""
}

/**
 * The card an action held at [at] would land on: the one it is over, else the nearest one no
 * further than [reach] away. Null over open ground, and for a card that is scrolled out of sight.
 */
internal fun dropTarget(at: Offset, cards: Map<String, Rect>, reach: Float): String? =
    cards.entries
        .filter { it.value.width > 0f && it.value.height > 0f }
        .map { it.key to distanceTo(it.value, at) }
        .filter { it.second <= reach }
        .minByOrNull { it.second }
        ?.first

/** How far [at] is from the nearest edge of [box]; 0 inside it. */
internal fun distanceTo(box: Rect, at: Offset): Float {
    val across = maxOf(box.left - at.x, 0f, at.x - box.right)
    val down = maxOf(box.top - at.y, 0f, at.y - box.bottom)
    return hypot(across, down)
}

/**
 * A held action that was let go, on its way: from where it was let go ([from]) into the card of
 * the child it was dropped on ([key]), or back to its own tile over open ground (no [key]).
 * [done] hears where it landed once it is there.
 */
internal class Landing(val from: Offset, val to: Offset, val key: String?, val done: (String?) -> Unit)

/** A quick action held over Home: which one, where it is, and the child whose card it is over. */
@Stable
internal class ActionDrag {
    var held: QuickAction? by mutableStateOf(null)
        private set

    /** Where the held action floats, in the window the page is drawn in. */
    var at: Offset by mutableStateOf(Offset.Zero)
        private set

    /** The child it would be dropped on, by key; null over open ground. */
    var over: String? by mutableStateOf(null)
        private set

    /** The way the action takes after it was let go; null while it is held, and once it has landed. */
    var landing: Landing? by mutableStateOf(null)
        private set

    private val cards = mutableMapOf<String, Rect>()
    private var travelled = 0f

    fun place(key: String, bounds: Rect) {
        cards[key] = bounds
    }

    fun forget(key: String) {
        cards.remove(key)
        if (over == key) over = null
    }

    fun lift(action: QuickAction, at: Offset) {
        held = action
        this.at = at
        over = null
        landing = null
        travelled = 0f
    }

    /**
     * The finger moved [by]. A card only counts once the action has been carried [from] or more:
     * holding a tile still and letting go drops it on no one.
     */
    fun carry(by: Offset, reach: Float, from: Float) {
        at += by
        travelled += by.getDistance()
        over = if (travelled < from) null else dropTarget(at, cards, reach)
    }

    /** Lets go: the child it was dropped on, or null when it was let go over open ground. */
    fun drop(): String? {
        val key = over
        cancel()
        return key
    }

    /**
     * Lets go, with the landing shown: the action goes into the card it is over, or back to its
     * tile at [home] over open ground. It stays held, and its card aimed at, until [landed];
     * [done] then hears the child it was dropped on, or null. Nothing happens when nothing is held.
     */
    fun release(home: Offset, done: (String?) -> Unit) {
        if (held == null) return
        val key = over
        landing = Landing(from = at, to = key?.let { cards[it]?.center } ?: home, key = key, done = done)
    }

    /** Draws the action [progress] (0..1) of the way along [way], while that is still the landing under way. */
    fun glide(way: Landing, progress: Float) {
        if (landing === way) at = way.from + (way.to - way.from) * progress.coerceIn(0f, 1f)
    }

    /** [way] is over: nothing is held any more and its [Landing.done] is told. A landing that was replaced tells nothing. */
    fun landed(way: Landing) {
        if (landing !== way) return
        cancel()
        way.done(way.key)
    }

    fun cancel() {
        held = null
        over = null
        landing = null
    }
}

/**
 * Press and hold to pick [action] up, carry it, and let go over a child's card: [onDrop] hears
 * which action and which child. It goes after the tile's own click, so a tap stays a tap.
 */
@Composable
internal fun Modifier.heldAction(action: QuickAction, drag: ActionDrag, icon: Dp, onDrop: (QuickAction, String) -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(action)
    val dropped by rememberUpdatedState(onDrop)
    val still by rememberUpdatedState(rememberReducedMotion())
    val origin = remember { mutableStateOf(Offset.Zero) }
    // The middle of the tile's picture ([icon] tall, at its top): where the action goes back to.
    val home = remember { mutableStateOf(Offset.Zero) }
    val half = with(LocalDensity.current) { icon.toPx() / 2f }
    return this
        .onGloballyPositioned {
            origin.value = it.positionInRoot()
            val bounds = it.boundsInRoot()
            home.value = Offset(bounds.center.x, bounds.top + half)
        }
        .pointerInput(drag) {
            val reach = DROP_REACH.toPx()
            val from = CARRY_FROM.toPx()
            val lift = Offset(0f, HELD_ABOVE_FINGER.toPx())
            detectDragGesturesAfterLongPress(
                onDragStart = { down ->
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    drag.lift(current, origin.value + down - lift)
                },
                onDrag = { change, by ->
                    change.consume()
                    val was = drag.over
                    drag.carry(by, reach, from)
                    val now = drag.over
                    if (now != null && now != was) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onDragEnd = {
                    val let = drag.held
                    if (still) {
                        // No landing to watch: it is let go at once.
                        val key = drag.drop()
                        if (let != null && key != null) dropped(let, key)
                    } else {
                        // It glides back to its tile, or shrinks into the card, and the sheet opens after that.
                        drag.release(home.value) { key -> if (let != null && key != null) dropped(let, key) }
                    }
                },
                onDragCancel = { drag.cancel() },
            )
        }
}

/**
 * A child's card as somewhere an action can be dropped. While one is held every card wears a blue
 * edge; the card it is over lifts a little and its edge turns amber.
 */
@Composable
internal fun Modifier.dropCard(drag: ActionDrag?, key: String, shape: Shape): Modifier {
    if (drag == null) return this
    DisposableEffect(drag, key) { onDispose { drag.forget(key) } }
    val carried = drag.held != null
    // Once it is let go only the card it goes into keeps its edge.
    val aimed = carried && drag.landing == null
    val over = carried && drag.over == key
    val still = rememberReducedMotion()
    val lift by animateFloatAsState(
        if (over) OVER_SCALE else 1f,
        if (still) snap() else tween(LIFT_MS, easing = SettleEasing),
        label = "dropLift",
    )
    val edge by animateColorAsState(
        when {
            over -> OVER_EDGE
            aimed -> AppTheme.colors.accent.copy(alpha = AIMED_ALPHA)
            else -> Color.Transparent
        },
        if (still) snap() else tween(LIFT_MS),
        label = "dropEdge",
    )
    return this
        .onGloballyPositioned { drag.place(key, it.boundsInRoot()) }
        .graphicsLayer {
            scaleX = lift
            scaleY = lift
        }
        .border(EDGE_WIDTH, edge, shape)
}

/**
 * The held action, floating a little above the finger over the whole page, with what letting go
 * will do written over it once it is over a child. Let go over open ground it glides back to its
 * tile ([GLIDE_BACK_MS]); let go on a child it shrinks into their card ([INTO_CARD_MS]) before
 * the sheet opens. It takes no touches and is not read out: every action is also a tap.
 */
@Composable
internal fun HeldAction(drag: ActionDrag, kids: List<HomeKid>) {
    val origin = remember { mutableStateOf(Offset.Zero) }
    val way = drag.landing
    // How far along its landing the action is, 0..1.
    val landed = remember { Animatable(0f) }
    LaunchedEffect(way) {
        landed.snapTo(0f)
        if (way != null) {
            val takes = if (way.key != null) INTO_CARD_MS else GLIDE_BACK_MS
            landed.animateTo(1f, tween(takes, easing = FastOutSlowInEasing)) { drag.glide(way, value) }
            drag.landed(way)
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin.value = it.positionInRoot() }) {
        val held = drag.held ?: return@Box
        // Once it is let go the words have been said.
        val name = kids.firstOrNull { it.key == drag.over }?.name.takeIf { way == null }
        val into = way?.key != null
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.clearAndSetSemantics { }.layout { measurable, constraints ->
                val chip = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                // It takes no room: it is set so the tile's middle is where the action is held.
                layout(0, 0) {
                    val at = drag.at - origin.value
                    val most = (constraints.maxWidth - chip.width).coerceAtLeast(0)
                    val x = (at.x - chip.width / 2f).roundToInt().coerceIn(0, most)
                    chip.place(x, (at.y + HELD_SIZE.toPx() / 2f - chip.height).roundToInt())
                }
            },
        ) {
            if (name != null) {
                Text(
                    dropLabel(held, name),
                    color = Color.White,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(HELD_LABEL).padding(horizontal = 13.dp, vertical = 8.dp),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(HELD_SIZE)
                    // Into a card it shrinks and fades as it goes; back to its tile it only moves.
                    .graphicsLayer {
                        val gone = if (into) landed.value else 0f
                        scaleX = 1f - gone * (1f - INTO_CARD_SCALE)
                        scaleY = scaleX
                        alpha = 1f - gone * (1f - INTO_CARD_ALPHA)
                    }
                    .softShadow(18.dp, HELD_SHAPE)
                    .clip(HELD_SHAPE)
                    .background(Color.White),
            ) {
                Icon(held.icon, contentDescription = null, tint = held.color.ink(dark = false), modifier = Modifier.size(33.dp))
            }
        }
    }
}

/** How near a card the held action has to be to land on it, and how far it is carried before any card counts. */
private val DROP_REACH = 20.dp
private val CARRY_FROM = 16.dp

/** The held tile floats this far above the finger, so it can be seen. */
private val HELD_ABOVE_FINGER = 40.dp
private val HELD_SIZE = 62.dp
private val HELD_SHAPE = RoundedCornerShape(21.dp)
private val HELD_LABEL = Color(0xFF14213D)

/** The landing: how long the glide back to the tile takes, how long the fall into a card, and how small and faint it ends there. */
private const val GLIDE_BACK_MS = 220
private const val INTO_CARD_MS = 160
private const val INTO_CARD_SCALE = 0.3f
private const val INTO_CARD_ALPHA = 0.2f

private const val OVER_SCALE = 1.045f
private const val LIFT_MS = 200
private const val AIMED_ALPHA = 0.55f
private val OVER_EDGE = Color(0xFFFFC23D)
private val EDGE_WIDTH = 3.dp
