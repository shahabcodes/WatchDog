package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Distances under this would read "0.0 km", so the summary in words is shown instead. */
private const val SHOWN_DISTANCE_KM = 0.1

/**
 * The day in stops (prototype "The day in stops"): how far they went in large,
 * then one card with every stop in the order it happened and the way between.
 */
@Composable
internal fun DayStops(
    dateLabel: String,
    placesCount: Int,
    distanceKm: Double,
    stops: List<TravelStopItem>,
    accent: Color,
    onFocus: (Double, Double) -> Unit,
    onSaveAsPlace: (Double, Double, String?) -> Unit,
) {
    val ordered = remember(stops) { chronologicalStops(stops) }
    // The same numbers as the markers on the map.
    val numbers = remember(stops) { numberStops(stops) }
    val digest = remember(stops) { dayDigest(stops) }
    Column(modifier = Modifier.padding(top = Spacing.md)) {
        DayTotal(dateLabel, placesCount, distanceKm)
        if (digest != null) {
            Text(
                digest,
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (ordered.isEmpty()) {
            Text(
                str(R.string.p_no_stops_recorded_for_this_window),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        } else {
            StopsCard(ordered, numbers, accent, onFocus, onSaveAsPlace)
        }
    }
}

/** Every stop of the day in one card, earliest first; it scrolls when the day is long. */
@Composable
private fun StopsCard(
    ordered: List<TravelStopItem>,
    numbers: Map<String, Int>,
    accent: Color,
    onFocus: (Double, Double) -> Unit,
    onSaveAsPlace: (Double, Double, String?) -> Unit,
) {
    Surface(shape = Shapes.listCard, color = AppTheme.colors.card, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        LazyColumn(
            modifier = Modifier.heightIn(max = 260.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            itemsIndexed(ordered, key = { _, stopItem -> stopItem.stop.id }) { i, item ->
                StopRow(
                    item = item,
                    accent = accent,
                    number = numbers[item.stop.id],
                    onSaveAsPlace = if (item.placeName == null && !item.current) {
                        { onSaveAsPlace(item.stop.latitude, item.stop.longitude, item.address) }
                    } else {
                        null
                    },
                    onClick = { onFocus(item.stop.latitude, item.stop.longitude) },
                )
                // The way from this stop to the next one.
                val next = ordered.getOrNull(i + 1)
                if (!item.current && next != null && !next.current) LegRow(legLabel(next.stop, item.stop))
            }
        }
    }
}

/** "2.5 km" in large with "4 places · Today" beside it; in words when they barely moved. */
@Composable
private fun DayTotal(dateLabel: String, placesCount: Int, distanceKm: Double) {
    if (distanceKm < SHOWN_DISTANCE_KM) {
        Text(daySummary(placesCount, distanceKm, dateLabel), style = OkType.childName, color = MaterialTheme.colorScheme.onSurface)
        return
    }
    val places = if (placesCount == 1) str(R.string.pb_1_place) else str(R.string.pb_x_places, placesCount)
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            "${"%.1f".format(distanceKm)} km",
            style = OkType.headline.copy(fontSize = 36.sp, lineHeight = 40.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            "$places · $dateLabel",
            style = OkType.small.copy(fontSize = 15.sp),
            color = AppTheme.colors.secondaryLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).alignByBaseline(),
        )
    }
}

/** One stop: its number in a square, its name and times, and "Save place" when it isn't one yet. */
@Composable
private fun StopRow(
    item: TravelStopItem,
    accent: Color,
    number: Int?,
    onSaveAsPlace: (() -> Unit)?,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(accent),
        ) {
            if (number != null) {
                Text("$number", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            } else {
                // Where they are now has no number: it isn't a finished stop.
                Icon(OkIcons.Pin, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                stopTitle(item),
                style = OkType.label.copy(fontSize = 17.sp, lineHeight = 21.sp),
                fontWeight = OkWeight.Label,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                stopDetail(item),
                style = OkType.small,
                color = if (item.current) accent else AppTheme.colors.secondaryLabel,
            )
        }
        if (onSaveAsPlace != null) {
            MapMiniButton(str(R.string.p_save_place), onSaveAsPlace, fill = AppTheme.colors.soft)
        }
    }
}

/** The way between two stops: a dotted line under the number, and how long and how far. */
@Composable
private fun LegRow(leg: String) {
    val line = AppTheme.colors.separator
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(29.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 15.dp),
    ) {
        Canvas(modifier = Modifier.size(width = 4.dp, height = 36.dp)) {
            drawLine(
                line,
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = size.width,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
            )
        }
        Text(leg, style = OkType.small, color = AppTheme.colors.secondaryLabel)
    }
}

/** Picks the Today view's day; [onPick] gets the date chosen (nothing when none is). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayPickerDialog(date: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val dpState = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                dpState.selectedDateMillis?.let {
                    onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.p_cancel)) } },
    ) { DatePicker(state = dpState) }
}

/** Picks one end of the Today view's time window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeRangePickerDialog(initialMinutes: Int, onDismiss: () -> Unit, onConfirm: (minutes: Int) -> Unit) {
    val tpState = rememberTimePickerState(initialHour = initialMinutes / 60, initialMinute = initialMinutes % 60, is24Hour = false)
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_pick_a_time),
        confirmText = "OK",
        onConfirm = { onConfirm(tpState.hour * 60 + tpState.minute) },
        dismissText = str(R.string.p_cancel),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            TimePicker(state = tpState)
        }
    }
}
