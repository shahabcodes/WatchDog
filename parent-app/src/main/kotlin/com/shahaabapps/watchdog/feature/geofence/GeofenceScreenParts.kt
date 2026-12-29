package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSmallButton
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.CoordinatesPill
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.OpenFreeMapController
import java.time.LocalDate

/**
 * Each time the Map tab is (re)opened, fly the camera to the child's
 * current location, zoomed in. `remember` (not saveable) resets on re-entry
 * so switching back to the tab always re-centers on the child.
 */
@Composable
internal fun CenterOnChildWhenOpened(
    controller: OpenFreeMapController,
    childLocation: ChildLocation?,
    geofences: List<Geofence>,
) {
    // A saved place is only somewhere to look until the child's fix arrives. It used
    // to count as the opening view: when the places answered first, the map stayed on
    // the first place (Home) with the child, at School, off screen.
    var centeredOnChild by remember { mutableStateOf(false) }
    var centeredOnPlace by remember { mutableStateOf(false) }
    LaunchedEffect(childLocation, geofences, controller.hasMap()) {
        if (centeredOnChild || !controller.hasMap()) return@LaunchedEffect
        if (childLocation != null) {
            centeredOnChild = true
            runCatching { controller.animateTo(childLocation.latitude, childLocation.longitude, 17.5) }
        } else if (!centeredOnPlace) {
            geofences.firstOrNull()?.let { place ->
                centeredOnPlace = true
                runCatching { controller.animateTo(place.latitude, place.longitude, 17.5) }
            }
        }
    }
}

/**
 * Only when there's no live fix to center on, fall back to framing the
 * day's trail (otherwise the current-location center wins, so opening
 * the tab always lands zoomed in on the child).
 */
@Composable
internal fun FrameDayWithoutFix(
    controller: OpenFreeMapController,
    historyMode: Boolean,
    trail: List<TrailPoint>,
    childLocation: ChildLocation?,
) {
    var historyCentered by remember { mutableStateOf(false) }
    LaunchedEffect(historyMode) { if (!historyMode) historyCentered = false }
    LaunchedEffect(historyMode, trail.size, childLocation, controller.hasMap()) {
        // A past day with no live fix to frame on: centre on the day's trail, once.
        val needsFraming = historyMode && childLocation == null && !historyCentered
        if (needsFraming && trail.isNotEmpty() && controller.hasMap()) {
            historyCentered = true
            val (cLat, cLng) = trailCenter(trail)!!
            runCatching { controller.moveTo(cLat, cLng, 16.5) }
        }
    }
}

/** The Today replay's clock: [progress] runs 0..1 across the day's trail. */
@Stable
internal class DayPlayback(val progress: Animatable<Float, AnimationVector1D>) {
    var playing by mutableStateOf(false)
    var speed by mutableFloatStateOf(1f)
}

/** Playback for the Map tab's Today view; resets when the day or data changes or Today is left. */
@Composable
internal fun rememberDayPlayback(historyMode: Boolean, date: LocalDate, trailSize: Int, rangeMs: Long): DayPlayback {
    val playback = remember { DayPlayback(Animatable(0f)) }
    // Reset playback whenever the day/data changes or we leave history.
    LaunchedEffect(historyMode, date, trailSize) {
        playback.playing = false
        runCatching { playback.progress.snapTo(0f) }
    }
    // Drive playback (see playbackDurationMs); 2x / 4x skim faster.
    LaunchedEffect(playback.playing, playback.speed) {
        if (playback.playing && rangeMs > 0L) {
            val remaining = (1f - playback.progress.value).coerceAtLeast(0f)
            val durationMs = playbackDurationMs(rangeMs, remaining, playback.speed)
            // No runCatching: a speed change cancels this effect, and swallowing
            // the CancellationException here would wrongly pause playback. Let it
            // propagate; `playing = false` then runs only on a natural finish.
            playback.progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
            playback.playing = false
        }
    }
    return playback
}

/** Which of the Today date / From / To pickers is open. */
@Stable
internal class HistoryPickers {
    var date by mutableStateOf(false)
    var from by mutableStateOf(false)
    var to by mutableStateOf(false)
}

/** The Today date and time-range pickers, whichever [pickers] has open. */
@Composable
internal fun HistoryPickerDialogs(
    pickers: HistoryPickers,
    date: LocalDate,
    fromMinute: Int,
    toMinute: Int,
    onPickDate: (LocalDate) -> Unit,
    onPickRange: (from: Int, to: Int) -> Unit,
) {
    if (pickers.date) {
        DayPickerDialog(
            date = date,
            onPick = { onPickDate(it) },
            onDismiss = { pickers.date = false },
        )
    }
    if (pickers.from) {
        TimeRangePickerDialog(
            initialMinutes = fromMinute,
            onDismiss = { pickers.from = false },
            onConfirm = { onPickRange(it, toMinute); pickers.from = false },
        )
    }
    if (pickers.to) {
        TimeRangePickerDialog(
            initialMinutes = toMinute,
            onDismiss = { pickers.to = false },
            onConfirm = { onPickRange(fromMinute, it); pickers.to = false },
        )
    }
}

