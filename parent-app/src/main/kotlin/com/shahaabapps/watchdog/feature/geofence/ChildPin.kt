package com.shahaabapps.watchdog.feature.geofence

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.shahaabapps.watchdog.util.OpenFreeMapController

/** Whose pin it is: their avatar colours, initial and (optional) name tag. */
data class PinIdentity(val colors: List<Color>, val initial: String, val name: String?)

/** Opacity of a pin whose fix is old. */
private const val FADED_ALPHA = 0.55f

/** Pin colour when the child has no avatar colours. */
private val DefaultPinColor = Color(0xFF3B6FF6)

/** Name tag text colour. */
private val TagTextColor = Color(0xFF1C1C1E)

/** How far the drop shadow sits below the disc, as a share of the radius. */
private const val SHADOW_DROP = 0.18f

/** The initial's text size, as a share of the radius. */
private const val INITIAL_TEXT_SCALE = 0.95f

/** The name tag's padding and gap under the disc, as shares of the label text size. */
private const val TAG_PAD_X = 0.6f
private const val TAG_PAD_Y = 0.3f
private const val TAG_GAP = 0.35f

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
    who: PinIdentity,
    diameterPx: Float,
    labelTextPx: Float,
    pulse: Float = 0f,
    faded: Boolean = false,
) {
    val o = controller.toScreen(lat, lng) ?: return
    val r = diameterPx / 2f
    val alpha = if (faded) FADED_ALPHA else 1f
    val main = who.colors.firstOrNull() ?: DefaultPinColor
    if (pulse > 0f) {
        drawCircle(
            color = main.copy(alpha = 0.32f * (1f - pulse) * alpha),
            radius = r * 1.05f + pulse * r * 1.6f,
            center = o,
        )
    }
    drawPinDisc(o, r, who.colors.ifEmpty { listOf(main, main) }, alpha)
    val canvas = drawContext.canvas.nativeCanvas
    val initialPaint = Paint().apply {
        color = Color.White.copy(alpha = alpha).toArgb()
        textAlign = Paint.Align.CENTER
        textSize = r * INITIAL_TEXT_SCALE
        isFakeBoldText = true
        isAntiAlias = true
    }
    canvas.drawText(who.initial, o.x, o.y - (initialPaint.descent() + initialPaint.ascent()) / 2f, initialPaint)

    if (who.name.isNullOrBlank()) return
    drawNameTag(who.name, Offset(o.x, o.y + r + labelTextPx * TAG_GAP), labelTextPx, alpha)
}

/** Soft drop shadow, white ring, gradient disc. */
private fun DrawScope.drawPinDisc(o: Offset, r: Float, colors: List<Color>, alpha: Float) {
    drawCircle(color = Color.Black.copy(alpha = 0.18f * alpha), radius = r, center = Offset(o.x, o.y + r * SHADOW_DROP))
    drawCircle(color = Color.White.copy(alpha = alpha), radius = r, center = o)
    drawCircle(
        brush = Brush.linearGradient(
            colors,
            start = Offset(o.x - r, o.y - r),
            end = Offset(o.x + r, o.y + r),
        ),
        radius = r * 0.86f,
        center = o,
        alpha = alpha,
    )
}

/** A white pill with [name] in it, centred horizontally on [topCenter]. */
private fun DrawScope.drawNameTag(name: String, topCenter: Offset, labelTextPx: Float, alpha: Float) {
    val labelPaint = Paint().apply {
        color = TagTextColor.copy(alpha = alpha).toArgb()
        textAlign = Paint.Align.CENTER
        textSize = labelTextPx
        isFakeBoldText = true
        isAntiAlias = true
    }
    val padX = labelTextPx * TAG_PAD_X
    val padY = labelTextPx * TAG_PAD_Y
    val textW = labelPaint.measureText(name)
    val boxH = labelTextPx + padY * 2f
    val top = topCenter.y
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.14f * alpha),
        topLeft = Offset(topCenter.x - textW / 2f - padX, top + 2f),
        size = Size(textW + padX * 2f, boxH),
        cornerRadius = CornerRadius(boxH / 2f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = alpha),
        topLeft = Offset(topCenter.x - textW / 2f - padX, top),
        size = Size(textW + padX * 2f, boxH),
        cornerRadius = CornerRadius(boxH / 2f),
    )
    val baseline = top + boxH / 2f - (labelPaint.descent() + labelPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(name, topCenter.x, baseline, labelPaint)
}
