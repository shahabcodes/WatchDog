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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
                        CaptureState.Idle -> str(R.string.p_capture_whats_on_the_screen_now)
                    }
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (error != null) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
                    )
                    if (error != null) {
                        Text(
                            str(R.string.p_tap_to_try_again),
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
                    str(R.string.p_no_screenshots_yet_tap_capture_to),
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
                    BulkAction(Icons.Filled.SaveAlt, str(R.string.p_save_all), AppTheme.colors.accent) {
                        saveAllToGallery(context, shots)
                    }
                    Spacer(Modifier.width(Spacing.lg))
                    BulkAction(Icons.Filled.Delete, str(R.string.p_delete_all), AppTheme.colors.destructive) {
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
            title = str(R.string.p_delete_all_screenshots),
            message = str(
                if (shots.size == 1) R.string.pa_this_removes_all_x_screenshot else R.string.pa_this_removes_all_x_screenshots,
                shots.size,
            ),
            confirmText = str(R.string.p_delete_all),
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
            .background(AppTheme.colors.accentFill)
            .clickable(enabled = !waiting, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        if (waiting) {
            AppLoader(size = 18.dp, color = AppTheme.colors.onAccent, strokeWidth = 2.dp)
        } else {
            Text(str(R.string.p_capture), color = AppTheme.colors.onAccent, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * A thumbnail's caption: "Today 3:20 PM", "Sat 3:20 PM" within the week, else
 * "12 Mar 3:20 PM". Every shot from one day said "2d ago", so they couldn't be
 * told apart.
 */
internal fun shotCaption(millis: Long, nowMillis: Long = System.currentTimeMillis(), locale: Locale = Locale.getDefault()): String {
    val shot = Calendar.getInstance().apply { timeInMillis = millis }
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val sameDay = shot.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        shot.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    val time = SimpleDateFormat("h:mm a", locale).format(Date(millis))
    return when {
        sameDay -> str(R.string.p_today_x, time)
        nowMillis - millis in 0 until WEEK_MS -> "${SimpleDateFormat("EEE", locale).format(Date(millis))} $time"
        else -> "${SimpleDateFormat("d MMM", locale).format(Date(millis))} $time"
    }
}

private const val WEEK_MS = 6 * 24 * 60 * 60_000L

@Composable
private fun Thumbnail(shot: LocalShot, onClick: () -> Unit) {
    val caption = remember(shot.capturedAtMillis) { shotCaption(shot.capturedAtMillis) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(210.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppTheme.colors.separator.copy(alpha = 0.3f))
                .clickable(onClickLabel = str(R.string.pa_open_it), onClick = onClick),
        ) {
            AsyncImage(
                model = shot.file,
                contentDescription = str(R.string.p_screenshot_from_x, caption),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
