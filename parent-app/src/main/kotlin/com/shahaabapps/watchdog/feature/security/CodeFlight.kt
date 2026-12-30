package com.shahaabapps.watchdog.feature.security

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shahaabapps.watchdog.feature.auth.TOTP_CODE_LENGTH

// The numbers of a code on the move: a number leaves the key that was tapped and flies up into its
// tile; the numbers of a wrong code fall out of their tiles; numbers rubbed away are tossed aside.
// Only copies fly: what is typed lives in the page's own state, and nothing here is kept or logged.

/** How a number moves. */
internal enum class FlightKind {
    /** From its key up into its tile. */
    Fly,

    /** Out of the tile of a wrong code, straight down. */
    Fall,

    /** Rubbed off its tile: a little up and aside, then down. */
    Toss,
}

/** One number on the move, from [from] to [to], both in the window. */
internal class CodeFlight(
    val id: Long,
    val text: String,
    val from: Offset,
    val to: Offset,
    val kind: FlightKind,
    val waitMs: Int = 0,
    /** For a fall, how far it turns; for a toss, how far aside it goes. */
    val lean: Float = 0f,
)

/** Where a code page's keys and tiles are, and which numbers are flying between them right now. */
@Stable
internal class CodeFlights {
    private val keys = HashMap<String, Offset>()
    private val tiles = arrayOfNulls<Offset>(TOTP_CODE_LENGTH)
    private var last = 0L

    /** The corner of the layer the numbers are drawn on, in the window. */
    var origin = Offset.Zero

    val flying = mutableStateListOf<CodeFlight>()

    fun keyAt(key: String, centre: Offset) {
        keys[key] = centre
    }

    fun tileAt(index: Int, centre: Offset) {
        if (index in tiles.indices) tiles[index] = centre
    }

    /** The number on [key] flies to tile number [tile]. Nothing happens until both have been placed. */
    fun fly(key: String, tile: Int) {
        val from = keys[key] ?: return
        val to = tiles.getOrNull(tile) ?: return
        flying += CodeFlight(++last, key, from, to, FlightKind.Fly)
    }

    /** The [digit] of a wrong code falls out of tile number [tile]. */
    fun fall(tile: Int, digit: Char) {
        val from = tiles.getOrNull(tile) ?: return
        val turn = if (tile % 2 == 0) FALL_TURN else -FALL_TURN * FALL_TURN_ODD
        flying += CodeFlight(++last, digit.toString(), from, from, FlightKind.Fall, lean = turn)
    }

    /** The [digits] from tile number [first] on are rubbed away, towards [side] (-1 or 1). */
    fun toss(first: Int, digits: String, side: Float) {
        digits.forEachIndexed { j, digit ->
            val from = tiles.getOrNull(first + j) ?: return@forEachIndexed
            val aside = side * (1f + j * TOSS_SPREAD)
            flying += CodeFlight(++last, digit.toString(), from, from, FlightKind.Toss, waitMs = j * TOSS_STEP_MS, lean = aside)
        }
    }

    fun landed(flight: CodeFlight) {
        flying.remove(flight)
    }
}

/** The middle of what was placed, in the window. */
internal fun LayoutCoordinates.centreInWindow(): Offset = positionInWindow() + Offset(size.width / 2f, size.height / 2f)

/** The numbers of [flights] that are on the move, drawn over the whole page. Says nothing to a screen reader. */
@Composable
internal fun CodeFlightLayer(flights: CodeFlights, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().onGloballyPositioned { flights.origin = it.positionInWindow() }.clearAndSetSemantics { }) {
        flights.flying.forEach { flight -> key(flight.id) { FlyingNumber(flight, flights) } }
    }
}

@Composable
private fun FlyingNumber(flight: CodeFlight, flights: CodeFlights) {
    val way = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val spec = when (flight.kind) {
            FlightKind.Fly -> tween<Float>(FLY_MS, easing = FLY_EASING)
            FlightKind.Fall -> tween(FALL_MS, easing = FALL_EASING)
            FlightKind.Toss -> tween(TOSS_MS, flight.waitMs, TOSS_EASING)
        }
        way.animateTo(1f, spec)
        flights.landed(flight)
    }
    Text(
        flight.text,
        color = when (flight.kind) {
            FlightKind.Fly -> FLY_BLUE
            FlightKind.Fall -> FALL_RED
            FlightKind.Toss -> Color.White
        },
        fontSize = 28.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.graphicsLayer {
            val pose = flightPose(flight, way.value, density)
            translationX = pose.x - flights.origin.x - size.width / 2f
            translationY = pose.y - flights.origin.y - size.height / 2f
            scaleX = pose.size
            scaleY = pose.size
            rotationZ = pose.turn
            alpha = pose.alpha.coerceIn(0f, 1f)
        },
    )
}

