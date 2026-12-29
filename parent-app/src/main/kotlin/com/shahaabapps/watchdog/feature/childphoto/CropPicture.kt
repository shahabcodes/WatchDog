package com.shahaabapps.watchdog.feature.childphoto

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import kotlin.math.roundToInt

/** How far the picture can be zoomed in. */
internal const val MAX_ZOOM = 5f

/** What is behind the picture while it loads. */
internal val CROP_BACK = Color(0xFFDCEBFF)

/** The dimmed area around the circle. */
private val Dim = Color.Black.copy(alpha = 0.62f)

/** The part of a picture that is kept: a square, in the picture's own pixels. */
data class CropSquare(val left: Int, val top: Int, val side: Int)

/**
 * How a [width] x [height] picture sits in a square frame of [frame] pixels:
 * at [zoom] 1 its shorter side fills the frame; [offsetX]/[offsetY] move it, in
 * frame pixels, from centred.
 */
data class CropView(val width: Int, val height: Int, val frame: Float, val zoom: Float, val offsetX: Float, val offsetY: Float) {
    /** Frame pixels per picture pixel. */
    val scale: Float get() = frame / minOf(width, height) * zoom

    /** The same view with zoom and offset kept in range, so the picture always covers the frame. */
    fun clamped(): CropView {
        val z = zoom.coerceIn(1f, MAX_ZOOM)
        val s = frame / minOf(width, height) * z
        val maxX = ((width * s - frame) / 2f).coerceAtLeast(0f)
        val maxY = ((height * s - frame) / 2f).coerceAtLeast(0f)
        return copy(zoom = z, offsetX = offsetX.coerceIn(-maxX, maxX), offsetY = offsetY.coerceIn(-maxY, maxY))
    }

    /** The square of the picture that shows in the frame. */
    fun square(): CropSquare {
        val view = clamped()
        val s = view.scale
        val side = (frame / s).roundToInt().coerceIn(1, minOf(width, height))
        val left = (width / 2f - (frame / 2f + view.offsetX) / s).roundToInt().coerceIn(0, width - side)
        val top = (height / 2f - (frame / 2f + view.offsetY) / s).roundToInt().coerceIn(0, height - side)
        return CropSquare(left, top, side)
    }
}

/**
 * The picture under a circle, dragged and pinched into place. [view] is null until the area knows its
 * own size; every move, pinch and resize is reported through [onView].
 */
@Composable
internal fun CropArea(picture: Bitmap, view: CropView?, onView: (CropView) -> Unit, modifier: Modifier = Modifier) {
    val image = remember(picture) { picture.asImageBitmap() }
    val current by rememberUpdatedState(view)
    val said = str(R.string.p_picture_drag_to_move_pinch_to_zoom)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(28.dp))
            .background(CROP_BACK)
            .semantics { contentDescription = said }
            .onSizeChanged { size ->
                val frame = size.width.toFloat()
                if (frame > 0f && current?.frame != frame) {
                    onView((current?.copy(frame = frame) ?: CropView(picture.width, picture.height, frame, 1f, 0f, 0f)).clamped())
                }
            }
            .pointerInput(picture) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val moved = current?.let { it.copy(zoom = it.zoom * zoom, offsetX = it.offsetX + pan.x, offsetY = it.offsetY + pan.y) }
                    if (moved != null) onView(moved.clamped())
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val now = view ?: return@Canvas
            val w = picture.width * now.scale
            val h = picture.height * now.scale
            drawImage(
                image = image,
                dstOffset = IntOffset(
                    ((size.width - w) / 2f + now.offsetX).roundToInt(),
                    ((size.height - h) / 2f + now.offsetY).roundToInt(),
                ),
                dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            )
            // Everything outside the circle is dimmed: what stays bright is the avatar.
            val circle = Rect(center = Offset(size.width / 2f, size.height / 2f), radius = size.width / 2f)
            val outside = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addOval(circle)
            }
            drawPath(outside, Dim)
            drawCircle(Color.White, radius = circle.width / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
        }
    }
}

/** The part of [picture] that [view] keeps, drawn [side] wide in [shape]: how it will look on a card or on the map. */
@Composable
internal fun CropPreview(picture: Bitmap, view: CropView, side: Dp, shape: Shape, modifier: Modifier = Modifier) {
    val image = remember(picture) { picture.asImageBitmap() }
    val kept = view.square()
    Canvas(modifier.size(side).clip(shape).background(CROP_BACK)) {
        drawImage(
            image = image,
            srcOffset = IntOffset(kept.left, kept.top),
            srcSize = IntSize(kept.side, kept.side),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        )
    }
}
