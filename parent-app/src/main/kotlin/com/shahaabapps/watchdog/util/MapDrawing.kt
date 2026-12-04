package com.shahaabapps.watchdog.util

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter

// ---- Draw helpers (call inside the OpenFreeMap `overlay` DrawScope) ----

/** Below this many points a route is drawn as straight segments. */
private const val MIN_SMOOTH_POINTS = 3

/** Catmull-Rom to Bezier: control points sit a sixth of the neighbour span away. */
private const val CATMULL_ROM_DIVISOR = 6f

/** Marker icon size, as a share of the marker's diameter. */
private const val MARKER_ICON_SCALE = 0.55f

/** How far a marker's drop shadow sits below it, as a share of its radius. */
private const val MARKER_SHADOW_DROP = 0.32f

/** A numbered marker's text size, as a share of its diameter. */
private const val MARKER_NUMBER_SCALE = 0.5f

/** The live dot's halo, as a multiple of its core diameter. */
private const val LIVE_HALO_SCALE = 2.8f

/** The live dot's pulse ring: where it starts (times the core radius) and how far it grows (times the core diameter). */
private const val PULSE_START_SCALE = 1.1f
private const val PULSE_GROWTH_SCALE = 1.8f

fun DrawScope.drawGeoCircle(
    controller: OpenFreeMapController,
    lat: Double,
    lng: Double,
    radiusMeters: Double,
    fill: Color,
    stroke: Color,
    strokeWidthPx: Float,
) {
    val center = controller.toScreen(lat, lng) ?: return
    val r = controller.pixelsForMeters(lat, radiusMeters)
    if (r <= 0f) return
    drawCircle(color = fill, radius = r, center = center)
    drawCircle(color = stroke, radius = r, center = center, style = Stroke(width = strokeWidthPx))
}

