package com.shahaabapps.watchdog.feature.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.ConfirmDialog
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
    val context = LocalContext.current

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
                    itemsIndexed(shots, key = { _, s -> s.capturedAtMillis }) { index, shot ->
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
        ConfirmDialog(
            title = "Delete all screenshots?",
            message = "This removes all ${shots.size} screenshot${if (shots.size == 1) "" else "s"} from this device. This can't be " +
                "undone.",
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
private fun BulkAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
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
            AppLoader(size = 18.dp, color = Color.White, strokeWidth = 2.dp)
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
