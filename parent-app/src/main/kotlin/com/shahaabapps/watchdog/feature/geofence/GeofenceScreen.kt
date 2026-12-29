package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.childCharacterOf
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.DeviceSwitch
import com.shahaabapps.watchdog.feature.kids.WhichChildRow
import com.shahaabapps.watchdog.feature.travel.TravelHistoryViewModel
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.util.MapStyleViewModel
import com.shahaabapps.watchdog.util.OpenFreeMap
import com.shahaabapps.watchdog.util.rememberOpenFreeMapController
import kotlinx.coroutines.launch

// The Map tab: the live map with saved places, adding places, and the Today
// replay. Its parts live beside it: MapControls (floating controls), MapOverlays
// (what's drawn on the map), HistorySheet / HistoryTimeline (Today), PlaceDraft,
// AddPlace and PlaceEditors (new places), PlacesList, GeofenceScreenParts (sheets,
// pickers, side buttons, camera and the replay clock), and the plain text, framing
// and playback maths in MapText / MapFraming / Playback.

/**
 * Space kept clear at the bottom of the map for the app's sync pill ("Syncing…"),
 * which the shell shows bottom-center; the Places button sits above it.
 */
private val BOTTOM_LANE = 60.dp

/** [BOTTOM_LANE] above the floating tab bar, which the map runs on behind. */
@Composable
@ReadOnlyComposable
private fun bottomLane(): Dp = BOTTOM_LANE + LocalBottomBarInset.current

