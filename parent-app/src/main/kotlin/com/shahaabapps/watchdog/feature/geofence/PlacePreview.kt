package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.util.METERS_PER_DEGREE_LAT
import com.shahaabapps.watchdog.util.MIN_POLYGON_POINTS
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.OpenFreeMapSnapshot
import com.shahaabapps.watchdog.util.snapshotHalfSpanDegrees
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln

// The small still map at the top of a place sheet (prototype "pmap"): the place's
// pin with its circle, or its drawn area. A picture, not a second live map.

/**
 * Where the still map looks, and where things fall on it. The picture is drawn
 * [drawnH] pixels tall and its bottom band cut off (see OpenFreeMapSnapshot), so
 * the camera sits a little south of the place to keep it in the middle of what shows.
 */
internal class PreviewFrame(
    val lat: Double,
    val lng: Double,
    val zoom: Double,
    private val halfLat: Double,
    private val halfLng: Double,
    private val widthPx: Int,
    private val drawnH: Int,
) {
    fun spot(pointLat: Double, pointLng: Double): Offset = Offset(
        x = widthPx / 2f + ((pointLng - lng) / halfLng * widthPx / 2).toFloat(),
        y = drawnH / 2f - ((pointLat - lat) / halfLat * drawnH / 2).toFloat(),
    )

    fun pixels(meters: Float): Float = (meters / METERS_PER_DEGREE_LAT / halfLat * drawnH / 2).toFloat()
}

/**
 * A frame that holds the whole place: its [area] when one is drawn, else the circle
 * of [radiusMeters] around it. The zoom moves in whole steps, so sliding the size
 * redraws the circle at once and the streets only now and then.
 */
internal fun previewFrame(
    lat: Double,
    lng: Double,
    radiusMeters: Float,
    area: List<Pair<Double, Double>>,
    widthPx: Int,
    heightPx: Int,
    drawnH: Int,
): PreviewFrame {
    val drawn = area.size >= MIN_POLYGON_POINTS
    val midLat = if (drawn) (area.maxOf { it.first } + area.minOf { it.first }) / 2 else lat
    val midLng = if (drawn) (area.maxOf { it.second } + area.minOf { it.second }) / 2 else lng
    val shrink = cos(Math.toRadians(midLat)).coerceAtLeast(MIN_COS)
    val spanLat = if (drawn) area.maxOf { it.first } - midLat else radiusMeters / METERS_PER_DEGREE_LAT
    val spanLng = if (drawn) area.maxOf { it.second } - midLng else radiusMeters / (METERS_PER_DEGREE_LAT * shrink)
    val innerW = (widthPx * INNER).toInt().coerceAtLeast(1)
    val innerH = (heightPx * INNER).toInt().coerceAtLeast(1)
    // What the inner part covers at zoom 0; each zoom level halves it.
    val (lat0, lng0) = snapshotHalfSpanDegrees(midLat, 0.0, innerW, innerH)
    val zoom = floor(minOf(levelFor(lat0, spanLat), levelFor(lng0, spanLng))).coerceIn(MIN_ZOOM, MAX_ZOOM)
    val (halfLat, halfLng) = snapshotHalfSpanDegrees(midLat, zoom, widthPx, drawnH)
    val south = halfLat * (drawnH - heightPx) / drawnH
    return PreviewFrame(midLat - south, midLng, zoom, halfLat, halfLng, widthPx, drawnH)
}

private fun levelFor(full: Double, half: Double): Double = if (half > 0) ln(full / half) / ln(2.0) else MAX_ZOOM

/** The still map of one place. Nothing on it can be tapped, and a screen reader skips it. */
@Composable
internal fun PlacePreview(
    lat: Double,
    lng: Double,
    radiusMeters: Float,
    /** The drawn area's corners (lat, lng); empty for a place with a circle. */
    area: List<Pair<Double, Double>>,
    icon: String,
    style: MapStyle,
    modifier: Modifier = Modifier,
) {
    val accent = AppTheme.colors.accent
    val pin = rememberVectorPainter(PlaceIcons.forKey(icon))
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(PREVIEW_HEIGHT)
            .clip(Shapes.listCard)
            .background(AppTheme.colors.soft)
            .clearAndSetSemantics { },
    ) {
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        val drawnH = heightPx + with(LocalDensity.current) { SNAPSHOT_CROP.toPx() }.toInt()
        val frame = remember(lat, lng, radiusMeters, area, widthPx, heightPx) {
            previewFrame(lat, lng, radiusMeters, area, widthPx, heightPx, drawnH)
        }
        OpenFreeMapSnapshot(
            lat = frame.lat,
            lng = frame.lng,
            zoom = frame.zoom,
            style = style,
            showDot = false,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            if (area.size >= MIN_POLYGON_POINTS) {
                drawArea(area.map { frame.spot(it.first, it.second) }, accent)
            } else {
                val middle = frame.spot(lat, lng)
                val radius = frame.pixels(radiusMeters)
                drawCircle(accent.copy(alpha = FILL_ALPHA), radius = radius, center = middle)
                drawCircle(accent, radius = radius, center = middle, style = Stroke(width = EDGE.toPx()))
            }
            drawPin(frame.spot(lat, lng), accent, pin)
        }
    }
}

private fun DrawScope.drawArea(corners: List<Offset>, accent: Color) {
    val path = Path()
    corners.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
    path.close()
    drawPath(path, color = accent.copy(alpha = FILL_ALPHA))
    drawPath(path, color = accent, style = Stroke(width = EDGE.toPx()))
}

/** The place's round pin, as on the live map: a white edge, the accent, its icon in white. */
private fun DrawScope.drawPin(at: Offset, accent: Color, icon: Painter) {
    val r = PIN.toPx() / 2f
    drawCircle(Color.White, radius = r, center = at)
    drawCircle(accent, radius = r * PIN_FILL, center = at)
    val side = r * 2f * PIN_ICON
    translate(left = at.x - side / 2f, top = at.y - side / 2f) {
        with(icon) { draw(size = Size(side, side), colorFilter = ColorFilter.tint(Color.White)) }
    }
}

private val PREVIEW_HEIGHT = 200.dp

/** The band OpenFreeMapSnapshot draws below the picture and cuts off. */
private val SNAPSHOT_CROP = 22.dp
private val PIN = 30.dp
private val EDGE = 2.dp
private const val PIN_FILL = 0.84f
private const val PIN_ICON = 0.55f
private const val FILL_ALPHA = 0.16f

/** The place fills at most this share of the picture, so its edge never touches the frame. */
private const val INNER = 0.8f
private const val MIN_ZOOM = 3.0
private const val MAX_ZOOM = 19.0
private const val MIN_COS = 0.01
