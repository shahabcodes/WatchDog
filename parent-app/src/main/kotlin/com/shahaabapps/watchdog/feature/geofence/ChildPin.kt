package com.shahaabapps.watchdog.feature.geofence

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.shahaabapps.watchdog.util.OpenFreeMapController
import kotlin.math.roundToInt

/** Whose pin it is: their avatar colours, initial and (optional) name tag. */
data class PinIdentity(
    val colors: List<Color>,
    val initial: String,
    val name: String?,
    /** Their profile picture, drawn in place of the initial when set. */
    val photo: ImageBitmap? = null,
    /** The app's own letters for the name tag; the phone's when null. */
    val letters: Typeface? = null,
)

/** Opacity of a pin whose fix is old. */
private const val FADED_ALPHA = 0.55f

/** Pin colour when the child has no avatar colours. */
private val DefaultPinColor = Color(0xFF3B6FF6)

/** Name tag text colour. */
private val TagTextColor = Color.White
private val TagFill = Color(0xFF14213D)
private val RingBlue = Color(0xFF2468EE)

/** The two rings that spread over the ground from where a child is: how strong they start, how far they go (in the pin's radii). */
private val PulseBlue = Color(0xFF2F7BFF)
private const val PULSE_RINGS = 2
private const val PULSE_ALPHA = 0.5f
private const val PULSE_FROM = 0.35f
private const val PULSE_SPREAD = 2.35f

/** How wide a ring's band is, as a share of its size. */
private const val PULSE_BAND = 0.14f

/** The white gap between the blue ring and the face, as a share of the radius. */
private const val RING_GAP = 0.93f

/** How far the drop shadow sits below the disc, as a share of the radius. */
private const val SHADOW_DROP = 0.18f

/** The initial's text size, as a share of the radius. */
private const val INITIAL_TEXT_SCALE = 0.95f

/** The picture's radius, as a share of the pin's: the same as the gradient disc. */
private const val PHOTO_RADIUS = 0.86f

/** The name tag (prototype `.kp8 b`): 11 dp at the sides, 6 dp above and below, 11 dp corners, 5 dp under the disc. */
private val TAG_PAD_X = 11.dp
private val TAG_PAD_Y = 6.dp
private val TAG_CORNER = 11.dp
private val TAG_GAP = 5.dp

/** A letter's width as a share of the label's text size: enough to guess a name tag's width without measuring. */
private const val LETTER_WIDTH = 0.58f

/** Half the room a pin takes sideways, in px: its disc or its name tag, whichever is wider. */
internal fun pinHalfWidthPx(name: String?, diameterPx: Float, labelTextPx: Float, tagPadXPx: Float): Float {
    val tag = if (name.isNullOrBlank()) 0f else name.length * labelTextPx * LETTER_WIDTH + tagPadXPx * 2f
    return maxOf(diameterPx, tag) / 2f
}

/**
 * How far above the child's spot the middle of their pin's disc is drawn, in px: the pin stands on
 * the spot with the foot of its name tag, or of the disc itself when it has none.
 */
internal fun Density.pinLift(name: String?, diameterPx: Float, labelTextPx: Float): Float =
    diameterPx / 2f + if (name.isNullOrBlank()) 0f else TAG_GAP.toPx() + labelTextPx + TAG_PAD_Y.toPx() * 2f

/** The room left between two pins set side by side. */
private val PIN_GAP = 8.dp

/**
 * A child on the live map. [main] is the child the page is about: their pin pulses while they
 * are on the move, and dims when the fix is old.
 */
internal class MapPin(val id: String, val lat: Double, val lng: Double, val who: PinIdentity, val main: Boolean = false)

/**
 * Where the disc of each of [pins] is drawn on the screen (null when the map can't place it):
 * standing on where the child is, except that children standing together are set side by
 * side so no face or name covers another (see [spreadPins]).
 */
