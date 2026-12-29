package com.shahaabapps.watchdog.feature.screenshot

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import kotlin.math.abs

/** A phone screen's shape, used until the picture has loaded and its own is known. */
private const val PHONE_RATIO = 9f / 19.5f

/** The picture's corners, like the phone it was taken on. */
private val PictureShape = RoundedCornerShape(22.dp)

/** One page of the viewer: the picture with rounded corners; pinch, double tap, drag down to close. */
@Composable
internal fun ZoomableImage(
    shot: LocalShot,
    onTap: () -> Unit,
    onDismissProgress: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var scale by remember(shot.file.path) { mutableFloatStateOf(1f) }
    var offset by remember(shot.file.path) { mutableStateOf(Offset.Zero) }
    var dragY by remember(shot.file.path) { mutableFloatStateOf(0f) }
    var ratio by remember(shot.file.path) { mutableFloatStateOf(PHONE_RATIO) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // One unified handler so pager, pinch-zoom, pan and swipe-to-dismiss
            // don't fight each other:
            //  - zoomed in / two-finger pinch → zoom & pan (consume);
            //  - at 1x, a vertical drag → swipe-down-to-dismiss (consume);
            //  - at 1x, a horizontal drag → not consumed, so the pager pages.
            .pointerInput(shot.file.path) {
                val thresholdPx = 180.dp.toPx()
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var dir = 0 // 0 undecided, 1 horizontal (pager), 2 vertical (dismiss)
                    do {
                        val event = awaitPointerEvent()
                        val multiTouch = event.changes.count { it.pressed } >= 2
                        val pan = event.calculatePan()
                        when {
                            scale > 1f || multiTouch -> {
                                val zoom = event.calculateZoom()
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = if (scale > 1f) offset + pan else Offset.Zero
                                event.changes.forEach { if (it.pressed) it.consume() }
                            }
                            else -> {
                                if (dir == 0) {
                                    if (abs(pan.y) > slop && abs(pan.y) > abs(pan.x)) dir = 2
                                    else if (abs(pan.x) > slop) dir = 1
                                }
                                if (dir == 2) {
                                    dragY = (dragY + pan.y).coerceAtLeast(0f)
                                    onDismissProgress((dragY / thresholdPx).coerceIn(0f, 1f))
                                    event.changes.forEach { if (it.pressed) it.consume() }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (dir == 2) {
                        if (dragY > thresholdPx) {
                            onDismiss()
                        } else {
                            dragY = 0f
                            onDismissProgress(0f)
                        }
                    }
                }
            }
            // Single tap hides or shows the bars; double tap zooms in/out.
            .pointerInput(shot.file.path) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .padding(horizontal = 24.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        // While dismiss-dragging, shrink slightly for the "lift away" feel.
        val dismissScale = (1f - (dragY / 2000f)).coerceIn(0.85f, 1f)
        AsyncImage(
            model = shot.file,
            contentDescription = str(R.string.p_screenshot),
            contentScale = ContentScale.Fit,
            // The box takes the picture's own shape, so the rounded corners are the picture's.
            onSuccess = { loaded ->
                val size = loaded.painter.intrinsicSize
                if (size.isSpecified && size.width > 0f && size.height > 0f) ratio = size.width / size.height
            },
            modifier = Modifier
                .aspectRatio(ratio)
                .graphicsLayer(
                    scaleX = scale * dismissScale,
                    scaleY = scale * dismissScale,
                    translationX = offset.x,
                    translationY = offset.y + dragY,
                    shape = PictureShape,
                    clip = true,
                ),
        )
    }
}