/** Where a flying number is drawn: its middle at [x], [y] in the window, [size] times as big, turned and faded. */
internal class FlightPose(val x: Float, val y: Float, val size: Float, val turn: Float, val alpha: Float)

/** Where [flight] is, [k] of the way along (0 to 1). [density] turns the prototype's distances into pixels. */
internal fun flightPose(flight: CodeFlight, k: Float, density: Float): FlightPose = when (flight.kind) {
    FlightKind.Fly -> flyPose(flight.from, flight.to, k)
    FlightKind.Fall -> FlightPose(flight.from.x, flight.from.y + FALL_DROP * density * k, 1f, flight.lean * k, 1f - k)
    FlightKind.Toss -> tossPose(flight.from, flight.lean * TOSS_ASIDE * density, k, density)
}

/** Up from the key in an arc: half way it is a little past the middle, higher than both ends and half as big again. */
private fun flyPose(from: Offset, to: Offset, k: Float): FlightPose {
    val midX = (from.x + to.x) / 2f + (to.x - from.x) * FLY_ASIDE
    val midY = minOf(from.y, to.y) + (from.y - to.y) * FLY_SAG
    val alpha = 1f - (1f - FLY_ENDS_AT) * k
    if (k < HALF) {
        val f = k / HALF
        return FlightPose(from.x + (midX - from.x) * f, from.y + (midY - from.y) * f, 1f + (FLY_GROWS - 1f) * f, 0f, alpha)
    }
    val f = (k - HALF) / HALF
    return FlightPose(midX + (to.x - midX) * f, midY + (to.y - midY) * f, FLY_GROWS - (FLY_GROWS - 1f) * f, 0f, alpha)
}

/** Rubbed off: up 26 and [aside] in the first third, then down 130 and further aside, turning, fading as it falls. */
private fun tossPose(from: Offset, aside: Float, k: Float, density: Float): FlightPose {
    val lean = aside / density
    if (k < TOSS_TOP) {
        val f = k / TOSS_TOP
        return FlightPose(from.x + aside * f, from.y - TOSS_UP * density * f, 1f, lean * TOSS_TURN_UP * f, 1f)
    }
    val f = (k - TOSS_TOP) / (1f - TOSS_TOP)
    val topTurn = lean * TOSS_TURN_UP
    val endTurn = lean * TOSS_TURN_DOWN + TOSS_TURN_MORE
    return FlightPose(
        x = from.x + aside * (1f + (TOSS_FAR - 1f) * f),
        y = from.y + (-TOSS_UP + (TOSS_UP + TOSS_DOWN) * f) * density,
        size = 1f,
        turn = topTurn + (endTurn - topTurn) * f,
        alpha = 1f - f,
    )
}

private const val HALF = 0.5f

/** Key to tile: 260 ms. */
private const val FLY_MS = 260
private val FLY_EASING = CubicBezierEasing(0.35f, 0.1f, 0.4f, 1f)
private const val FLY_ASIDE = 0.1f
private const val FLY_SAG = 0.28f
private const val FLY_GROWS = 1.5f
private const val FLY_ENDS_AT = 0.4f
private val FLY_BLUE = Color(0xFF2468EE)

/** Out of a wrong code's tile: 210 dp down in 560 ms, turning up to 85 degrees. */
private const val FALL_MS = 560
private val FALL_EASING = CubicBezierEasing(0.5f, 0f, 0.9f, 0.6f)
private const val FALL_DROP = 210f
private const val FALL_TURN = 85f
private const val FALL_TURN_ODD = 0.7f
private val FALL_RED = Color(0xFFE0463A)

/** Rubbed away: 620 ms, each number 30 ms after the one before and a little further aside. */
private const val TOSS_MS = 620
private const val TOSS_STEP_MS = 30
private val TOSS_EASING = CubicBezierEasing(0.3f, 0.2f, 0.7f, 1f)
private const val TOSS_ASIDE = 60f
private const val TOSS_SPREAD = 0.1f
private const val TOSS_TOP = 0.35f
private const val TOSS_UP = 26f
private const val TOSS_DOWN = 130f
private const val TOSS_FAR = 1.6f
private const val TOSS_TURN_UP = 0.6f
private const val TOSS_TURN_DOWN = 1.8f
private const val TOSS_TURN_MORE = 40f
