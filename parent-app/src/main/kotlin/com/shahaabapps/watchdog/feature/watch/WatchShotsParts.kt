package com.shahaabapps.watchdog.feature.watch

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.usage.RuleChip
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Pieces of the supervised-apps screen: app chips, visit cards and thumbnails.

/** The app chips show when there's more than one app to pick, or a picked one to clear. */
internal fun showAppFilter(appCount: Int, appSelected: Boolean): Boolean =
    appCount > 1 || (appSelected && appCount > 0)

@Composable
internal fun AppChip(text: String, selected: Boolean, onClick: () -> Unit) {
    RuleChip(selected = selected, onClick = onClick, label = text)
}

/** Under the screenshots: where they are kept and for how long, and why some apps show nothing. */
@Composable
internal fun KeptNote(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(OkIcons.Lock, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
        Text(
            str(R.string.px_kept_only_on_this_phone_for_14_days),
            style = OkType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun SessionCard(
    session: WatchSession,
    label: String,
    icon: String?,
    selecting: Boolean,
    selected: Set<String>,
    onTap: (WatchEntry) -> Unit,
    onLongPress: (WatchEntry) -> Unit,
    onToggleVisit: () -> Unit,
    onDeleteVisit: () -> Unit,
) {
    CupertinoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(base64 = icon, label = label, size = 36.dp, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp), maxLines = 1)
                val count = session.entries.size
                Text(
                    "${dayOf(session.startMillis)}, ${timeOf(session.startMillis)}" +
                        (if (count > 1) " – ${timeOf(session.endMillis)}" else "") +
                        " · " + if (count == 1) str(R.string.pa_t_1_screenshot) else str(R.string.pa_x_screenshots, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            if (selecting) {
                val picked = session.entries.count { keyOf(it) in selected }
                TriStateCheckbox(
                    state = when (picked) {
                        0 -> ToggleableState.Off
                        session.entries.size -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    },
                    onClick = onToggleVisit,
                )
            } else {
                IconButton(onClick = onDeleteVisit) {
                    Icon(
                        OkIcons.Trash,
                        contentDescription = str(R.string.p_delete_this_visit),
                        tint = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = Spacing.sm),
        ) {
            items(session.entries.size) { i ->
                // Oldest first, left to right, like a timeline.
                val entry = session.entries[session.entries.lastIndex - i]
                Thumb(
                    entry = entry,
                    selecting = selecting,
                    checked = keyOf(entry) in selected,
                    onClick = { onTap(entry) },
                    onLongClick = { onLongPress(entry) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumb(
    entry: WatchEntry,
    selecting: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(96.dp)
                .height(170.dp)
                .clip(shape)
                .background(AppTheme.colors.separator.copy(alpha = 0.3f))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        ) {
            if (entry.file != null) {
                AsyncImage(
                    model = entry.file,
                    contentDescription = str(R.string.p_screenshot),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(Spacing.sm)) {
                    Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
                    Text(
                        str(R.string.p_this_app_hides_its_screen),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.colors.secondaryLabel,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (checked) {
                Box(Modifier.fillMaxSize().border(3.dp, AppTheme.colors.accent, shape))
            }
            if (selecting) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (checked) AppTheme.colors.accent else Color.Black.copy(alpha = 0.35f))
                        .border(1.5.dp, Color.White, CircleShape),
                ) {
                    if (checked) {
                        Icon(Icons.Filled.Check, contentDescription = str(
                            R.string.p_selected,
                        ), tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Text(
            timeOf(entry.capturedAtMillis),
            style = OkType.small.copy(fontSize = 14.5.sp),
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

private val TIME: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", AppText.locale())
private val DAY: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE d MMM", AppText.locale())

internal fun timeOf(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(TIME)

internal fun dayOf(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> str(R.string.p_today)
        today.minusDays(1) -> str(R.string.p_yesterday)
        else -> date.format(DAY)
    }
}