@Composable
fun GeofenceScreen(
    onBack: () -> Unit,
    showBack: Boolean = true,
    /** The family and the child shown, for the row that picks whose map this is. */
    children: List<ChildChoice> = emptyList(),
    selectedChildId: String = "",
    onSelectChild: (String) -> Unit = {},
    viewModel: GeofenceViewModel = hiltViewModel(),
    mapStyleViewModel: MapStyleViewModel = hiltViewModel(),
) {
    val mapStyle by mapStyleViewModel.style.collectAsStateWithLifecycle()
    val geofences by viewModel.geofences.collectAsStateWithLifecycle()
    val placesLoaded by viewModel.placesLoaded.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val childLocation by viewModel.childLocation.collectAsStateWithLifecycle()
    val child by viewModel.child.collectAsStateWithLifecycle()

    // The place being added (pin or area), and its sheets.
    val draft = remember { PlaceDraft() }
    var showList by remember { mutableStateOf(false) }
    var showStyle by remember { mutableStateOf(false) }
    var editingGeofence by remember { mutableStateOf<Geofence?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun removePoint(index: Int) {
        val removed = draft.removePoint(index) ?: return
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = str(R.string.p_point_removed),
                actionLabel = str(R.string.p_undo),
                withDismissAction = true,
            )
            if (result == SnackbarResult.ActionPerformed) draft.restorePoint(index, removed)
        }
    }

    val initialCenter = initialMapCenter(
        childLocation?.let { it.latitude to it.longitude },
        geofences.firstOrNull()?.let { it.latitude to it.longitude },
        events.firstOrNull()?.let { it.latitude to it.longitude },
    )
    val controller = rememberOpenFreeMapController(initialCenter.first, initialCenter.second, 17.0)

    CenterOnChildWhenOpened(controller, childLocation, geofences)

    val palette = rememberMapPalette()
    val accent = palette.accent
    // The child's face as it is on every other screen: their photo, else their
    // character, on their colour.
    val pinKey = child?.kidKey ?: viewModel.childId
    val pinColor = childColorOf(pinKey)
    val childColors = remember(pinColor) { listOf(pinColor.from(false), pinColor.to(false)) }
    val childInitial = childInitialOf(child?.name)
    val childPhoto = LocalChildPhotos.current[pinKey] ?: ImageBitmap.imageResource(childCharacterOf(pinKey).picture)
    // The rest of the family, smaller and still, so the child shown stands out.
    val others = children.filter { it.id != selectedChildId }
    val familyVm: FamilyPinsViewModel = hiltViewModel()
    val otherIds = others.map { it.id }
    val otherLocations by remember(otherIds) { familyVm.locations(otherIds) }.collectAsStateWithLifecycle(emptyMap())
    val otherPins = others.map { other ->
        val color = childColorOf(other.key)
        val face = LocalChildPhotos.current[other.key] ?: ImageBitmap.imageResource(childCharacterOf(other.key).picture)
        other.id to PinIdentity(listOf(color.from(false), color.to(false)), childInitialOf(other.name), other.name, face)
    }
    val livePulse = liveLocationPulse(animate = !rememberReducedMotion())

    // ---- History / playback (reuses the travel data for this child) ----
    val travelVm: TravelHistoryViewModel = hiltViewModel()
    val travelState by travelVm.uiState.collectAsStateWithLifecycle()
    // Default to Live (current location), zoomed in; Today is a tap away.
    var historyMode by remember { mutableStateOf(false) }
    val pickers = remember { HistoryPickers() }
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
    val playback = rememberDayPlayback(historyMode, travelState.date, trail.size, rangeMs)
    val progress = playback.progress
    FrameDayWithoutFix(controller, historyMode, trail, childLocation)

    // Chronological numbering for the day's stops (map markers ↔ timeline list).
    val stopNumbers = remember(travelState.stops) { numberStops(travelState.stops) }
    // Every point of the day, for the "fit day" button.
    val fitPoints = remember(trail, travelState.stops, childLocation) {
        dayFitPoints(trail, travelState.stops, childLocation?.let { it.latitude to it.longitude })
    }
    // How stale the live fix is (null when unknown); dims the dot + shows a chip.
    val locationAgeMs = fixAgeMs(childLocation?.timestampMillis, System.currentTimeMillis())
    val liveStale = isStaleFix(locationAgeMs)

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
                    otherPins.forEach { (id, who) ->
                        otherLocations[id]?.let { at ->
                            drawChildPin(
                                controller,
                                at.latitude, at.longitude,
                                who = who,
                                diameterPx = palette.childPx * OTHER_PIN_SCALE,
                                labelTextPx = palette.labelPx,
                            )
                        }
                    }
                    childLocation?.let { loc ->
                        // The child's avatar (initial + name tag), not a plain blue
                        // dot that reads as "my location" and doesn't say whose.
                        drawChildPin(
                            controller,
                            loc.latitude, loc.longitude,
                            who = PinIdentity(childColors, childInitial, child?.name, childPhoto),
                            diameterPx = palette.childPx,
                            labelTextPx = palette.labelPx,
                            pulse = if (liveStale) 0f else livePulse,
                            faded = liveStale,
                        )
                    }
                }
            },
        )

        // Until the map's style and tiles are in: a "Loading map…" cover instead of a
        // blank beige screen, and a note when it can't load (offline).
        MapLoadingCover(controller, Modifier.fillMaxSize())
        WaitingForFixCard(
            show = !historyMode && childLocation == null,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = Spacing.xl),
        )

        val who = child?.name?.ifBlank { null } ?: str(R.string.p_your_child)
        val day = dateLabel(travelState.date)
        MapTopControls(
            // Live: how to use the map, over whose it is. Today: the child and day, over the day in a line.
            title = if (historyMode) {
                MapTitle(str(R.string.px_x_comma_x, who, day), daySummary(travelState.stops.size, dayDistanceKm, day))
            } else {
                MapTitle(str(R.string.px_move_turn_and_zoom), who)
            },
            whichChild = {
                WhichChildRow(children, selectedChildId, onSelectChild)
                DeviceSwitch(Modifier.padding(top = 6.dp))
            },
            rail = {
                MapRail(
                    historyMode = historyMode,
                    tools = MapRailTools(
                        placesLabel = if (placesLoaded) placesButtonDescription(geofences.size) else str(R.string.p_places),
                        // Fit shows the whole day in Today; live, it goes back to the child.
                        fitDescription = if (historyMode) str(R.string.p_fit_the_whole_day) else str(R.string.map_find_x, who),
                        onStyle = { showStyle = true },
                        onPlaces = { showList = true },
                        onAdd = { draft.showCategorySheet = true },
                        onFit = {
                            if (historyMode) {
                                runCatching { controller.fitBounds(fitPoints) }
                            } else {
                                childLocation?.let { runCatching { controller.animateTo(it.latitude, it.longitude, 17.5) } }
                            }
                        },
                        onRecenter = {
                            val target = childLocation?.let { it.latitude to it.longitude }
                                ?: trail.lastOrNull()?.let { it.latitude to it.longitude }
                            target?.let { runCatching { controller.animateTo(it.first, it.second, 17.0) } }
                        },
                    ),
                )
            },
            showBack = showBack,
            onBack = onBack,
            historyMode = historyMode,
            onLive = { historyMode = false },
            onHistory = { historyMode = true },
            mode = draft.mode,
            area = AreaDraft(
                points = draft.area.size,
                onUndo = { removePoint(draft.area.lastIndex) },
                onFinish = { draft.showAreaSheet = true },
            ),
            date = travelState.date,
            fromMinute = travelState.fromMinute,
            toMinute = travelState.toMinute,
            onPickDate = { pickers.date = true },
            onPickFrom = { pickers.from = true },
            onPickTo = { pickers.to = true },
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

        // History playback bar + timeline (bottom)
        if (historyMode) {
            HistorySheet(
                dateLabel = dateLabel(travelState.date),
                // Only once the child is known, so the strip never shows someone else's face.
                faceKey = child?.kidKey,
                placesCount = travelState.stops.size,
                distanceKm = dayDistanceKm,
                stops = travelState.stops,
                progress = progress,
                playing = playback.playing,
                hasTrail = trail.isNotEmpty() && rangeMs > 0L,
                timeLabel = {
                    if (trail.isEmpty()) str(R.string.p_no_path_this_day)
                    else timeLabel(playbackTime(startMs, progress.value, rangeMs))
                },
                startMs = startMs,
                rangeMs = rangeMs,
                speed = playback.speed,
                accent = accent,
                onPlayPause = { playback.playing = !playback.playing },
                onScrub = { playback.playing = false; scope.launch { progress.snapTo(it) } },
                onSpeedChange = { playback.speed = it },
                onPickDate = { pickers.date = true },
                onFocus = { la, ln -> runCatching { controller.animateTo(la, ln, 17.0) } },
                onSaveAsPlace = { la, ln, address ->
                    // The New place sheet pinned at this stop (drawn on the live map),
                    // named by its address; closing it unsaved comes back to Today.
                    draft.saveStopAsPlace(la, ln, address)
                    historyMode = false
                },
                // The sheet runs down behind the Menu, as the panel under the live map does.
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            // Under the live map: the exact position and "Find".
            childLocation?.let { loc ->
                MapLivePanel(
                    name = who,
                    lat = loc.latitude,
                    lng = loc.longitude,
                    onFind = { runCatching { controller.animateTo(loc.latitude, loc.longitude, 17.5) } },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomLane() + 72.dp),
        )
    }

    // What to add, then naming the new place or area.
    AddPlaceSheets(
        draft = draft,
        childName = child?.name,
        mapStyle = mapStyle,
        onLeaveToday = { historyMode = false },
        onBackToToday = { historyMode = true },
        onSaveCircle = { name, lat, lng, radius, trigger, icon, active ->
            viewModel.saveGeofence(name, lat, lng, radius, trigger, icon, active)
        },
        onSaveArea = { name, points, trigger, icon, active ->
            viewModel.saveArea(name, points, trigger, icon, active)
        },
    )

    if (showStyle) {
        MapStyleSheet(mapStyle, onPick = { mapStyleViewModel.choose(it); showStyle = false }, onDismiss = { showStyle = false })
    }

    // Places list sheet
    if (showList) {
        PlacesListSheet(
            geofences = geofences,
            loaded = placesLoaded,
            events = events,
            faceKey = child?.kidKey,
            onDismiss = { showList = false },
            onAdd = { showList = false; draft.showCategorySheet = true },
            onDelete = { showList = false; viewModel.deleteGeofence(it) },
            onEdit = { showList = false; editingGeofence = it },
            onFocus = { g ->
                showList = false
                runCatching { controller.animateTo(g.latitude, g.longitude, 17.0) }
            },
        )
    }

    // Edit place sheet
    val editing = editingGeofence
    if (editing != null) {
        EditPlaceSheet(
            geofence = editing,
            childName = child?.name,
            mapStyle = mapStyle,
            onDismiss = { editingGeofence = null },
            // The same delete the Places list runs, after the same question.
            onDelete = { editingGeofence = null; viewModel.deleteGeofence(it) },
            onSave = { name, radius, icon, trigger, active ->
                viewModel.updateGeofence(editing, name, radius, icon, trigger, active)
                editingGeofence = null
            },
        )
    }

    // History date + time-range pickers
    HistoryPickerDialogs(
        pickers = pickers,
        date = travelState.date,
        fromMinute = travelState.fromMinute,
        toMinute = travelState.toMinute,
        onPickDate = { travelVm.setDate(it) },
        onPickRange = { from, to -> travelVm.setTimeRange(from, to) },
    )
}

/** The size of another child's pin beside the pin of the child shown. */
private const val OTHER_PIN_SCALE = 0.8f