/** "Places": the saved places and recent arrivals / departures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlacesListSheet(
    geofences: List<Geofence>,
    events: List<GeofenceEvent>,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (Geofence) -> Unit,
    onFocus: (Geofence) -> Unit,
    loaded: Boolean = true,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        TourLayer()
        PlacesList(
            geofences = geofences,
            events = events,
            onDelete = onDelete,
            onEdit = onEdit,
            onFocus = onFocus,
            loaded = loaded,
        )
    }
}

/** Editing a saved place: name, radius, icon and alerts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditPlaceSheet(
    geofence: Geofence,
    childName: String?,
    mapStyle: MapStyle,
    onDismiss: () -> Unit,
    /** Deleting was confirmed: the same delete the Places list runs, with the place's id. */
    onDelete: (String) -> Unit,
    onSave: (name: String, radius: Float, icon: String, trigger: GeofenceTrigger, active: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // "Delete" asks first, with the same question the Places list asks.
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        DeletePlaceConfirm(geofence, onConfirm = { confirmDelete = false; onDelete(geofence.id) }, onDismiss = { confirmDelete = false })
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        EditGeofenceEditor(
            geofence = geofence,
            childName = childName,
            mapStyle = mapStyle,
            onDelete = { confirmDelete = true },
            onSave = onSave,
        )
    }
}

/**
 * The round buttons on the map's edge: "Fit the whole day" and "Recenter" in
 * Today, else "Go to current location" bottom-right like Google Maps, floated
 * above the Places FAB ([bottomLane] is kept clear below it).
 */
@Composable
internal fun BoxScope.MapSideButtons(
    historyMode: Boolean,
    bottomLane: Dp,
    onFitDay: () -> Unit,
    onRecenterDay: () -> Unit,
    live: MapLiveTools,
) {
    if (historyMode) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = Spacing.md)
                .tourTarget("today.fit"),
        ) {
            MapRoundButton(Icons.Filled.FitScreen, str(R.string.p_fit_the_whole_day), onFitDay, label = str(R.string.p_fit))
            MapRoundButton(Icons.Filled.MyLocation, str(R.string.p_recenter), onRecenterDay, label = str(R.string.p_find))
        }
    } else {
        // One rail on the right: Style, then Places.
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = Spacing.md, bottom = bottomLane + live.above),
        ) {
            MapRoundButton(OkIcons.Layers, str(R.string.map_style_change), live.onStyle, label = str(R.string.map_style))
            Box(Modifier.tourTarget("map.places")) {
                MapRoundButton(OkIcons.Pin, live.placesLabel, live.onPlaces, label = str(R.string.p_places))
            }
        }
    }
}

/** The live map's rail: what its two buttons do, and how far above the bottom lane it sits ([above]). */
internal class MapLiveTools(val above: Dp, val placesLabel: String, val onStyle: () -> Unit, val onPlaces: () -> Unit)

/** The card under the live map: whose place this is, the exact position, and a button that flies back to them. */
@Composable
internal fun MapWhereCard(name: String, lat: Double, lng: Double, onFind: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .softShadow(10.dp, WHERE_SHAPE)
            .clip(WHERE_SHAPE)
            .background(AppTheme.colors.card)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(AppTheme.colors.accent.copy(alpha = 0.12f)),
        ) {
            Icon(OkIcons.Pin, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(name, style = OkType.label, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            CoordinatesPill(lat, lng, onMap = false, flat = true)
        }
        OkSmallButton(
            str(R.string.map_find_x, name),
            onClick = onFind,
            filled = true,
            modifier = Modifier.padding(start = 8.dp).tourTarget("map.recenter"),
        )
    }
}

private val WHERE_SHAPE = RoundedCornerShape(22.dp)

/** The map's looks, one to a row; the chosen one is ticked. Settings shows the same choice. */
@Composable
internal fun MapStyleSheet(selected: MapStyle, onPick: (MapStyle) -> Unit, onDismiss: () -> Unit) {
    OkSheet(str(R.string.map_style_title), onDismiss) {
        MapStyle.entries.forEach { style ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .selectable(selected = style == selected, role = Role.RadioButton) { onPick(style) }
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(style.label, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
                    Text(style.description, style = OkType.small, color = AppTheme.colors.secondaryLabel)
                }
                OkChoiceDot(style == selected)
            }
        }
    }
}
