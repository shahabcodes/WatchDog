package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.util.MIN_POLYGON_POINTS
import com.shahaabapps.watchdog.util.OpenFreeMapController
import com.shahaabapps.watchdog.util.drawGeoCircle
import com.shahaabapps.watchdog.util.drawGeoPolygon
import com.shahaabapps.watchdog.util.drawGeoPolyline
import com.shahaabapps.watchdog.util.drawGeoRoute
import com.shahaabapps.watchdog.util.drawLiveDot
import com.shahaabapps.watchdog.util.drawMapMarker
import com.shahaabapps.watchdog.util.drawNumberedMarker
import com.shahaabapps.watchdog.util.drawVertex

// Google-style route colours for history playback: blue path, green fill.
private val RouteCore = Color(0xFF4285F4)
private val RouteCasing = Color(0xFF1967D2)
private val RouteGreen = Color(0xFF34A853)
private val RouteGreenCasing = Color(0xFF1E8E3E)
private val GapConnector = Color(0xFF9AA0A6)

/** Saved places fade to this opacity behind a day's history. */
private const val HISTORY_PLACE_ALPHA = 0.5f

/** Dash and gap length of the line bridging a trail gap, in px. */
private const val GAP_DASH_PX = 12f

/** Stop pins: their opacity and size (a share of a place pin). */
private const val STOP_PIN_ALPHA = 0.95f
private const val STOP_PIN_SCALE = 0.85f

/** The playback dot, as a share of the child's pin size. */
private const val PLAYBACK_DOT_SCALE = 0.42f

/** The child's face at the replayed moment, larger than on the live map as in the prototype. */
internal const val PLAYBACK_PIN_SCALE = 1.3f

/** Stroke widths of an area being drawn: its outline once closed, and the line before that. */
private const val DRAFT_AREA_STROKE_PX = 5f
private const val DRAFT_LINE_STROKE_PX = 6f

/** The colours, sizes (in px) and place-icon painters the map's overlays draw with. */
internal class MapPalette(
    val accent: Color,
    val placePx: Float,
    val childPx: Float,
    val labelPx: Float,
    val vertexPx: Float,
    val routeCorePx: Float,
    val routeCasingPx: Float,
    private val iconPainters: Map<String, Painter>,
) {
    fun painterFor(key: String): Painter? = iconPainters[key] ?: iconPainters["place"]
}

@Composable
internal fun rememberMapPalette(): MapPalette {
    val accent = AppTheme.colors.accent
    val density = LocalDensity.current
    // Painters are stable (vectors are constant); build the lookup map once rather
    // than reallocating it on every recomposition of this screen.
    val painterPairs = PlaceIcons.options.map { (key, vector) -> key to rememberVectorPainter(vector) }
    val iconPainters: Map<String, Painter> = remember(painterPairs.size) { painterPairs.toMap() }
    return with(density) {
        MapPalette(
            accent = accent,
            placePx = 36.dp.toPx(),
            childPx = 66.dp.toPx(),
            labelPx = 14.5.sp.toPx(),
            vertexPx = 18.dp.toPx(),
            routeCorePx = 4.dp.toPx(),
            routeCasingPx = 6.dp.toPx(),
            iconPainters = iconPainters,
        )
    }
}

/** How far from the middle of a saved place's pin a tap still counts as on it: half the pin, and a finger's width more. */
private const val PLACE_TAP_REACH = 0.9f

/** The saved place whose pin a tap at [tapLat], [tapLng] landed on, if any; the one drawn last (on top) wins. */
internal fun placeTapped(
    controller: OpenFreeMapController,
    places: List<Geofence>,
    tapLat: Double,
    tapLng: Double,
    placePx: Float,
): Geofence? {
    val tap = controller.toScreen(tapLat, tapLng) ?: return null
    return places.lastOrNull { place ->
        val pin = controller.toScreen(place.latitude, place.longitude) ?: return@lastOrNull false
        (pin - tap).getDistance() <= placePx * PLACE_TAP_REACH
    }
}