internal fun Density.pinSpots(
    controller: OpenFreeMapController,
    pins: List<MapPin>,
    diameterPx: Float,
    labelTextPx: Float,
): List<Offset?> {
    val at = pins.map { controller.toScreen(it.lat, it.lng) }
    val shown = at.indices.filter { at[it] != null }
    val tagHeight = labelTextPx + TAG_PAD_Y.toPx() * 2f + TAG_GAP.toPx()
    val xs = spreadPins(
        shown.map { i ->
            val o = at[i] ?: Offset.Zero
            PinSpot(o.x, o.y, pinHalfWidthPx(pins[i].who.name, diameterPx, labelTextPx, TAG_PAD_X.toPx()))
        },
        sameLine = diameterPx + tagHeight,
        gap = PIN_GAP.toPx(),
    )
    return at.mapIndexed { i, o ->
        o?.let { Offset(xs[shown.indexOf(i)], it.y - pinLift(pins[i].who.name, diameterPx, labelTextPx)) }
    }
}

/** The child whose pin (face or name tag) a tap at [tapLat], [tapLng] landed on, if any; the last drawn wins. */
internal fun Density.pinTapped(
    controller: OpenFreeMapController,
    pins: List<MapPin>,
    tapLat: Double,
    tapLng: Double,
    diameterPx: Float,
    labelTextPx: Float,
): String? {
    val tap = controller.toScreen(tapLat, tapLng) ?: return null
    val spots = pinSpots(controller, pins, diameterPx, labelTextPx)
    val r = diameterPx / 2f
    val below = r + labelTextPx + TAG_PAD_Y.toPx() * 2f + TAG_GAP.toPx()
    return pins.indices.lastOrNull { i ->
        val o = spots[i] ?: return@lastOrNull false
        val half = pinHalfWidthPx(pins[i].who.name, diameterPx, labelTextPx, TAG_PAD_X.toPx())
        tap.x in (o.x - half)..(o.x + half) && tap.y in (o.y - r)..(o.y + below)
    }?.let { pins[it].id }
}

/** Every child on the live map, each at its spot from [pinSpots]; [pulse] and [faded] apply to the main pin. */
internal fun DrawScope.drawChildPins(
    controller: OpenFreeMapController,
    pins: List<MapPin>,
    diameterPx: Float,
    labelTextPx: Float,
    pulse: Float,
    faded: Boolean,
) {
    val spots = pinSpots(controller, pins, diameterPx, labelTextPx)
    pins.forEachIndexed { i, pin ->
        drawChildPin(
            controller,
            pin.lat, pin.lng,
            who = pin.who,
            diameterPx = diameterPx,
            labelTextPx = labelTextPx,
            pulse = if (pin.main) pulse else 0f,
            faded = pin.main && faded,
            spot = spots[i],
        )
    }
}

/**
 * The child's live location as their avatar: a gradient disc (the same colours
 * as their avatar everywhere else) with their initial, and a name tag under it,
 * so a parent of two can tell whose location this is. [faded] dims an old fix;
 * [pulse] (0..1) draws the soft rings that spread over the ground from where they are; at 0
 * there are none.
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
    /** Where its disc goes when pins standing together were moved apart; else it stands on [lat], [lng]. */
    spot: Offset? = null,
) {
    val ground = controller.toScreen(lat, lng) ?: return
    val o = spot ?: Offset(ground.x, ground.y - pinLift(who.name, diameterPx, labelTextPx))
    val r = diameterPx / 2f
    val alpha = if (faded) FADED_ALPHA else 1f
    val main = who.colors.firstOrNull() ?: DefaultPinColor
    if (pulse > 0f) drawGroundRings(ground, r, pulse, controller.groundSquash())
    drawPinDisc(o, r, who.colors.ifEmpty { listOf(main, main) }, alpha)
    if (who.photo != null) {
        drawPinPhoto(who.photo, o, r * PHOTO_RADIUS, alpha)
    } else {
        drawPinInitial(who.initial, o, r, alpha)
    }
    if (who.name.isNullOrBlank()) return
    drawNameTag(who.name, Offset(o.x, o.y + r + TAG_GAP.toPx()), labelTextPx, alpha, who.letters)
}

