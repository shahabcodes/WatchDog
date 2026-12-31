package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Distances under this would read "0.0 km", so the summary in words is shown instead. */
private const val SHOWN_DISTANCE_KM = 0.1

/** The day's time window, and the pickers that change either end. */
internal class DayWindow(val fromMinute: Int, val toMinute: Int, val onPickFrom: () -> Unit, val onPickTo: () -> Unit)

/**
 * The day in stops (prototype "The day in stops"), a page of its own: how far
 * they went in large, then one card with every stop in the order it happened and
 * the way between. Tapping a stop goes back to the map at that stop.
 */
@Composable
internal fun DayStopsPage(
    childName: String,
    dateLabel: String,
    placesCount: Int,
    distanceKm: Double,
    stops: List<TravelStopItem>,
    /** The day's positions, for the times between stops when none came in. */
    trail: List<TrailPoint>,
    accent: Color,
    window: DayWindow,
    onBack: () -> Unit,
    onStop: (TravelStopItem) -> Unit,
    onSaveAsPlace: (Double, Double, String?) -> Unit,
) {
    val ordered = remember(stops) { chronologicalStops(stops) }
    // The same numbers as the markers on the map.
    val numbers = remember(stops) { numberStops(stops) }
    MapPage(str(R.string.py_xs_day, childName), onBack) {
        val leave = LocalLeavePage.current
        DayTotal(dateLabel, placesCount, distanceKm)
        if (ordered.isEmpty()) {
            Text(str(R.string.p_no_stops_recorded_for_this_window), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        } else {
            StopsCard(
                ordered,
                numbers,
                trail,
                accent,
                onStop = { leave({}, { onStop(it) }) },
                onSaveAsPlace = { lat, lng, address -> leave({}, { onSaveAsPlace(lat, lng, address) }) },
            )
        }
        // The app's own: the part of the day shown, from one time to another.
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            MapMiniButton(
                str(R.string.py_from_x, minuteLabel(window.fromMinute)),
                onClick = window.onPickFrom,
                onClickLabel = str(R.string.p_pick_a_time),
            )
            MapMiniButton(
                str(R.string.py_to_x, minuteLabel(window.toMinute)),
                onClick = window.onPickTo,
                onClickLabel = str(R.string.p_pick_a_time),
            )
        }
    }
}

/** Every stop of the day in one card, earliest first. */
@Composable
private fun StopsCard(
    ordered: List<TravelStopItem>,
    numbers: Map<String, Int>,
    trail: List<TrailPoint>,
    accent: Color,
    onStop: (TravelStopItem) -> Unit,
    onSaveAsPlace: (Double, Double, String?) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        ordered.forEachIndexed { i, item ->
            StopRow(
                item = item,
                accent = accent,
                number = numbers[item.stop.id],
                onSaveAsPlace = if (item.placeName == null && !item.current) {
                    { onSaveAsPlace(item.stop.latitude, item.stop.longitude, item.address) }
                } else {
                    null
                },
                onClick = { onStop(item) },
            )
            // The way from this stop to the next one.
            val next = ordered.getOrNull(i + 1)
            if (!item.current && next != null && !next.current) {
                val silent = remember(trail, item, next) { silentMinutes(trail, item.stop.departureMillis, next.stop.arrivalMillis) }
                LegRow(legWords(next.stop, item.stop, silent))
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
            style = OkType.headline.copy(fontSize = 38.sp, lineHeight = 40.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            // "4 places, today"; a date keeps its capitals.
            "$places, ${inSentence(dateLabel)}",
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
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent),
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
                style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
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
    val line = AppTheme.colors.strongLine
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(27.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = 17.dp),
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
        Text(leg, style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal), color = AppTheme.colors.secondaryLabel)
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
