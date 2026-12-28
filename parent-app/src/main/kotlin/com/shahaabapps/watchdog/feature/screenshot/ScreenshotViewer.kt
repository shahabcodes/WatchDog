package com.shahaabapps.watchdog.feature.screenshot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import kotlin.math.abs

/** Full-screen, swipeable viewer with zoom, share and delete. */
@Composable
internal fun ScreenshotViewer(
    shots: List<LocalShot>,
    startIndex: Int,
    onClose: () -> Unit,
    onDelete: (LocalShot) -> Unit,
    /** A line shown with the page count (e.g. which app, and when). */
    caption: ((LocalShot) -> String)? = null,
) {
    if (shots.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    // Deleting one screenshot asks first, with the same dialog as deleting several
    // (it used to delete at once, a tap away from Share and Save).
    var confirmDelete by remember { mutableStateOf<LocalShot?>(null) }
    confirmDelete?.let { shot ->
        ConfirmDialog(
            title = str(R.string.p_delete_this_screenshot),
            message = str(R.string.p_its_removed_from_this_phone_and),
            confirmText = str(R.string.p_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = null
                onDelete(shot)
            },
            onDismiss = { confirmDelete = null },
        )
    }
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, shots.lastIndex),
        pageCount = { shots.size },
    )

    // Single tap toggles the chrome (header), like a photo gallery.
    var chromeVisible by remember { mutableStateOf(true) }
    // 0 = normal, 1 = at the dismiss threshold; fades the backdrop as you drag down.
    var dismissProgress by remember { mutableFloatStateOf(0f) }

    // The child's screen can be private: keep it out of screenshots and Recents.
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 1f - dismissProgress * 0.75f))) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                ZoomableImage(
                    shot = shots[page],
                    onTap = { chromeVisible = !chromeVisible },
                    onDismissProgress = { dismissProgress = it },
                    onDismiss = onClose,
                )
            }

            AnimatedVisibility(
                visible = chromeVisible && dismissProgress == 0f,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .statusBarsPadding()
                        .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = str(R.string.p_close), tint = Color.White)
                    }
                    val current = shots.getOrNull(pagerState.currentPage)
                    val count = "${(pagerState.currentPage + 1).coerceAtMost(shots.size)} / ${shots.size}"
                    Text(
                        if (caption != null && current != null) "${caption(current)}  ·  $count" else count,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { current?.let { saveToGallery(context, it) } }) {
                        Icon(Icons.Filled.SaveAlt, contentDescription = str(R.string.p_save_to_gallery), tint = Color.White)
                    }
                    IconButton(onClick = { current?.let { shareLocalShot(context, it) } }) {
                        Icon(Icons.Filled.Share, contentDescription = str(R.string.p_share), tint = Color.White)
                    }
                    IconButton(onClick = { current?.let { confirmDelete = it } }) {
                        Icon(Icons.Filled.Delete, contentDescription = str(R.string.p_delete), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImage(
    shot: LocalShot,
    onTap: () -> Unit,
    onDismissProgress: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var scale by remember(shot.file.path) { mutableFloatStateOf(1f) }
    var offset by remember(shot.file.path) { mutableStateOf(Offset.Zero) }
    var dragY by remember(shot.file.path) { mutableFloatStateOf(0f) }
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
            // Single tap toggles chrome; double tap zooms in/out.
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
            },
        contentAlignment = Alignment.Center,
    ) {
        // While dismiss-dragging, shrink slightly for the "lift away" feel.
        val dismissScale = (1f - (dragY / 2000f)).coerceIn(0.85f, 1f)
        AsyncImage(
            model = shot.file,
            contentDescription = str(R.string.p_screenshot),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale * dismissScale,
                    scaleY = scale * dismissScale,
                    translationX = offset.x,
                    translationY = offset.y + dragY,
                ),
        )
    }
}