fun DrawScope.drawGeoPolygon(
    controller: OpenFreeMapController,
    points: List<Pair<Double, Double>>,
    fill: Color,
    stroke: Color,
    strokeWidthPx: Float,
) {
    if (points.size < MIN_POLYGON_POINTS) return
    val path = Path()
    points.forEachIndexed { i, (la, ln) ->
        val o = controller.toScreen(la, ln) ?: return
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    path.close()
    drawPath(path, color = fill)
    drawPath(path, color = stroke, style = Stroke(width = strokeWidthPx))
}

fun DrawScope.drawGeoPolyline(
    controller: OpenFreeMapController,
    points: List<Pair<Double, Double>>,
    color: Color,
    widthPx: Float,
) {
    if (points.size < 2) return
    for (run in visibleRuns(controller, points)) {
        val path = Path()
        run.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        drawPath(path, color = color, style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * A Google-Maps-navigation-style route line: a darker casing under a lighter
 * core, smoothed into a flowing curve (Catmull-Rom spline) instead of jagged
 * straight segments, with rounded caps/joins.
 */
fun DrawScope.drawGeoRoute(
    controller: OpenFreeMapController,
    points: List<Pair<Double, Double>>,
    core: Color,
    casing: Color,
    coreWidthPx: Float,
    casingWidthPx: Float,
) {
    if (points.size < 2) return
    // Draw each visible run separately, so a hidden point (e.g. behind the tilted
    // camera) breaks the line instead of aborting it or drawing a stray spur.
    for (run in visibleRuns(controller, points)) {
        val path = smoothPath(run)
        drawPath(path, color = casing, style = Stroke(width = casingWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color = core, style = Stroke(width = coreWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Builds a smooth curve through [pts] using a Catmull-Rom → cubic Bézier conversion. */
private fun smoothPath(pts: List<Offset>): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts[0].x, pts[0].y)
    if (pts.size < MIN_SMOOTH_POINTS) {
        for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
        return path
    }
    for (i in 0 until pts.size - 1) {
        val p0 = pts[if (i - 1 < 0) 0 else i - 1]
        val p1 = pts[i]
        val p2 = pts[i + 1]
        val p3 = pts[if (i + 2 >= pts.size) pts.size - 1 else i + 2]
        val c1x = p1.x + (p2.x - p0.x) / CATMULL_ROM_DIVISOR
        val c1y = p1.y + (p2.y - p0.y) / CATMULL_ROM_DIVISOR
        val c2x = p2.x - (p3.x - p1.x) / CATMULL_ROM_DIVISOR
        val c2y = p2.y - (p3.y - p1.y) / CATMULL_ROM_DIVISOR
        path.cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
    }
    return path
}

/** A circular themed badge with a tinted icon, like the old Google map markers. */
fun DrawScope.drawMapMarker(
    controller: OpenFreeMapController,
    lat: Double,
    lng: Double,
    accent: Color,
    diameterPx: Float,
    icon: Painter? = null,
    iconPx: Float = diameterPx * MARKER_ICON_SCALE,
    ring: Color = Color.White,
) {
    val o = controller.toScreen(lat, lng) ?: return
    val r = diameterPx / 2f
    drawMarkerDisc(o, r, ring, accent)
    if (icon != null) {
        translate(left = o.x - iconPx / 2f, top = o.y - iconPx / 2f) {
            with(icon) { draw(size = Size(iconPx, iconPx), colorFilter = ColorFilter.tint(Color.White)) }
        }
    }
}

/** A stop pin with a chronological number, matching the timeline list. */
fun DrawScope.drawNumberedMarker(
    controller: OpenFreeMapController,
    lat: Double,
    lng: Double,
    accent: Color,
    diameterPx: Float,
    number: Int,
    ring: Color = Color.White,
) {
    val o = controller.toScreen(lat, lng) ?: return
    val r = diameterPx / 2f
    drawMarkerDisc(o, r, ring, accent)
    val paint = Paint().apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = diameterPx * MARKER_NUMBER_SCALE
        isFakeBoldText = true
        isAntiAlias = true
    }
    val baseline = o.y - (paint.descent() + paint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(number.toString(), o.x, baseline, paint)
}

/** A marker's soft drop shadow (for depth), [ring] border and [accent] disc. */
private fun DrawScope.drawMarkerDisc(o: Offset, r: Float, ring: Color, accent: Color) {
    drawCircle(color = Color.Black.copy(alpha = 0.16f), radius = r * 0.98f, center = Offset(o.x, o.y + r * MARKER_SHADOW_DROP))
    drawCircle(color = ring, radius = r, center = o)
    drawCircle(color = accent, radius = r * 0.84f, center = o)
}

/** A Google-Maps-style "current location" dot: soft halo + white-bordered core. */
fun DrawScope.drawLiveDot(
    controller: OpenFreeMapController,
    lat: Double,
    lng: Double,
    accent: Color,
    coreDiameterPx: Float,
    haloDiameterPx: Float = coreDiameterPx * LIVE_HALO_SCALE,
    pulse: Float = 0f,
) {
    val o = controller.toScreen(lat, lng) ?: return
    val core = coreDiameterPx / 2f
    // Expanding pulse ring (0..1), fading as it grows.
    if (pulse > 0f) {
        val pr = core * PULSE_START_SCALE + pulse * coreDiameterPx * PULSE_GROWTH_SCALE
        drawCircle(color = accent.copy(alpha = 0.32f * (1f - pulse)), radius = pr, center = o)
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.08f), Color.Transparent),
            center = o,
            radius = haloDiameterPx / 2f,
        ),
        radius = haloDiameterPx / 2f,
        center = o,
    )
    drawCircle(color = Color.White, radius = core * 1.5f, center = o)
    drawCircle(color = accent, radius = core, center = o)
    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = core * 0.32f, center = o)
}

/** A small hollow vertex dot for area drawing. */
fun DrawScope.drawVertex(
    controller: OpenFreeMapController,
    lat: Double,
    lng: Double,
    accent: Color,
    diameterPx: Float,
) {
    val o = controller.toScreen(lat, lng) ?: return
    val r = diameterPx / 2f
    drawCircle(color = Color.White, radius = r, center = o)
    drawCircle(color = accent, radius = r, center = o, style = Stroke(width = diameterPx * 0.12f))
    drawCircle(color = accent, radius = r * 0.5f, center = o)
}

/** Splits projected points into runs of consecutive visible points (nulls break a run). */
private fun visibleRuns(controller: OpenFreeMapController, points: List<Pair<Double, Double>>): List<List<Offset>> {
    val runs = ArrayList<List<Offset>>()
    var cur = ArrayList<Offset>()
    for ((la, ln) in points) {
        val o = controller.toScreen(la, ln)
        if (o == null) {
            if (cur.size >= 2) runs.add(cur)
            cur = ArrayList()
        } else {
            cur.add(o)
        }
    }
    if (cur.size >= 2) runs.add(cur)
    return runs
}
