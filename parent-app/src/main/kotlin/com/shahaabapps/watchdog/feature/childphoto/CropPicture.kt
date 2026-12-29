package com.shahaabapps.watchdog.feature.childphoto

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import kotlin.math.roundToInt

/** How far the picture can be zoomed in. */
internal const val MAX_ZOOM = 5f

/** How much of the card's width the picture takes, and what is behind it while it loads. */
private const val CROP_WIDTH = 0.8f
private val CROP_BACK = Color(0xFFDCEBFF)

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
 * Full-screen "move and zoom" step for a profile picture: the picture under a
 * circle, dragged and pinched into place. [picture] is null while it loads.
 */
@Composable
fun CropPictureDialog(picture: Bitmap?, onUse: (CropSquare) -> Unit, onCancel: () -> Unit) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // As tall as its parts, so the buttons sit right under the picture on any screen.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(AppTheme.colors.card)
                .padding(Spacing.lg),
        ) {
            Text(
                str(R.string.p_move_and_zoom),
                color = MaterialTheme.colorScheme.onSurface,
                style = OkType.sheetTitle,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            )
            var view by remember(picture) { mutableStateOf<CropView?>(null) }
            var frame by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier.fillMaxWidth(CROP_WIDTH).aspectRatio(1f).clip(RoundedCornerShape(28.dp)).background(CROP_BACK)
                    .semantics { contentDescription = str(R.string.p_picture_drag_to_move_pinch_to_zoom) }
                    .pointerInput(picture) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            view = view?.let {
                                it.copy(zoom = it.zoom * zoom, offsetX = it.offsetX + pan.x, offsetY = it.offsetY + pan.y).clamped()
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (picture == null) {
                    CircularProgressIndicator(color = AppTheme.colors.accent)
                } else {
                    val image = remember(picture) { picture.asImageBitmap() }
                    Canvas(Modifier.fillMaxSize()) {
                        if (frame != size.width || view == null) {
                            frame = size.width
                            view = (view?.copy(frame = frame) ?: CropView(picture.width, picture.height, frame, 1f, 0f, 0f)).clamped()
                        }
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
            Text(
                str(R.string.p_drag_the_picture_and_pinch_to_zoom),
                color = AppTheme.colors.secondaryLabel,
                style = OkType.body,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 16.dp),
            )
            CupertinoPrimaryButton(str(R.string.p_use_picture), onClick = { view?.let { onUse(it.square()) } }, enabled = view != null)
            Spacer(Modifier.height(12.dp))
            OkSoftButton(str(R.string.p_cancel), onCancel)
        }
    }
}
