package com.shahaabapps.watchdog.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.R
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow

// Home's quick actions can be picked up: hold one and it lifts off its tile; carry it to a child's
// card (or their face on the map) and let go, and it is done for that child. A tap is still a tap.

/** One of Home's quick actions: the sheet it opens, its name and how it is drawn. */
internal class QuickAction(
    val sheet: HomeSheet,
    val label: String,
    val icon: ImageVector,
    val color: ChildColor,
    /** The third action while every child's apps are closed: it opens them. */
    val opens: Boolean = false,
)

/** What letting go will do, said over the held action: "Give 15 minutes to Leo", "Ring Leo". */
internal fun dropLabel(action: QuickAction, name: String): String = when (action.sheet) {
    HomeSheet.GIVE -> str(R.string.qj_give_x_minutes_to_x, DROP_MINUTES, name)
    HomeSheet.RING -> str(R.string.p_ring_x, name)
    HomeSheet.CLOSE -> str(if (action.opens) R.string.qc_open_apps_for_x else R.string.qj_close_all_apps_for_x, name)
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

/** A child's face on the map is somewhere to drop an action too; it goes by this before the child's key. */
private const val PIN = "pin:"

/** The name a child's face on the map goes by among the places to drop an action. */
internal fun pinTarget(kidKey: String): String = PIN + kidKey

/** The child a place to drop an action belongs to: their card goes by their key, their face on the map by [pinTarget]. */
internal fun kidOf(target: String): String = target.removePrefix(PIN)

/**
 * A held action that was let go, on its way: from where it was let go ([from]) into the card of
 * the child it was dropped on ([key]), or back to its own tile over open ground (no [key]).
 * [done] hears where it landed once it is there.
 */
internal class Landing(val from: Offset, val to: Offset, val key: String?, val done: (String?) -> Unit)

/** An action just went into the card or face [key], at [at]: that one pops and small bits fly out of it. */
internal class Burst(val key: String, val at: Offset)

/** A quick action held over Home: which one, where it is, and the child whose card it is over. */
@Stable
internal class ActionDrag {
    var held: QuickAction? by mutableStateOf(null)
        private set

    /** Where the held action is wanted, a little above the finger, in the window the page is drawn in. */
    var at: Offset by mutableStateOf(Offset.Zero)
        private set

    /** The card or face it would be dropped on (see [kidOf]); null over open ground. */
    var over: String? by mutableStateOf(null)
        private set

    /** The way the action takes after it was let go; null while it is held, and once it has landed. */
    var landing: Landing? by mutableStateOf(null)
        private set

    /** The middle of the tile it was lifted off, where it goes back to. */
    var home: Offset by mutableStateOf(Offset.Zero)
        private set

    /** Where it is drawn: it follows [at] a moment behind, and leans the way it is going. */
    var shown: Offset by mutableStateOf(Offset.Zero)
    var tilt: Float by mutableFloatStateOf(0f)
    var grow: Float by mutableFloatStateOf(1f)

    /** The card an action has just gone into, until its pop is over. */
    var burst: Burst? by mutableStateOf(null)
        private set

    /** Where the page's own window starts on the screen, for drawing the held action over a sheet. */
    var windowOnScreen: Offset = Offset.Zero

    private val cards = mutableMapOf<String, Rect>()
    private var travelled = 0f

    fun place(key: String, bounds: Rect) {
        cards[key] = bounds
    }

    fun forget(key: String) {
        cards.remove(key)
        if (over == key) over = null
    }

    /** The middle of the card or face [key], if it is on the page. */
    fun centerOf(key: String?): Offset? = key?.let { cards[it]?.center }

    fun lift(action: QuickAction, at: Offset, home: Offset = at) {
        held = action
        this.at = at
        this.home = home
        shown = home
        tilt = 0f
        grow = 1f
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
        if (way.key != null) burst = Burst(way.key, way.to)
        way.done(way.key)
    }

    /** The pop of [done] is over. */
    fun settled(done: Burst) {
        if (burst === done) burst = null
    }

    fun cancel() {
        held = null
        over = null
        landing = null
    }
}

/** How a press on a quick action ended. */
private enum class HeldEnd {
    /** Let go without being carried: a tap, which the tile's own click hears. */
    TAPPED,

    /** Carried and let go. */
    CARRIED,

    /** The page took the finger for a scroll before the action was carried anywhere. */
    LOST,
}

/**
 * Holding [action] still, for as long as this phone counts a long press, lifts it off its tile; moved then,
 * it is carried, and let go over a child's card [onDrop] hears which action and which child. A tap or a
 * finger that moves off sooner lifts nothing: the one is the tile's own click, the other scrolls the page.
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
            val above = Offset(0f, HELD_ABOVE_FINGER.toPx())
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!heldStill(down)) return@awaitEachGesture
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val let = current
                drag.lift(let, origin.value + down.position - above, home.value)
                var end: HeldEnd? = null
                try {
                    end = followHeld(down, drag, reach, from, haptics)
                } finally {
                    // The press was taken away before it ended: nothing is held any more.
                    if (end == null) drag.cancel()
                }
                when {
                    // No landing to watch: it is let go at once.
                    still -> drag.drop()?.takeIf { end == HeldEnd.CARRIED }?.let { dropped(let, kidOf(it)) }
                    // It springs back to its tile, or flies into the card, and only then is it done.
                    else -> drag.release(home.value) { key -> if (key != null) dropped(let, kidOf(key)) }
                }
            }
        }
}

/** Waits out a long press. False when the finger came up, moved off or was taken by the page before it was over. */
private suspend fun AwaitPointerEventScope.heldStill(down: PointerInputChange): Boolean =
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        do {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
            val near = change != null && (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
        } while (near && change?.pressed == true && !change.isConsumed)
    } == null

/** Follows the finger that lifted a quick action until it is let go, or until something else takes the finger. */
private suspend fun AwaitPointerEventScope.followHeld(
    down: PointerInputChange,
    drag: ActionDrag,
    reach: Float,
    from: Float,
    haptics: HapticFeedback,
): HeldEnd {
    var last = down.position
    var carried = false
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return HeldEnd.LOST
        val far = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
        when {
            !change.pressed -> return lifted(change, carried)
            !carried && change.isConsumed -> return HeldEnd.LOST
            else -> {
                carried = carried || far
                val was = drag.over
                drag.carry(change.position - last, reach, from)
                last = change.position
                change.consume()
                val now = drag.over
                if (now != null && now != was) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
}

/** The finger came up: a carried action is let go, an unmoved one was a tap. */
private fun lifted(change: PointerInputChange, carried: Boolean): HeldEnd {
    if (carried) change.consume()
    return if (carried) HeldEnd.CARRIED else HeldEnd.TAPPED
}

/**
 * A child's card as somewhere an action can be dropped: the card a held action is over lifts a little
 * inside a white and an amber ring, and pops once the action has gone into it.
 */
@Composable
internal fun Modifier.dropCard(drag: ActionDrag?, key: String, shape: Shape): Modifier {
    if (drag == null) return this
    DisposableEffect(drag, key) { onDispose { drag.forget(key) } }
    val over = drag.held != null && drag.over == key
    val still = rememberReducedMotion()
    val hot by animateFloatAsState(if (over) 1f else 0f, if (still) snap() else tween(HOT_MS), label = "dropHot")
    val pop = popOf(drag, key, still)
    return this
        .onGloballyPositioned { drag.place(key, it.boundsInRoot()) }
        .graphicsLayer {
            scaleX = (1f + (OVER_SCALE - 1f) * hot) * pop.value
            scaleY = scaleX
        }
        .drawWithContent {
            drawContent()
            if (hot > 0f) hotRings(shape, hot)
        }
}

/** The two rings round the card a held action is over: the page's white, then amber, both outside the card. */
private fun ContentDrawScope.hotRings(shape: Shape, strength: Float) {
    listOf(Triple(Color.White, RING_WHITE, 0.dp), Triple(OVER_EDGE, RING_AMBER, RING_WHITE)).forEach { (color, width, inside) ->
        val out = inside.toPx() + width.toPx() / 2f
        val outline = shape.createOutline(Size(size.width + 2 * out, size.height + 2 * out), layoutDirection, this)
        translate(-out, -out) { drawOutline(outline, color.copy(alpha = strength), style = Stroke(width.toPx())) }
    }
}

/** A child's face on the map as somewhere an action can be dropped: it swells while one is held over it. */
@Composable
internal fun Modifier.dropPin(drag: ActionDrag?, kidKey: String): Modifier {
    if (drag == null) return this
    val key = pinTarget(kidKey)
    DisposableEffect(drag, key) { onDispose { drag.forget(key) } }
    val over = drag.held != null && drag.over == key
    val still = rememberReducedMotion()
    val hot by animateFloatAsState(if (over) PIN_OVER_SCALE else 1f, if (still) snap() else tween(HOT_MS), label = "pinHot")
    val pop = popOf(drag, key, still)
    return this
        .onGloballyPositioned { drag.place(key, it.boundsInRoot()) }
        .graphicsLayer {
            scaleX = hot * pop.value
            scaleY = scaleX
        }
}

/** The pop of the card or face [key] once an action has gone into it: up to 1.16, a little under, and back. */
@Composable
private fun popOf(drag: ActionDrag, key: String, still: Boolean): Animatable<Float, *> {
    val pop = remember { Animatable(1f) }
    val burst = drag.burst?.takeIf { it.key == key }
    LaunchedEffect(burst) {
        if (burst == null || still) return@LaunchedEffect
        pop.snapTo(1f)
        pop.animateTo(
            1f,
            keyframes {
                durationMillis = POP_MS
                POP_BIG at POP_BIG_AT
                POP_SMALL at POP_SMALL_AT
            },
        )
    }
    return pop
}

/**
 * The held action over the whole page: it follows the finger a moment behind, leaning the way it goes, with
 * what letting go will do written over it once it is over a child. Let go over open ground it springs back
 * to its tile; let go on a child it turns and shrinks into their card, which pops. It takes no touches and
 * is not read out: every action is also a tap.
 */
@Composable
internal fun HeldAction(drag: ActionDrag, kids: List<HomeKid>) {
    val origin = remember { mutableStateOf(Offset.Zero) }
    val width = remember { mutableFloatStateOf(0f) }
    val still = rememberReducedMotion()
    val density = LocalDensity.current.density
    val view = LocalView.current
    val way = drag.landing
    val held = drag.held
    LaunchedEffect(held, way) {
        when {
            held == null -> Unit
            way != null -> land(drag, way, still)
            else -> chase(drag, density, still)
        }
    }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned {
            origin.value = it.positionInRoot()
            width.floatValue = it.size.width.toFloat()
            val at = IntArray(2).also(view::getLocationOnScreen)
            drag.windowOnScreen = Offset(at[0].toFloat(), at[1].toFloat())
        },
    ) {
        BurstBits(drag, origin.value, still)
        if (held != null) {
            // Once it is let go the words have been said.
            val name = kids.firstOrNull { it.key == drag.over?.let(::kidOf) }?.name.takeIf { way == null }
            HeldMark(held, drag, origin.value, width.floatValue, name?.let { dropLabel(held, it) })
        }
    }
}

/** Frame by frame while it is held: the drawn action closes in on where it is wanted, and is drawn towards a card it is over. */
private suspend fun chase(drag: ActionDrag, density: Float, still: Boolean) {
    var last = withFrameNanos { it }
    while (true) {
        val now = withFrameNanos { it }
        val dt = ((now - last) / NANOS_PER_SECOND).coerceAtMost(LONGEST_STEP)
        last = now
        val card = drag.centerOf(drag.over)
        val goal = if (card == null) drag.at else drag.at + (card - drag.at) * PULL_TO_CARD
        val size = if (card == null) LIFTED_SCALE else OVER_CARD_SCALE
        if (still) {
            drag.shown = goal
            drag.grow = size
        } else {
            val before = drag.shown.x
            drag.shown += (goal - drag.shown) * (1f - exp(-dt * CHASE))
            val lean = ((drag.shown.x - before) / density * LEAN_PER_DP).coerceIn(-LEAN_MOST, LEAN_MOST)
            drag.tilt += (lean - drag.tilt) * perFrame(LEAN_EASE, dt)
            drag.grow += (size - drag.grow) * perFrame(GROW_EASE, dt)
        }
    }
}

/** A share closed per frame at sixty frames a second, as the share closed in [dt] seconds. */
private fun perFrame(share: Float, dt: Float): Float = 1f - (1f - share).pow(dt * FRAMES_PER_SECOND)

/** The landing: into a card it turns and shrinks on its way to the middle; over open ground it springs back to its tile. */
private suspend fun land(drag: ActionDrag, way: Landing, still: Boolean) {
    if (still) {
        drag.landed(way)
        return
    }
    val into = way.key != null
    val from = drag.shown
    val lean = drag.tilt
    val size = drag.grow
    Animatable(0f).animateTo(1f, tween(if (into) INTO_CARD_MS else SPRING_BACK_MS, easing = if (into) INTO_CARD else SPRING_BACK)) {
        drag.glide(way, value)
        drag.shown = from + (way.to - from) * value
        drag.tilt = lean + ((if (into) INTO_CARD_TURN else 0f) - lean) * value
        drag.grow = size + ((if (into) INTO_CARD_SCALE else 1f) - size) * value
    }
    drag.landed(way)
}

/** The small bits that fly out of a card an action has just gone into, and fall. */
@Composable
private fun BurstBits(drag: ActionDrag, origin: Offset, still: Boolean) {
    val burst = drag.burst ?: return
    val time = remember(burst) { Animatable(0f) }
    LaunchedEffect(burst) {
        if (!still) time.animateTo(BURST_MS.toFloat(), tween(BURST_MS, easing = LinearEasing))
        // The card's own pop takes a little less; both are over by now.
        drag.settled(burst)
    }
    if (still) return
    Canvas(Modifier.fillMaxSize()) { drawBurst(burst.at - origin, time.value) }
}

/** Where the held action is wanted above the finger, how near a card it has to be, and how far it is carried before a card counts. */
private val HELD_ABOVE_FINGER = 26.dp
private val DROP_REACH = 40.dp
private val CARRY_FROM = 16.dp

/** What a drop of Give time gives. */
internal const val DROP_MINUTES = 15

/** How fast the drawn action closes in on the finger, how it leans, and how it swells: lifted, and over a card. */
private const val CHASE = 26f
private const val LEAN_PER_DP = 3f
private const val LEAN_MOST = 38f
private const val LEAN_EASE = 0.22f
private const val GROW_EASE = 0.2f
private const val LIFTED_SCALE = 1.12f
private const val OVER_CARD_SCALE = 1.25f
private const val PULL_TO_CARD = 0.45f
private const val NANOS_PER_SECOND = 1_000_000_000f
private const val FRAMES_PER_SECOND = 60f
private const val LONGEST_STEP = 0.05f

/** The landing: back to the tile with a little overshoot, or into a card, turning and shrinking. */
private const val SPRING_BACK_MS = 380
private val SPRING_BACK = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)
private const val INTO_CARD_MS = 260
private val INTO_CARD = CubicBezierEasing(0.5f, 0f, 0.8f, 0.6f)
private const val INTO_CARD_TURN = 80f
private const val INTO_CARD_SCALE = 0.35f

/** The card under a held action, and its pop once the action is in it. */
private const val OVER_SCALE = 1.045f
private const val PIN_OVER_SCALE = 1.12f
private const val HOT_MS = 200
private val OVER_EDGE = Color(0xFFFFC23D)
private val RING_WHITE = 3.dp
private val RING_AMBER = 4.dp
private const val POP_MS = 520
private const val POP_BIG = 1.16f
private const val POP_BIG_AT = 182
private const val POP_SMALL = 0.96f
private const val POP_SMALL_AT = 364
