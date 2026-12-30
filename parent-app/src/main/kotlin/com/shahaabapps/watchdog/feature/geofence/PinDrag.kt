package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.watchdog.util.OpenFreeMapController
import kotlin.math.roundToInt

/** The pin is never smaller than this to the touch. */
private val PinTouchMin = 48.dp

/** Spots of the path this close to the nearest one count as the same spot, see [routeProgress]. */
private val SameSpot = 6.dp

/** The day's replay as the pin on the map is taken hold of and dragged: the day, where the replay stands, and what a drag does. */
internal class PinDrag(
    val day: DaySpan,
    /** Where the replay stands, 0..1. */
    val progress: () -> Float,
    /** A finger is on the pin: the replay stops playing. */
    val onTake: () -> Unit,
    /** The pin was dragged: where the replay now stands, 0..1. */
    val onDrag: (Float) -> Unit,
)

/**
 * The child's pin in the day's replay, to the touch (prototype "Replay the day"): the pin itself
 * is drawn on the map's own layer, which takes no touches, so this clear disc lies over it and
 * follows it. A finger that comes down on it takes hold of the pin, and the pin then goes along
 * the day's path to the point nearest the finger ([routeProgress]); the strip's face and the time
 * follow, since they read the same progress. A touch anywhere else never reaches this disc: it
 * moves, turns and zooms the map as before.
 */
@Composable
internal fun PlaybackPinHandle(controller: OpenFreeMapController, trail: List<TrailPoint>, pinPx: Float, drag: PinDrag) {
    val density = LocalDensity.current
    val touchPx = with(density) { maxOf(pinPx, PinTouchMin.toPx()) }
    val now by rememberUpdatedState(drag)
    val path by rememberUpdatedState(trail)
    // Where the pin is on the screen now; null when the map can't place it.
    val pinSpot: () -> Offset? = {
        val at = now
        val moment = playbackTime(at.day.startMs, at.progress(), at.day.rangeMs)
        positionAt(path, moment)?.let { (la, ln) -> controller.toScreen(la, ln) }
    }
    Box(
        Modifier
            .offset {
                // Follows the camera as well as the replay.
                controller.tick.intValue
                val spot = pinSpot()
                val half = touchPx / 2f
                // Nowhere to be: off the screen, where nothing can touch it.
                if (spot == null) {
                    IntOffset(-(touchPx * 2f).roundToInt(), 0)
                } else {
                    IntOffset((spot.x - half).roundToInt(), (spot.y - half).roundToInt())
                }
            }
            .size(with(density) { touchPx.toDp() })
            // Round to the touch, as the pin is: the map keeps the corners.
            .clip(CircleShape)
            .dragPin(controller, path = { path }, pinSpot = pinSpot, held = { now }),
    )
}

/**
 * The pin is taken hold of the moment a finger is on it and followed until the finger lifts. It
 * keeps its place under the finger from wherever it was taken hold of, so it never jumps. The
 * path is laid out on the screen once, and again only if the map moves meanwhile (a second finger).
 */
private fun Modifier.dragPin(
    controller: OpenFreeMapController,
    path: () -> List<TrailPoint>,
    pinSpot: () -> Offset?,
    held: () -> PinDrag,
): Modifier = pointerInput(controller) {
    val slackPx = SameSpot.toPx()
    awaitEachGesture {
        val down = awaitFirstDown()
        // The map under the pin has its own gestures: this touch is the pin's alone.
        down.consume()
        var finger = pinSpot() ?: return@awaitEachGesture
        var camera = controller.tick.intValue
        var route = screenRoute(controller, path())
        held().onTake()
        drag(down.id) { change ->
            finger += change.positionChange()
            change.consume()
            if (controller.tick.intValue != camera) {
                camera = controller.tick.intValue
                route = screenRoute(controller, path())
            }
            val at = held()
            routeProgress(route, finger.x, finger.y, at.progress(), at.day, slackPx)?.let(at.onDrag)
        }
    }
}

/** The day's path as it lies on the screen now; points the map can't place are left out. */
private fun screenRoute(controller: OpenFreeMapController, trail: List<TrailPoint>): List<RoutePoint> =
    trail.mapNotNull { point ->
        controller.toScreen(point.latitude, point.longitude)?.let { RoutePoint(it.x, it.y, point.timestampMillis) }
    }
