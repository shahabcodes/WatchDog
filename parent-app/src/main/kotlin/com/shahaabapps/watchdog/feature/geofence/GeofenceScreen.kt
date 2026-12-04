package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.theme.Brand
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.travel.TravelHistoryViewModel
import com.shahaabapps.watchdog.util.MapStyleViewModel
import com.shahaabapps.watchdog.util.OpenFreeMap
import com.shahaabapps.watchdog.util.rememberOpenFreeMapController
import kotlinx.coroutines.launch

// The Map tab: the live map with saved places, adding places, and the Today
// replay. Its parts live beside it: MapControls (floating controls), MapOverlays
// (what's drawn on the map), HistorySheet / HistoryTimeline (Today), PlaceDraft,
// AddPlace and PlaceEditors (new places), PlacesList, and the plain text and
// playback maths in MapText / Playback.

private val DEFAULT_CENTER = 25.2854 to 51.5310 // Doha fallback (lat, lng)

/** A live fix older than this is treated as stale (dot dims, chip shows age). */
private const val STALE_FIX_MS = 5 * 60_000L

/**
 * Space kept clear at the bottom of the map for the app's sync pill ("Syncing…"),
 * which the shell shows bottom-center; the Places button sits above it.
 */
private val BOTTOM_LANE = 60.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeofenceScreen(
    onBack: () -> Unit,
    showBack: Boolean = true,
    viewModel: GeofenceViewModel = hiltViewModel(),
    mapStyleViewModel: MapStyleViewModel = hiltViewModel(),
) {
    val mapStyle by mapStyleViewModel.style.collectAsStateWithLifecycle()
    val geofences by viewModel.geofences.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val childLocation by viewModel.childLocation.collectAsStateWithLifecycle()
    val child by viewModel.child.collectAsStateWithLifecycle()

    // The place being added (pin or area), and its sheets.
    val draft = remember { PlaceDraft() }
    var showList by remember { mutableStateOf(false) }
    var editingGeofence by remember { mutableStateOf<Geofence?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun removePoint(index: Int) {
        val removed = draft.removePoint(index) ?: return
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Point removed",
                actionLabel = "Undo",
                withDismissAction = true,
            )
            if (result == SnackbarResult.ActionPerformed) draft.restorePoint(index, removed)
        }
    }

    val initialCenter = childLocation?.let { it.latitude to it.longitude }
        ?: geofences.firstOrNull()?.let { it.latitude to it.longitude }
        ?: events.firstOrNull()?.let { it.latitude to it.longitude }
        ?: DEFAULT_CENTER
    val controller = rememberOpenFreeMapController(initialCenter.first, initialCenter.second, 17.0)

    // Each time the Map tab is (re)opened, fly the camera to the child's
    // current location, zoomed in. `remember` (not saveable) resets on re-entry
    // so switching back to the tab always re-centers on the child.
    var didInitialCenter by remember { mutableStateOf(false) }
    LaunchedEffect(childLocation, geofences, controller.hasMap()) {
        if (!didInitialCenter && controller.hasMap()) {
            val target = childLocation?.let { it.latitude to it.longitude }
                ?: geofences.firstOrNull()?.let { it.latitude to it.longitude }
            if (target != null) {
                didInitialCenter = true
                runCatching { controller.animateTo(target.first, target.second, 17.5) }
            }
        }
    }

    val palette = rememberMapPalette()
    val accent = palette.accent
    // Same colours as the child's avatar on every other screen (seeded by kid key).
    val childColors = remember(child?.kidKey, viewModel.childId) {
        Brand.avatarColors(child?.kidKey ?: viewModel.childId)
    }
    val childInitial = child?.name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val livePulse = liveLocationPulse(animate = !rememberReducedMotion())

    // ---- History / playback (reuses the travel data for this child) ----
    val travelVm: TravelHistoryViewModel = hiltViewModel()
    val travelState by travelVm.uiState.collectAsStateWithLifecycle()
    // Default to Live (current location), zoomed in; Today is a tap away.
    var historyMode by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showFromPicker by remember { mutableStateOf(false) }
    var showToPicker by remember { mutableStateOf(false) }
    // The walk-through switches to Today and opens the add / places sheets for its steps.
    TourScene("map.today") { historyMode = it }
    TourScene("map.add") { draft.showCategorySheet = it }
    TourScene("map.places") { showList = it }

    val trail = remember(travelState.trail) { travelState.trail.sortedBy { it.timestampMillis } }
    // Contiguous segments, broken where there's a dead-zone gap (no signal/GPS).
    val historySegments = remember(trail) { splitTrailSegments(trail) }
    // Total distance travelled on the day, in km (summed across the trail).
    val dayDistanceKm = remember(trail) { trailDistanceKm(trail) }
    val startMs = trail.firstOrNull()?.timestampMillis ?: 0L
    val endMs = trail.lastOrNull()?.timestampMillis ?: 0L
    val rangeMs = (endMs - startMs).coerceAtLeast(0L)
    val progress = remember { Animatable(0f) }
    var playing by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }

    // Reset playback whenever the day/data changes or we leave history.
    LaunchedEffect(historyMode, travelState.date, trail.size) {
        playing = false
        runCatching { progress.snapTo(0f) }
    }
    // Drive playback (see playbackDurationMs); 2x / 4x skim faster.
    LaunchedEffect(playing, speed) {
        if (playing && rangeMs > 0L) {
            val remaining = (1f - progress.value).coerceAtLeast(0f)
            val durationMs = playbackDurationMs(rangeMs, remaining, speed)
            // No runCatching: a speed change cancels this effect, and swallowing
            // the CancellationException here would wrongly pause playback. Let it
            // propagate; `playing = false` then runs only on a natural finish.
            progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
            playing = false
        }
    }
    // Only when there's no live fix to center on, fall back to framing the
    // day's trail (otherwise the current-location center above wins, so opening
    // the tab always lands zoomed in on the child).
    var historyCentered by remember { mutableStateOf(false) }
    LaunchedEffect(historyMode) { if (!historyMode) historyCentered = false }
    LaunchedEffect(historyMode, trail.size, childLocation, controller.hasMap()) {
        if (historyMode && childLocation == null && !historyCentered && trail.isNotEmpty() && controller.hasMap()) {
            historyCentered = true
            val (cLat, cLng) = trailCenter(trail)!!
            runCatching { controller.moveTo(cLat, cLng, 16.5) }
        }
    }

    // Chronological numbering for the day's stops (map markers ↔ timeline list).
    val stopNumbers = remember(travelState.stops) { numberStops(travelState.stops) }
    // Every point of the day, for the "fit day" button.
    val fitPoints = remember(trail, travelState.stops, childLocation) {
        buildList {
            trail.forEach { add(it.latitude to it.longitude) }
            travelState.stops.forEach { add(it.stop.latitude to it.stop.longitude) }
            childLocation?.let { add(it.latitude to it.longitude) }
        }
    }
    // How stale the live fix is (null when unknown); dims the dot + shows a chip.
    val locationAgeMs = childLocation?.timestampMillis
        ?.let { if (it > 0) System.currentTimeMillis() - it else null }
    val liveStale = locationAgeMs != null && locationAgeMs > STALE_FIX_MS

    Box(modifier = Modifier.fillMaxSize()) {
        OpenFreeMap(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            gesturesEnabled = true,
            style = mapStyle,
            onMapClick = { lat, lng -> if (!historyMode) draft.tap(lat, lng) },
            overlay = {
                // Saved places (faint in history mode, for context).
                drawSavedPlaces(controller, geofences, historyMode, palette)
                if (historyMode) {
                    val t = playbackTime(startMs, progress.value, rangeMs)
                    drawPlayback(controller, trail, historySegments, t, travelState.stops, stopNumbers, palette)
                } else {
                    // In-progress drawing, then the live fix's accuracy ring.
                    drawDraft(controller, draft.mode, draft.pending, draft.pendingRadius, draft.selectedIcon, draft.area, palette)
                    drawAccuracyRing(controller, childLocation, accent)
                }
            },
            pulseOverlay = {
                // Only the animated live dot lives here, so the 60fps pulse repaints
                // just this tiny layer, not the whole map overlay.
                if (!historyMode) {
                    childLocation?.let { loc ->
                        // The child's avatar (initial + name tag), not a plain blue
                        // dot that reads as "my location" and doesn't say whose.
                        drawChildPin(
                            controller,
                            loc.latitude, loc.longitude,
                            colors = childColors,
                            initial = childInitial,
                            name = child?.name,
                            diameterPx = palette.childPx,
                            labelTextPx = palette.labelPx,
                            pulse = if (liveStale) 0f else livePulse,
                            faded = liveStale,
                        )
                    }
                }
            },
        )

        WaitingForFixCard(
            show = !historyMode && childLocation == null,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = Spacing.xl),
        )

        MapTopControls(
            showBack = showBack,
            onBack = onBack,
            historyMode = historyMode,
            onLive = { historyMode = false },
            onHistory = { historyMode = true },
            mode = draft.mode,
            selectedIcon = draft.selectedIcon,
            onAdd = { draft.showCategorySheet = true },
            date = travelState.date,
            fromMinute = travelState.fromMinute,
            toMinute = travelState.toMinute,
            onPickDate = { showDatePicker = true },
            onPickFrom = { showFromPicker = true },
            onPickTo = { showToPicker = true },
            placing = draft.placing,
            near = childLocation?.let { it.latitude to it.longitude },
            onPickAddress = { hit -> draft.dropPin(hit.latitude, hit.longitude) },
            onCancelPlacing = { draft.cancel() },
            locationAgeMs = locationAgeMs,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Center the camera on a new place above its sheet, so the radius circle stays in view.
        LaunchedEffect(draft.pending, draft.showCircleSheet) {
            val p = draft.pending
            if (draft.showCircleSheet && p != null) {
                runCatching { showAboveSheet(controller, p.first, p.second) }
            }
        }

        // Fit-day + recenter controls (history mode).
        if (historyMode) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = Spacing.md)
                    .tourTarget("today.fit"),
            ) {
                MapRoundButton(Icons.Filled.FitScreen, "Fit the whole day") {
                    runCatching { controller.fitBounds(fitPoints) }
                }
                MapRoundButton(Icons.Filled.MyLocation, "Recenter") {
                    val target = childLocation?.let { it.latitude to it.longitude }
                        ?: trail.lastOrNull()?.let { it.latitude to it.longitude }
                    target?.let { runCatching { controller.animateTo(it.first, it.second, 17.0) } }
                }
            }
        } else {
            // Live mode: a "go to current location" button, bottom-right like
            // Google Maps, floated above the Places FAB.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = Spacing.lg, bottom = BOTTOM_LANE + 72.dp)
                    .tourTarget("map.recenter"),
            ) {
                MapRoundButton(Icons.Filled.MyLocation, "Go to current location") {
                    childLocation?.let { runCatching { controller.animateTo(it.latitude, it.longitude, 17.5) } }
                }
            }
        }

        // History playback bar + timeline (bottom)
        if (historyMode) {
            HistorySheet(
                dateLabel = dateLabel(travelState.date),
                placesCount = travelState.stops.size,
                distanceKm = dayDistanceKm,
                stops = travelState.stops,
                progress = progress,
                playing = playing,
                hasTrail = trail.isNotEmpty() && rangeMs > 0L,
                timeLabel = {
                    if (trail.isEmpty()) "No path this day"
                    else timeLabel(playbackTime(startMs, progress.value, rangeMs))
                },
                startMs = startMs,
                rangeMs = rangeMs,
                speed = speed,
                accent = accent,
                onPlayPause = { playing = !playing },
                onScrub = { playing = false; scope.launch { progress.snapTo(it) } },
                onSpeedChange = { speed = it },
                onFocus = { la, ln -> runCatching { controller.animateTo(la, ln, 17.0) } },
                onSaveAsPlace = { la, ln ->
                    // Jump to Live and open the add-place sheet prefilled at this stop.
                    draft.saveStopAsPlace(la, ln)
                    historyMode = false
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (draft.mode == DrawMode.AREA && draft.area.isNotEmpty()) {
            AreaDraftBar(
                points = draft.area.size,
                onUndo = { removePoint(draft.area.lastIndex) },
                onClear = { draft.area = emptyList() },
                onSave = { draft.showAreaSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = Spacing.md, end = Spacing.md, bottom = BOTTOM_LANE)
                    .fillMaxWidth(),
            )
        } else {
            // Places list FAB
            ExtendedFloatingActionButton(
                onClick = { showList = true },
                icon = { Icon(Icons.Filled.Place, contentDescription = null) },
                text = { Text("Places (${geofences.size})") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = Spacing.lg, bottom = BOTTOM_LANE)
                    .tourTarget("map.places"),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = BOTTOM_LANE + 72.dp),
        )
    }

    // What to add, then naming the new place or area.
    AddPlaceSheets(
        draft = draft,
        childName = child?.name,
        onLeaveToday = { historyMode = false },
        onSaveCircle = { name, lat, lng, radius, trigger, icon, active ->
            viewModel.saveGeofence(name, lat, lng, radius, trigger, icon, active)
        },
        onSaveArea = { name, points, trigger, icon, active ->
            viewModel.saveArea(name, points, trigger, icon, active)
        },
    )

    // Places list sheet
    if (showList) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showList = false }, sheetState = sheetState) {
            TourLayer()
            PlacesList(
                geofences = geofences,
                events = events,
                onDelete = { showList = false; viewModel.deleteGeofence(it) },
                onEdit = { showList = false; editingGeofence = it },
                onFocus = { g ->
                    showList = false
                    runCatching { controller.animateTo(g.latitude, g.longitude, 17.0) }
                },
            )
        }
    }

    // Edit place sheet
    val editing = editingGeofence
    if (editing != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { editingGeofence = null }, sheetState = sheetState) {
            EditGeofenceEditor(
                geofence = editing,
                childName = child?.name,
                onSave = { name, radius, icon, trigger, active ->
                    viewModel.updateGeofence(editing, name, radius, icon, trigger, active)
                    editingGeofence = null
                },
            )
        }
    }

    // History date + time-range pickers
    if (showDatePicker) {
        DayPickerDialog(
            date = travelState.date,
            onPick = { travelVm.setDate(it) },
            onDismiss = { showDatePicker = false },
        )
    }
    if (showFromPicker) {
        TimeRangePickerDialog(
            initialMinutes = travelState.fromMinute,
            onDismiss = { showFromPicker = false },
            onConfirm = { travelVm.setTimeRange(it, travelState.toMinute); showFromPicker = false },
        )
    }
    if (showToPicker) {
        TimeRangePickerDialog(
            initialMinutes = travelState.toMinute,
            onDismiss = { showToPicker = false },
            onConfirm = { travelVm.setTimeRange(travelState.fromMinute, it); showToPicker = false },
        )
    }
}