/** The numbered stop of the day's replay a tap at [tapLat], [tapLng] landed on, if any; the one drawn last (on top) wins. */
internal fun stopTapped(
    controller: OpenFreeMapController,
    stops: List<TravelStopItem>,
    stopNumbers: Map<String, Int>,
    tapLat: Double,
    tapLng: Double,
    placePx: Float,
): TravelStopItem? {
    val tap = controller.toScreen(tapLat, tapLng) ?: return null
    return stops.lastOrNull { item ->
        if (item.stop.id !in stopNumbers) return@lastOrNull false
        val pin = controller.toScreen(item.stop.latitude, item.stop.longitude) ?: return@lastOrNull false
        (pin - tap).getDistance() <= placePx * PLACE_TAP_REACH
    }
}

/** Saved places: their circles or areas (faint in history mode, for context) and, live, their pins. */
internal fun DrawScope.drawSavedPlaces(
    controller: OpenFreeMapController,
    geofences: List<Geofence>,
    historyMode: Boolean,
    palette: MapPalette,
) {
    val accent = palette.accent
    val placeAlpha = if (historyMode) HISTORY_PLACE_ALPHA else 1f
    geofences.forEach { g ->
        if (g.shape == GeofenceShape.POLYGON && g.points.size >= MIN_POLYGON_POINTS) {
            drawGeoPolygon(
                controller,
                g.points.map { it.latitude to it.longitude },
                fill = accent.copy(alpha = 0.18f * placeAlpha),
                stroke = accent.copy(alpha = placeAlpha),
                strokeWidthPx = 5f,
            )
        } else {
            drawGeoCircle(
                controller,
                g.latitude, g.longitude, g.radiusMeters.toDouble(),
                fill = accent.copy(alpha = 0.15f * placeAlpha),
                stroke = accent.copy(alpha = placeAlpha),
                strokeWidthPx = 4f,
            )
        }
        if (!historyMode) {
            drawMapMarker(controller, g.latitude, g.longitude, accent, palette.placePx, icon = palette.painterFor(g.icon))
        }
    }
}

/**
 * Playback at time [t]: the path split at the dot (road ahead blue, travelled
 * green), broken across dead-zone GAPS (no signal/GPS) so a tunnel doesn't render
 * as a false straight line — a dashed grey connector marks each gap instead —
 * plus the numbered stops and the child at that moment.
 */
internal fun DrawScope.drawPlayback(
    controller: OpenFreeMapController,
    trail: List<TrailPoint>,
    segments: List<List<TrailPoint>>,
    t: Long,
    stops: List<TravelStopItem>,
    stopNumbers: Map<String, Int>,
    palette: MapPalette,
    /** The child whose day it is: their face marks the moment, with the time as its tag (prototype). Null: a plain dot. */
    who: PinIdentity? = null,
) {
    val cur = positionAt(trail, t)
    segments.forEach { seg ->
        val travelled = seg.filter { it.timestampMillis <= t }.map { it.latitude to it.longitude }
        val remaining = seg.filter { it.timestampMillis > t }.map { it.latitude to it.longitude }
        // If the dot falls inside this segment, stitch it to both halves.
        val inSeg = cur != null && t in seg.first().timestampMillis..seg.last().timestampMillis
        val travelledPts = if (inSeg) travelled + cur!! else travelled
        val remainingPts = if (inSeg) listOf(cur!!) + remaining else remaining
        drawGeoRoute(
            controller,
            remainingPts,
            core = RouteCore,
            casing = RouteCasing,
            coreWidthPx = palette.routeCorePx,
            casingWidthPx = palette.routeCasingPx,
        )
        drawGeoRoute(
            controller,
            travelledPts,
            core = RouteGreen,
            casing = RouteGreenCasing,
            coreWidthPx = palette.routeCorePx,
            casingWidthPx = palette.routeCasingPx,
        )
    }
    drawGapConnectors(controller, segments, palette)
    stops.forEach { s ->
        val n = stopNumbers[s.stop.id]
        if (n != null) {
            drawNumberedMarker(
                controller,
                s.stop.latitude,
                s.stop.longitude,
                palette.accent.copy(alpha = STOP_PIN_ALPHA),
                palette.placePx * STOP_PIN_SCALE,
                n,
            )
        }
    }
    cur?.let { (la, ln) ->
        if (who != null) {
            drawChildPin(controller, la, ln, who.copy(name = timeLabel(t)), palette.childPx * PLAYBACK_PIN_SCALE, palette.labelPx)
        } else {
            drawLiveDot(controller, la, ln, RouteGreen, palette.childPx * PLAYBACK_DOT_SCALE)
        }
    }
}

