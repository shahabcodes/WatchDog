package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset

/**
 * The sheet under the map in Day view (prototype "Replay the day"): the moment
 * being shown, the day as one strip to drag, then Play, the steps between stops,
 * the speed, and a button that opens the day's stops.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistorySheet(
    dateLabel: String,
    /** The child whose day this is, for the face on the strip's handle; null until they are loaded. */
    faceKey: String?,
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
    /** Opens the day picker, the same one the control above the map opens. */
    onPickDate: () -> Unit,
    onFocus: (Double, Double) -> Unit,
    /** "Save place" on a stop: where it is and its address (if known). */
    onSaveAsPlace: (Double, Double, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Closed at first so the map stays in view; the places button opens the stops.
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        MapCredit()
        DaySheetBody {
            MomentLine(stops, progress, playing, hasTrail, timeLabel, startMs, rangeMs)
            DayRibbon(
                stops = stops,
                startMs = startMs,
                rangeMs = rangeMs,
                progress = { progress.value },
                accent = accent,
                enabled = hasTrail,
                faceKey = faceKey,
                onScrub = onScrub,
                // 28 dp above the strip, less the room its handle takes.
                modifier = Modifier.padding(top = 7.dp, bottom = 14.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // No path, nothing to play: the buttons are left out, not greyed.
                if (hasTrail) {
                    MapMiniButton(
                        text = if (playing) str(R.string.p_pause) else str(R.string.p_play),
                        onClick = onPlayPause,
                        fill = AppTheme.colors.primary,
                        ink = AppTheme.colors.onPrimary,
                        modifier = Modifier.tourTarget("today.play"),
                    )
                    StepAndSpeed(stops, progress, startMs, rangeMs, speed, onScrub, onSpeedChange)
                }
                DateChip(dateLabel, onPickDate)
                PlacesButton(placesCount, expanded) { expanded = !expanded }
            }
            if (expanded) {
                DayStops(dateLabel, placesCount, distanceKm, stops, accent, onFocus, onSaveAsPlace)
            }
        }
    }
}

/** The sheet itself: the page colour with rounded top corners, running down behind the Menu. */
@Composable
private fun DaySheetBody(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = PANEL_SHAPE, color = AppTheme.colors.groupedBackground, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 26.dp, bottom = LocalBottomBarInset.current + 14.dp),
            content = content,
        )
    }
}

/** "3:02 PM" in large, and beside it what the strip is doing or which place is near. */
@Composable
private fun MomentLine(
    stops: List<TravelStopItem>,
    progress: Animatable<Float, *>,
    playing: Boolean,
    hasTrail: Boolean,
    timeLabel: () -> String,
    startMs: Long,
    rangeMs: Long,
) {
    val near = if (hasTrail) nearPlaceName(stops, playbackTime(startMs, progress.value, rangeMs)) else null
    val hint = when {
        !hasTrail -> null
        near != null -> str(R.string.pb_near_x, near)
        playing -> str(R.string.pv_playing_the_day)
        else -> str(R.string.pv_drag_the_strip_to_go_back)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            timeLabel(),
            style = OkType.sheetTitle.copy(fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        if (hint != null) {
            Text(
                hint,
                style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
        }
    }
}

/** Previous stop, next stop, and the speed, which steps 1, 2, 4 and round again. */
@Composable
private fun StepAndSpeed(
    stops: List<TravelStopItem>,
    progress: Animatable<Float, *>,
    startMs: Long,
    rangeMs: Long,
    speed: Float,
    onScrub: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
) {
    // Where each stop falls along the strip, for stepping between them.
    val fractions = remember(stops, startMs, rangeMs) { stopTimelineFractions(stops, startMs, rangeMs) }
    val at = progress.value
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.tourTarget("today.speed")) {
        // The strip runs left to right in every language, so its two arrows do too.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                // Off at the ends: nothing before the first stop or after the last.
                StepButton(Icons.Filled.SkipPrevious, str(R.string.p_previous_stop), enabled = hasStopBefore(fractions, at)) {
                    onScrub(previousStopFraction(fractions, progress.value))
                }
                StepButton(Icons.Filled.SkipNext, str(R.string.p_next_stop), enabled = hasStopAfter(fractions, at)) {
                    onScrub(nextStopFraction(fractions, progress.value))
                }
            }
        }
        val spoken = speedDescription(speed)
        MapMiniButton(
            text = "${speed.toInt()}×",
            onClick = { onSpeedChange(nextSpeed(speed)) },
            modifier = Modifier.semantics { contentDescription = spoken },
        )
    }
}

/** "Today", or the day shown, with a small arrow: opens the day picker. */
@Composable
private fun DateChip(dateLabel: String, onClick: () -> Unit) {
    MapMiniButton(text = dateLabel, onClick = onClick, onClickLabel = str(R.string.p_choose_a_date)) {
        Icon(
            Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(start = 4.dp).size(18.dp),
        )
    }
}

/** "4 places", with an arrow that turns when the day's stops are open. */
@Composable
private fun PlacesButton(placesCount: Int, expanded: Boolean, onClick: () -> Unit) {
    val turn by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "stopsArrow")
    MapMiniButton(
        text = if (placesCount == 1) str(R.string.pb_1_place) else str(R.string.pb_x_places, placesCount),
        onClick = onClick,
        onClickLabel = if (expanded) str(R.string.p_hide_stops) else str(R.string.p_show_stops),
        modifier = Modifier.tourTarget("today.sheet"),
    ) {
        Icon(
            Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(start = 4.dp).size(18.dp).rotate(turn),
        )
    }
}

/** A small button on the map's sheets: 48 dp tall, card-coloured unless told otherwise. */
@Composable
internal fun MapMiniButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = AppTheme.colors.card,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    onClickLabel: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .pressBounce(interaction)
            .clip(MiniShape)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(text, style = OkType.label.copy(fontSize = 15.sp), color = ink, maxLines = 1)
        trailing?.invoke()
    }
}

@Composable
private fun StepButton(icon: ImageVector, contentDescription: String, enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .pressBounce(interaction, enabled)
            .clip(MiniShape)
            .background(AppTheme.colors.card)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) ink else AppTheme.colors.secondaryLabel.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp),
        )
    }
}

private val MiniShape = RoundedCornerShape(16.dp)
