package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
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
    /** The child shown: their face leads each arrival. */
    faceKey: String?,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (Geofence) -> Unit,
    onFocus: (Geofence) -> Unit,
    /** "Add a place": the same sheet the map's Add opens. */
    onAdd: () -> Unit,
    loaded: Boolean = true,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    MapSheet(onDismiss, sheetState) {
        TourLayer()
        PlacesList(
            geofences = geofences,
            events = events,
            faceKey = faceKey,
            onDelete = onDelete,
            onEdit = onEdit,
            onFocus = onFocus,
            onAdd = onAdd,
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
    MapSheet(onDismiss, sheetState) {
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
 * A sheet of the map in the design's look: card colour, 30 dp corners and the
 * short grey handle. [scrim] is lighter for the sheet that leaves the map in view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState,
    scrim: Color = SHEET_SCRIM,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = Shapes.sheet,
        containerColor = AppTheme.colors.card,
        scrimColor = scrim,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 9.dp)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.strongLine),
            )
        },
        content = content,
    )
}

/** The dim behind a sheet: the design's navy at half strength. */
private val SHEET_SCRIM = Color(0x8014213D)

/** "© OpenMapTiles © OpenStreetMap contributors", small, on the map just above the panel under it. */
@Composable
internal fun MapCredit(modifier: Modifier = Modifier) {
    Text(
        str(R.string.p_openmaptiles_openstreetmap),
        style = OkType.small.copy(fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight.Normal),
        color = CREDIT_INK,
        maxLines = 1,
        modifier = modifier
            .padding(start = 12.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = CREDIT_PLATE))
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

private val CREDIT_INK = Color(0xFF394A66)
private const val CREDIT_PLATE = 0.86f

/** The top corners of the panel under the map. */
internal val PANEL_SHAPE = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Under the live map (prototype "Live"): the page colour rising over the map with
 * the exact position and a button that flies back to the child. It runs down
 * behind the Menu.
 */
@Composable
internal fun MapLivePanel(name: String, lat: Double, lng: Double, onFind: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        MapCredit()
        Surface(shape = PANEL_SHAPE, color = AppTheme.colors.groupedBackground, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = LocalBottomBarInset.current + 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(OkIcons.Pin, contentDescription = null, tint = PIN_RED, modifier = Modifier.size(19.dp))
                    CoordinatesPill(lat, lng, onMap = false, flat = true)
                }
                MapMiniButton(
                    str(R.string.map_find_x, name),
                    onClick = onFind,
                    modifier = Modifier.padding(top = 4.dp).tourTarget("map.recenter"),
                )
            }
        }
    }
}

/** The map's looks, one to a row; the chosen one is ticked. Settings shows the same choice. */
@Composable
internal fun MapStyleSheet(selected: MapStyle, onPick: (MapStyle) -> Unit, onDismiss: () -> Unit) {
    OkSheet(str(R.string.map_style_title), onDismiss) {
        MapStyle.entries.forEach { style ->
            val chosen = style == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(Shapes.field)
                    .background(if (chosen) AppTheme.colors.soft else Color.Transparent)
                    .selectable(selected = chosen, role = Role.RadioButton) { onPick(style) }
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(style.label, style = OkType.label.copy(fontSize = 16.5.sp), color = MaterialTheme.colorScheme.onSurface)
                    Text(style.description, style = OkType.small, color = AppTheme.colors.secondaryLabel)
                }
                OkChoiceDot(chosen)
            }
        }
    }
}
