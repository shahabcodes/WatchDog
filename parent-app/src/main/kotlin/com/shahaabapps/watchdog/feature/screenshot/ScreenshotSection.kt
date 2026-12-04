package com.shahaabapps.watchdog.feature.screenshot

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget

/**
 * Dashboard "Screen" control: request a screenshot of the child's screen and browse
 * the ones already pulled down (stored on this device only). Capture runs silently
 * on the child via the accessibility screenshot API.
 */
@Composable
fun ScreenshotSection(
    modifier: Modifier = Modifier,
    viewModel: ScreenshotViewModel = hiltViewModel(),
) {
    val shots by viewModel.shots.collectAsStateWithLifecycle()
    val captureState by viewModel.captureState.collectAsStateWithLifecycle()
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    val waiting = captureState is CaptureState.Working
    val error = captureState as? CaptureState.Error
    val listState = rememberLazyListState()
    val context = androidx.compose.ui.platform.LocalContext.current

    // Scroll the gallery to the newest (index 0) so it's visible after capture.
    LaunchedEffect(shots.firstOrNull()?.capturedAtMillis) {
        if (shots.isNotEmpty()) runCatching { listState.animateScrollToItem(0) }
    }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppTheme.colors.accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = AppTheme.colors.accent)
                }
                Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                    val message = when (val s = captureState) {
                        is CaptureState.Working -> s.message
                        is CaptureState.Error -> s.message
                        CaptureState.Idle -> "Capture what's on the screen now"
                    }
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (error != null) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
                    )
                    if (error != null) {
                        Text(
                            "Tap to try again",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppTheme.colors.accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clickable {
                                    viewModel.clearCaptureState()
                                    viewModel.request()
                                },
                        )
                    }
                }
                CaptureButton(
                    waiting = waiting,
                    onClick = { viewModel.request() },
                )
            }

            if (shots.isEmpty()) {
                Text(
                    "No screenshots yet. Tap Capture to request one — it needs the child device online.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            } else {
                LazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    modifier = Modifier.tourTarget("shot.gallery"),
                ) {
                    itemsIndexed(shots, key = { _, it -> it.capturedAtMillis }) { index, shot ->
                        Thumbnail(shot = shot, onClick = { viewerIndex = index })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BulkAction(Icons.Filled.SaveAlt, "Save all", AppTheme.colors.accent) {
                        saveAllToGallery(context, shots)
                    }
                    Spacer(Modifier.width(Spacing.lg))
                    BulkAction(Icons.Filled.Delete, "Delete all", AppTheme.colors.destructive) {
                        confirmDeleteAll = true
                    }
                }
            }
        }
    }

    viewerIndex?.let { start ->
        ScreenshotViewer(
            shots = shots,
            startIndex = start,
            onClose = { viewerIndex = null },
            onDelete = { viewModel.delete(it) },
        )
    }

    if (confirmDeleteAll) {
        com.shahaabapps.core.ui.components.ConfirmDialog(
            title = "Delete all screenshots?",
            message = "This removes all ${shots.size} screenshot${if (shots.size == 1) "" else "s"} from this device. This can't be undone.",
            confirmText = "Delete all",
            onConfirm = {
                viewModel.deleteAll()
                confirmDeleteAll = false
                viewerIndex = null
            },
            onDismiss = { confirmDeleteAll = false },
        )
    }
}

