package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem

/**
 * One bottom sheet (prototype Map): drag handle, a "Today · N places · km"
 * header, an inline playback scrubber (dark circular play + thin progress bar +
 * time) and the day's stop timeline, always visible.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistorySheet(
    dateLabel: String,
    placesCount: Int,
    distanceKm: Double,
    stops: List<TravelStopItem>,
    progress: Animatable<Float, *>,
    playing: Boolean,
    hasTrail: Boolean,
    timeLabel: () -> String,
    startMs: Long,
    rangeMs: Long,
    speed: Float,
    accent: Color,
    onPlayPause: () -> Unit,
    onScrub: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onFocus: (Double, Double) -> Unit,
    /** "+ Save as place" on a stop: where it is and its address (if known). */
    onSaveAsPlace: (Double, Double, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Collapsed by default so the sheet stays small; tap the header to expand
    // the stop timeline.
    var expanded by rememberSaveable { mutableStateOf(false) }
    val digest = remember(stops) { dayDigest(stops) }
    // Chronological numbering (matches the numbered map markers).
    val numbers = remember(stops) { numberStops(stops) }
    // Where each stop falls along the timeline (for ticks + snap / step).
    val stopFractions = remember(stops, startMs, rangeMs) { stopTimelineFractions(stops, startMs, rangeMs) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "sheetChevron",
    )
    Surface(
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        color = AppTheme.colors.card,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = 12.dp, bottom = Spacing.sm)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.secondaryLabel.copy(alpha = 0.3f)),
            )
            // Header: the day's summary ("3 places · 4.2 km"); the date is already in
            // the Live/Today toggle and date chip above, so it isn't repeated here.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .tourTarget("today.sheet")
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClickLabel = if (expanded) str(
                        R.string.p_hide_stops,
                    ) else str(R.string.p_show_stops)) { expanded = !expanded }
                    .heightIn(min = 48.dp)
                    .padding(top = Spacing.sm),
            ) {
                Text(
                    daySummary(placesCount, distanceKm, dateLabel),
                    fontFamily = AppFonts.display,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) str(R.string.p_collapse) else str(R.string.p_expand),
                    tint = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(start = 6.dp).rotate(chevronRotation),
                )
            }
            // One-line day digest (first → last place).
            if (digest != null) {
                Text(
                    digest,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            // Scrubber: dark circular play + thin progress bar + time.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.sm)
                    .tourTarget("today.play")
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppTheme.colors.groupedBackground)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = AppTheme.colors.accent,
                    modifier = Modifier.size(48.dp).clickable(enabled = hasTrail, onClick = onPlayPause),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) str(R.string.p_pause) else str(R.string.p_play),
                            tint = Color.White.copy(alpha = if (hasTrail) 1f else 0.4f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(AppTheme.colors.separator)
                        .then(
                            if (hasTrail) {
                                Modifier
                                    .tapFraction { onScrub(it) }
                                    .dragFraction { onScrub(it) }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(accent),
                    )
                    // Stop ticks.
                    if (stopFractions.isNotEmpty()) {
                        Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                            val r = 2.dp.toPx()
                            stopFractions.forEach { f ->
                                drawCircle(Color.White, radius = r, center = Offset(f * size.width, size.height / 2f))
                            }
                        }
                    }
                }
                Text(timeLabel(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
            // Controls: step between stops + playback speed.
            if (hasTrail) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).tourTarget("today.speed"),
                ) {
                    // Off at the ends: nothing before the first stop or after the last.
                    val at = progress.value
                    StepButton(Icons.Filled.SkipPrevious, str(R.string.p_previous_stop), enabled = hasStopBefore(stopFractions, at)) {
                        onScrub(previousStopFraction(stopFractions, progress.value))
                    }
                    // A 48dp segmented control, so the unselected speeds don't look disabled;
                    // the selected one is navy like Live / Today.
                    val speeds = listOf(1f, 2f, 4f)
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.weight(1f).padding(horizontal = Spacing.sm),
                    ) {
                        speeds.forEachIndexed { i, s ->
                            SegmentedButton(
                                selected = speed == s,
                                onClick = { onSpeedChange(s) },
                                shape = SegmentedButtonDefaults.itemShape(i, speeds.size),
                                icon = {},
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = AppTheme.colors.accent,
                                    activeContentColor = Color.White,
                                    activeBorderColor = AppTheme.colors.accent,
                                    inactiveContainerColor = AppTheme.colors.card,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                                    inactiveBorderColor = AppTheme.colors.separator,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = speedDescription(s) },
                            ) {
                                Text("${s.toInt()}×", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    StepButton(Icons.Filled.SkipNext, str(R.string.p_next_stop), enabled = hasStopAfter(stopFractions, at)) {
                        onScrub(nextStopFraction(stopFractions, progress.value))
                    }
                }
                // Nearest place at the current playback moment (scrub tooltip).
                val near = nearPlaceName(stops, playbackTime(startMs, progress.value, rangeMs))
                if (near != null) {
                    Text(
                        str(R.string.pb_near_x, near),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            // Timeline — only when expanded, so the sheet stays compact.
            if (expanded) {
                if (stops.isEmpty()) {
                    Text(
                        str(R.string.p_no_stops_recorded_for_this_window),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(vertical = Spacing.sm),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.sm),
                    ) {
                        itemsIndexed(stops, key = { _, stopItem -> stopItem.stop.id }) { i, item ->
                            // The row below (older stop) gives the travel leg into this one.
                            val older = stops.getOrNull(i + 1)
                            val leg = if (!item.current && older != null && !older.current) {
                                legLabel(item.stop, older.stop)
                            } else {
                                null
                            }
                            TimelineRow(
                                item = item,
                                accent = accent,
                                isLast = i == stops.lastIndex,
                                leg = leg,
                                number = numbers[item.stop.id],
                                onSaveAsPlace = if (item.placeName == null && !item.current) {
                                    { onSaveAsPlace(item.stop.latitude, item.stop.longitude, item.address) }
                                } else {
                                    null
                                },
                                onClick = { onFocus(item.stop.latitude, item.stop.longitude) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Tap anywhere on a horizontal bar → fraction of its width. */
private fun Modifier.tapFraction(onFraction: (Float) -> Unit): Modifier =
    pointerInput(Unit) {
        detectTapGestures { offset ->
            onFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
        }
    }

/** Drag horizontally on a bar → fraction of its width. */
private fun Modifier.dragFraction(onFraction: (Float) -> Unit): Modifier =
    pointerInput(Unit) {
        detectHorizontalDragGestures { change, _ ->
            onFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
        }
    }

@Composable
private fun StepButton(icon: ImageVector, contentDescription: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) AppTheme.colors.accent else AppTheme.colors.secondaryLabel.copy(alpha = 0.4f),
        )
    }
}
