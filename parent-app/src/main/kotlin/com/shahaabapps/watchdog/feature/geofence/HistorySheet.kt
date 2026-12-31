package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
 * being shown, the day as one strip to drag, then Play (and the speed while it
 * plays), the day, and a button that opens the day's stops.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistorySheet(
    dateLabel: String,
    /** The child whose day this is, for the face on the strip's handle; null until they are loaded. */
    faceKey: String?,
    /** Their name, for "Drag Emma or the strip to go back". */
    childName: String,
    placesCount: Int,
    stops: List<TravelStopItem>,
    /** Where on the strip the replay stands (0..1); read while drawing. */
    progress: () -> Float,
    playing: Boolean,
    hasTrail: Boolean,
    timeLabel: () -> String,
    /** What the strip covers: the day from morning to night, not only the part played. */
    strip: DaySpan,
    speed: Float,
    accent: Color,
    onPlayPause: () -> Unit,
    onScrub: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    /** Opens the day picker. */
    onPickDate: () -> Unit,
    /** "4 places": the page of the day's stops. */
    onOpenStops: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        MapCredit()
        DaySheetBody {
            MomentLine(playing, hasTrail, childName.takeIf { faceKey != null }, timeLabel)
            DayRibbon(
                stops = stops,
                startMs = strip.startMs,
                rangeMs = strip.rangeMs,
                progress = progress,
                accent = accent,
                enabled = hasTrail,
                faceKey = faceKey,
                onScrub = onScrub,
                // Each saved place's picture on its stay, as on the child's page.
                icons = true,
                timeLabel = timeLabel,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.tourTarget("today.speed")) {
                        MapMiniButton(
                            text = if (playing) str(R.string.p_pause) else str(R.string.p_play),
                            onClick = onPlayPause,
                            fill = AppTheme.colors.primary,
                            ink = AppTheme.colors.onPrimary,
                            modifier = Modifier.tourTarget("today.play"),
                        )
                        // The speed shows while the day plays; it steps 1, 2, 4 and round again.
                        if (playing) {
                            val spoken = speedDescription(speed)
                            MapMiniButton(
                                text = "${speed.toInt()}x",
                                onClick = { onSpeedChange(nextSpeed(speed)) },
                                modifier = Modifier.semantics { contentDescription = spoken },
                            )
                        }
                    }
                }
                DateChip(dateLabel, onPickDate)
                MapMiniButton(
                    text = if (placesCount == 1) str(R.string.pb_1_place) else str(R.string.pb_x_places, placesCount),
                    onClick = onOpenStops,
                    onClickLabel = str(R.string.p_show_stops),
                    modifier = Modifier.tourTarget("today.sheet"),
                )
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

/** "3:02 PM" in large, and beside it what the strip is doing; [faceName] is the child whose face is on it. */
@Composable
private fun MomentLine(playing: Boolean, hasTrail: Boolean, faceName: String?, timeLabel: () -> String) {
    val hint = when {
        !hasTrail -> null
        playing -> str(R.string.pv_playing_the_day)
        // Their face is on the strip to be dragged; until they are loaded there is only the strip.
        faceName != null -> str(R.string.qb_drag_x_or_the_strip_to_go_back, faceName)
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
        }
    }
}

/** "Today", or the day shown, with a small arrow: opens the day picker. */
@Composable
private fun DateChip(dateLabel: String, onClick: () -> Unit) {
    MapMiniButton(
        text = dateLabel,
        onClick = onClick,
        onClickLabel = str(R.string.p_choose_a_date),
        modifier = Modifier.tourTarget("today.pickers"),
    ) {
        Icon(
            Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(start = 4.dp).size(14.dp),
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

private val MiniShape = RoundedCornerShape(16.dp)