@Composable
private fun BulkAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 4.dp, horizontal = 2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = tint, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CaptureButton(waiting: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .tourTarget("shot.capture")
            .clip(RoundedCornerShape(50))
            .background(AppTheme.colors.accent)
            .clickable(enabled = !waiting, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        if (waiting) {
            com.shahaabapps.core.ui.components.AppLoader(size = 18.dp, color = Color.White, strokeWidth = 2.dp)
        } else {
            Text("Capture", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Thumbnail(shot: LocalShot, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(210.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppTheme.colors.separator.copy(alpha = 0.3f))
                .clickable(onClick = onClick),
        ) {
            AsyncImage(
                model = shot.file,
                contentDescription = "Screenshot",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            relativeTime(shot.capturedAtMillis),
            style = MaterialTheme.typography.labelSmall,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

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
    val context = androidx.compose.ui.platform.LocalContext.current
    // Deleting one screenshot asks first, with the same dialog as deleting several
    // (it used to delete at once, a tap away from Share and Save).
    var confirmDelete by remember { mutableStateOf<LocalShot?>(null) }
    confirmDelete?.let { shot ->
        com.shahaabapps.core.ui.components.ConfirmDialog(
            title = "Delete this screenshot?",
            message = "It's removed from this phone and won't download again. This can't be undone.",
            confirmText = "Delete",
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
    var dismissProgress by remember { mutableStateOf(0f) }

    // The child's screen can be private: keep it out of screenshots and Recents.
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn,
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

            androidx.compose.animation.AnimatedVisibility(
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
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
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
                        Icon(Icons.Filled.SaveAlt, contentDescription = "Save to gallery", tint = Color.White)
                    }
                    IconButton(onClick = { current?.let { shareLocalShot(context, it) } }) {
                        Icon(Icons.Filled.Share, contentDescription = "Share", tint = Color.White)
                    }
                    IconButton(onClick = { current?.let { confirmDelete = it } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color.White)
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
    var scale by remember(shot.file.path) { mutableStateOf(1f) }
    var offset by remember(shot.file.path) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var dragY by remember(shot.file.path) { mutableStateOf(0f) }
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
                                offset = if (scale > 1f) offset + pan else androidx.compose.ui.geometry.Offset.Zero
                                event.changes.forEach { if (it.pressed) it.consume() }
                            }
                            else -> {
                                if (dir == 0) {
                                    if (kotlin.math.abs(pan.y) > slop && kotlin.math.abs(pan.y) > kotlin.math.abs(pan.x)) dir = 2
                                    else if (kotlin.math.abs(pan.x) > slop) dir = 1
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
                            offset = androidx.compose.ui.geometry.Offset.Zero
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
            contentDescription = "Screenshot",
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

private fun mimeFor(shot: LocalShot): String =
    if (shot.file.extension.equals("png", ignoreCase = true)) "image/png" else "image/jpeg"

/** Writes one screenshot into the device gallery; returns success (no toast). */
private fun writeToGallery(context: Context, shot: LocalShot): Boolean = runCatching {
    val name = "WatchDog_${shot.capturedAtMillis}.${shot.file.extension.ifBlank { "jpg" }}"
    val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
        put(android.provider.MediaStore.Images.Media.MIME_TYPE, mimeFor(shot))
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            put(
                android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_PICTURES + "/WatchDog",
            )
            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return@runCatching false
    resolver.openOutputStream(uri)?.use { out -> shot.file.inputStream().use { it.copyTo(out) } }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        values.clear()
        values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
    true
}.getOrDefault(false)

private fun saveToGallery(context: Context, shot: LocalShot) {
    val ok = writeToGallery(context, shot)
    android.widget.Toast.makeText(
        context,
        if (ok) "Saved to gallery" else "Couldn't save to gallery",
        android.widget.Toast.LENGTH_SHORT,
    ).show()
}

private fun saveAllToGallery(context: Context, shots: List<LocalShot>) {
    val saved = shots.count { writeToGallery(context, it) }
    android.widget.Toast.makeText(
        context,
        if (saved > 0) "Saved $saved of ${shots.size} to gallery" else "Couldn't save to gallery",
        android.widget.Toast.LENGTH_SHORT,
    ).show()
}

private fun shareLocalShot(context: Context, shot: LocalShot) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shot.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeFor(shot)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share screenshot").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun relativeTime(millis: Long): String {
    if (millis <= 0) return ""
    val mins = (System.currentTimeMillis() - millis) / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "${mins}m ago"
        mins < 1440 -> "${mins / 60}h ago"
        else -> "${mins / 1440}d ago"
    }
}