/** Dashed connectors across the gaps between [segments]. */
private fun DrawScope.drawGapConnectors(controller: OpenFreeMapController, segments: List<List<TrailPoint>>, palette: MapPalette) {
    for (i in 0 until segments.size - 1) {
        val a = segments[i].last()
        val b = segments[i + 1].first()
        val pa = controller.toScreen(a.latitude, a.longitude)
        val pb = controller.toScreen(b.latitude, b.longitude)
        if (pa != null && pb != null) {
            drawLine(
                color = GapConnector,
                start = pa,
                end = pb,
                strokeWidth = palette.routeCorePx * 0.7f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(GAP_DASH_PX, GAP_DASH_PX)),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** The place being added: a pin with its radius, or the area's outline and corners so far. */
internal fun DrawScope.drawDraft(
    controller: OpenFreeMapController,
    mode: DrawMode,
    pending: Pair<Double, Double>?,
    pendingRadius: Float,
    selectedIcon: String,
    area: List<Pair<Double, Double>>,
    palette: MapPalette,
) {
    val accent = palette.accent
    if (mode == DrawMode.PIN) {
        pending?.let { (la, ln) ->
            // The radius being set in the sheet, so the parent sees what it covers.
            drawGeoCircle(
                controller, la, ln, pendingRadius.toDouble(),
                fill = accent.copy(alpha = 0.18f),
                stroke = accent,
                strokeWidthPx = 4f,
            )
            drawMapMarker(controller, la, ln, accent, palette.placePx, icon = palette.painterFor(selectedIcon))
        }
    } else {
        when {
            area.size >= MIN_POLYGON_POINTS -> drawGeoPolygon(controller, area, accent.copy(alpha = 0.22f), accent, DRAFT_AREA_STROKE_PX)
            area.size == 2 -> drawGeoPolyline(controller, area, accent, DRAFT_LINE_STROKE_PX)
        }
        area.forEach { (la, ln) -> drawVertex(controller, la, ln, accent, palette.vertexPx) }
    }
}

/**
 * The live fix's accuracy ring (static); the pulsing pin itself is drawn in the
 * pulse overlay so this (expensive) layer doesn't repaint every animation frame.
 */
internal fun DrawScope.drawAccuracyRing(controller: OpenFreeMapController, loc: ChildLocation?, accent: Color) {
    loc?.let {
        if (it.accuracyMeters > 0f) {
            drawGeoCircle(
                controller,
                it.latitude, it.longitude, it.accuracyMeters.toDouble(),
                fill = accent.copy(alpha = 0.12f),
                stroke = accent.copy(alpha = 0.4f),
                strokeWidthPx = 2f,
            )
        }
    }
}

/** A repeating 0→1 pulse, 1.9 s a round, for the pin of a child on the move; 0 (no ring) when not asked to [animate]. */
@Composable
internal fun liveLocationPulse(animate: Boolean): Float {
    if (!animate) return 0f
    val transition = rememberInfiniteTransition(label = "livePulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
    return pulse
}
