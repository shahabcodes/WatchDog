package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.shahaabapps.watchdog.util.OpenFreeMapController

/**
 * The child's live location as their avatar: a gradient disc (the same colours
 * as their avatar everywhere else) with their initial, and a name tag under it,
 * so a parent of two can tell whose location this is. [faded] dims an old fix;
 * [pulse] (0..1) draws the expanding "live" ring.
 */
fun DrawScope.drawChildPin(
    controller: OpenFreeMapController,
    lat: Double,
    lng: Double,
    colors: List<Color>,
    initial: String,
    name: String?,
    diameterPx: Float,
    labelTextPx: Float,
    pulse: Float = 0f,
    faded: Boolean = false,
) {
    val o = controller.toScreen(lat, lng) ?: return
    val r = diameterPx / 2f
    val alpha = if (faded) 0.55f else 1f
    val main = colors.firstOrNull() ?: Color(0xFF3B6FF6)
    if (pulse > 0f) {
        drawCircle(
            color = main.copy(alpha = 0.32f * (1f - pulse) * alpha),
            radius = r * 1.05f + pulse * r * 1.6f,
            center = o,
        )
    }
    // Soft drop shadow, white ring, gradient disc.
    drawCircle(color = Color.Black.copy(alpha = 0.18f * alpha), radius = r, center = Offset(o.x, o.y + r * 0.18f))
    drawCircle(color = Color.White.copy(alpha = alpha), radius = r, center = o)
    drawCircle(
        brush = Brush.linearGradient(
            colors.ifEmpty { listOf(main, main) },
            start = Offset(o.x - r, o.y - r),
            end = Offset(o.x + r, o.y + r),
        ),
        radius = r * 0.86f,
        center = o,
        alpha = alpha,
    )
    val canvas = drawContext.canvas.nativeCanvas
    val initialPaint = android.graphics.Paint().apply {
        color = Color.White.copy(alpha = alpha).toArgb()
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = r * 0.95f
        isFakeBoldText = true
        isAntiAlias = true
    }
    canvas.drawText(initial, o.x, o.y - (initialPaint.descent() + initialPaint.ascent()) / 2f, initialPaint)

    if (name.isNullOrBlank()) return
    val labelPaint = android.graphics.Paint().apply {
        color = Color(0xFF1C1C1E).copy(alpha = alpha).toArgb()
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = labelTextPx
        isFakeBoldText = true
        isAntiAlias = true
    }
    val padX = labelTextPx * 0.6f
    val padY = labelTextPx * 0.3f
    val textW = labelPaint.measureText(name)
    val boxH = labelTextPx + padY * 2f
    val top = o.y + r + labelTextPx * 0.35f
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.14f * alpha),
        topLeft = Offset(o.x - textW / 2f - padX, top + 2f),
        size = Size(textW + padX * 2f, boxH),
        cornerRadius = CornerRadius(boxH / 2f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = alpha),
        topLeft = Offset(o.x - textW / 2f - padX, top),
        size = Size(textW + padX * 2f, boxH),
        cornerRadius = CornerRadius(boxH / 2f),
    )
    val baseline = top + boxH / 2f - (labelPaint.descent() + labelPaint.ascent()) / 2f
    canvas.drawText(name, o.x, baseline, labelPaint)
}