/** Two rings spreading over the ground from [middle], half a round apart, [squash]ed as the tilted ground is. */
private fun DrawScope.drawGroundRings(middle: Offset, r: Float, pulse: Float, squash: Float) {
    for (ring in 0 until PULSE_RINGS) {
        val along = (pulse + ring.toFloat() / PULSE_RINGS) % 1f
        val wide = r * (PULSE_FROM + along * PULSE_SPREAD)
        val tall = wide * squash
        drawOval(
            color = PulseBlue.copy(alpha = PULSE_ALPHA * (1f - along)),
            topLeft = Offset(middle.x - wide, middle.y - tall),
            size = Size(wide * 2f, tall * 2f),
            style = Stroke(width = wide * PULSE_BAND),
        )
    }
}

/** [photo] cropped to a circle of [radius] around [o]. */
private fun DrawScope.drawPinPhoto(photo: ImageBitmap, o: Offset, radius: Float, alpha: Float) {
    val circle = Path().apply { addOval(Rect(center = o, radius = radius)) }
    clipPath(circle) {
        drawImage(
            image = photo,
            dstOffset = IntOffset((o.x - radius).roundToInt(), (o.y - radius).roundToInt()),
            dstSize = IntSize((radius * 2).roundToInt(), (radius * 2).roundToInt()),
            alpha = alpha,
        )
    }
}

private fun DrawScope.drawPinInitial(initial: String, o: Offset, r: Float, alpha: Float) {
    val canvas = drawContext.canvas.nativeCanvas
    val initialPaint = Paint().apply {
        color = Color.White.copy(alpha = alpha).toArgb()
        textAlign = Paint.Align.CENTER
        textSize = r * INITIAL_TEXT_SCALE
        isFakeBoldText = true
        isAntiAlias = true
    }
    canvas.drawText(initial, o.x, o.y - (initialPaint.descent() + initialPaint.ascent()) / 2f, initialPaint)
}

/** Soft drop shadow, a blue ring, a thin white gap, then the gradient disc. */
private fun DrawScope.drawPinDisc(o: Offset, r: Float, colors: List<Color>, alpha: Float) {
    drawCircle(color = Color.Black.copy(alpha = 0.18f * alpha), radius = r, center = Offset(o.x, o.y + r * SHADOW_DROP))
    drawCircle(color = RingBlue.copy(alpha = alpha), radius = r, center = o)
    drawCircle(color = Color.White.copy(alpha = alpha), radius = r * RING_GAP, center = o)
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

/** A navy pill with [name] in white, centred horizontally on [topCenter]. */
private fun DrawScope.drawNameTag(name: String, topCenter: Offset, labelTextPx: Float, alpha: Float, letters: Typeface?) {
    val labelPaint = Paint().apply {
        letters?.let { typeface = it }
        color = TagTextColor.copy(alpha = alpha).toArgb()
        textAlign = Paint.Align.CENTER
        textSize = labelTextPx
        // The app's own letters are already bold; the phone's are thickened.
        isFakeBoldText = letters == null
        isAntiAlias = true
    }
    val padX = TAG_PAD_X.toPx()
    val padY = TAG_PAD_Y.toPx()
    val textW = labelPaint.measureText(name)
    val boxH = labelTextPx + padY * 2f
    val top = topCenter.y
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.14f * alpha),
        topLeft = Offset(topCenter.x - textW / 2f - padX, top + 2f),
        size = Size(textW + padX * 2f, boxH),
        cornerRadius = CornerRadius(TAG_CORNER.toPx()),
    )
    drawRoundRect(
        color = TagFill.copy(alpha = alpha),
        topLeft = Offset(topCenter.x - textW / 2f - padX, top),
        size = Size(textW + padX * 2f, boxH),
        cornerRadius = CornerRadius(TAG_CORNER.toPx()),
    )
    val baseline = top + boxH / 2f - (labelPaint.descent() + labelPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(name, topCenter.x, baseline, labelPaint)
}
