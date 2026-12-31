package com.shahaabapps.watchdog.feature.geofence

import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.util.MIN_POLYGON_POINTS
import com.shahaabapps.watchdog.util.OpenFreeMapController
import com.shahaabapps.watchdog.util.drawGeoCircle
import com.shahaabapps.watchdog.util.drawGeoRoute

private val GapConnector = Color(0xFF9AA0A6)

/** Dash and gap length of the line bridging a trail gap, in px. */
private const val GAP_DASH_PX = 12f

/** How many laid-out words the map keeps: the stops' numbers and the places' names. */
private const val MEASURED_WORDS = 32

/** The sizes (in px), letters and place-icon painters the map's overlays draw with. */
internal class MapPalette(
    val accent: Color,
    val childPx: Float,
    val labelPx: Float,
    /** The way to where the replay stands: the line itself, and with its white edge. */
    val routeCorePx: Float,
    val routeCasingPx: Float,
    /** The day's earlier ways. */
    val routeThinPx: Float,
    val measurer: TextMeasurer,
    /** The app's own letters, for the tag under a child's face. */
    val tagLetters: Typeface?,
    private val iconPainters: Map<String, Painter>,
) {
    fun painterFor(key: String?): Painter = iconPainters[key] ?: iconPainters.getValue("place")
}

@Composable
internal fun rememberMapPalette(): MapPalette {
    val accent = AppTheme.colors.accent
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(MEASURED_WORDS)
    val letters by LocalFontFamilyResolver.current.resolve(OkType.label.fontFamily, FontWeight.SemiBold)
    // Painters are stable (vectors are constant); build the lookup map once rather
    // than reallocating it on every recomposition of this screen.
    val painterPairs = PlaceIcons.options.map { (key, vector) -> key to rememberVectorPainter(vector) }
    val iconPainters: Map<String, Painter> = remember(painterPairs.size) { painterPairs.toMap() }
    return with(density) {
        MapPalette(
            accent = accent,
            childPx = 66.dp.toPx(),
            labelPx = 14.5.sp.toPx(),
            routeCorePx = 4.dp.toPx(),
            routeCasingPx = 7.dp.toPx(),
            routeThinPx = 3.dp.toPx(),
            measurer = measurer,
            tagLetters = letters as? Typeface,
            iconPainters = iconPainters,
        )
    }
}

/** The numbered stop of the day's replay a tap at [tapLat], [tapLng] landed on, if any; the one drawn last (on top) wins. */
internal fun Density.stopTapped(
    controller: OpenFreeMapController,
    stops: List<TravelStopItem>,
    stopNumbers: Map<String, Int>,
    tapLat: Double,
    tapLng: Double,
): TravelStopItem? {
    val tap = controller.toScreen(tapLat, tapLng) ?: return null
    return stops.lastOrNull { item ->
        val at = controller.toScreen(item.stop.latitude, item.stop.longitude)
        item.stop.id in stopNumbers && at != null && onStopMark(at, tap)
    }
}

/** The ground each saved place covers: its circle, or its drawn area. */
internal fun DrawScope.drawPlaceGrounds(controller: OpenFreeMapController, geofences: List<Geofence>) {
    geofences.forEach { g ->
        if (g.shape == GeofenceShape.POLYGON && g.points.size >= MIN_POLYGON_POINTS) {
            drawAreaGround(controller, g.points.map { it.latitude to it.longitude })
        } else {
            drawPlaceGround(controller, g.latitude, g.longitude, g.radiusMeters.toDouble())
        }
    }
}

/** A child's day as the map draws it: the path, broken where there was no position, its stops, and the child's own colour. */
internal class DayOnMap(
    val trail: List<TrailPoint>,
    val segments: List<List<TrailPoint>>,
    val stops: List<TravelStopItem>,
    val stopNumbers: Map<String, Int>,
    /** The way the replay is on, and the paler colour of the ways before it. */
    val color: Color,
    val pale: Color,
)

/**
 * The day's path up to the moment [t], and no further: the way they were last on in the child's
 * colour with a white edge, the ways before it paler. It is broken across dead-zone GAPS, where no
 * position came in, so a tunnel doesn't render as a false straight line: a dashed grey connector
 * marks each gap instead.
 */
internal fun DrawScope.drawDayPath(controller: OpenFreeMapController, day: DayOnMap, t: Long, palette: MapPalette) {
    val here = positionAt(day.trail, t)
    val turn = lastWayStart(day.stops, t)
    day.segments.forEach { segment ->
        val seen = segment.filter { it.timestampMillis <= t }
        val before = seen.filter { it.timestampMillis <= turn }.map { it.latitude to it.longitude }
        val after = seen.filter { it.timestampMillis > turn }.map { it.latitude to it.longitude }
        // The last way starts where the one before it ended, and ends where the child is at that moment.
        val inSegment = t in segment.first().timestampMillis..segment.last().timestampMillis
        val last = listOfNotNull(before.lastOrNull()) + after + listOfNotNull(here.takeIf { inSegment })
        drawGeoRoute(controller, before, day.pale, day.pale, palette.routeThinPx, palette.routeThinPx)
        drawGeoRoute(controller, last, day.color, Color.White, palette.routeCorePx, palette.routeCasingPx)
    }
    drawGapConnectors(controller, day.segments, t, here, palette)
}

/** The day's numbered stops, all of them, whatever moment the replay stands at. */
internal fun DrawScope.drawDayStops(controller: OpenFreeMapController, day: DayOnMap, palette: MapPalette) {
    day.stops.forEach { item ->
        day.stopNumbers[item.stop.id]?.let { drawStopMark(controller, item.stop.latitude, item.stop.longitude, it, palette) }
    }
}

/** Dashed connectors across the gaps between [segments] that began before [t]; the one [t] falls in stops at the child ([here]). */
private fun DrawScope.drawGapConnectors(
    controller: OpenFreeMapController,
    segments: List<List<TrailPoint>>,
    t: Long,
    here: Pair<Double, Double>?,
    palette: MapPalette,
) {
    segments.zipWithNext { before, after ->
        val a = before.last()
        val b = after.first()
        if (a.timestampMillis >= t) return@zipWithNext
        val end = if (b.timestampMillis <= t) b.latitude to b.longitude else here
        val from = controller.toScreen(a.latitude, a.longitude)
        val to: Offset? = end?.let { controller.toScreen(it.first, it.second) }
        if (from != null && to != null) {
            drawLine(
                color = GapConnector,
                start = from,
                end = to,
                strokeWidth = palette.routeThinPx,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(GAP_DASH_PX, GAP_DASH_PX)),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** The place being added: the ground it will cover, or the area so far and its corners. */
internal fun DrawScope.drawDraft(controller: OpenFreeMapController, draft: PlaceDraft) {
    if (draft.mode == DrawMode.PIN) {
        // The radius being set on its page, so the parent sees what it covers.
        draft.pending?.let { (la, ln) -> drawPlaceGround(controller, la, ln, draft.pendingRadius.toDouble()) }
    } else {
        drawAreaGround(controller, draft.area)
        draft.area.forEach { (la, ln) -> drawCornerMark(controller, la, ln) }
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
internal fun liveLocationPulse(animate: Boolean): Float = rememberPulse(animate).value

/** The same pulse, to be read while drawing: what shows it is then drawn again, not built again. */
@Composable
internal fun rememberPulse(animate: Boolean): State<Float> {
    if (!animate) return remember { mutableFloatStateOf(0f) }
    val transition = rememberInfiniteTransition(label = "livePulse")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
}

private const val PULSE_MS = 1900
