package com.shahaabapps.watchdog.feature.geofence

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.childCharacterOf
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.DeviceSwitch
import com.shahaabapps.watchdog.feature.kids.onComputer
import com.shahaabapps.watchdog.feature.travel.TravelHistoryViewModel
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.MapStyleViewModel
import com.shahaabapps.watchdog.util.OpenFreeMap
import com.shahaabapps.watchdog.util.rememberOpenFreeMapController
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

// The Map tab: the live map with saved places, adding places, and the Today
// replay. Its parts live beside it: MapControls (headline, chips and the rail),
// MapOverlays, PlaceMarks and ChildPin (what's drawn on the map), HistorySheet / HistoryTimeline
// (Today and the day's stops), PlaceDraft, AddPlace and PlaceEditors (new places),
// PlacesList, MapPage (the pages with a back header), GeofenceScreenParts (pages,
// pickers, the live panel, camera and the replay clock), and the plain text,
// framing and playback maths in MapText / MapFraming / Playback.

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
    val whereabouts by viewModel.whereabouts.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    // The map is drawn dark (the Dark style, the app's dark look, or Auto at night): the headline follows it.
    val night = mapStyle == MapStyle.DARK || mapStyle.cacheToken(AppTheme.colors.dark).endsWith("-dark")

    // The place being added (pin or area), and its sheets.
    val draft = remember { PlaceDraft() }
    // The list of saved places: closed, unless "Places" elsewhere asked for it just before opening this Map.
    var showList by remember { mutableStateOf(MapPlacesAsk.take(viewModel.childId)) }
    var showStyle by remember { mutableStateOf(false) }
    var showStops by remember { mutableStateOf(false) }
    var editingGeofence by remember { mutableStateOf<Geofence?>(null) }

    val scope = rememberCoroutineScope()

    val initialCenter = initialMapCenter(
        childLocation?.let { it.latitude to it.longitude },
        geofences.firstOrNull()?.let { it.latitude to it.longitude },
        events.firstOrNull()?.let { it.latitude to it.longitude },
    )
    val controller = rememberOpenFreeMapController(initialCenter.first, initialCenter.second, 17.0)

    val palette = rememberMapPalette()
    val accent = palette.accent
    // The child's face as it is on every other screen: their photo, else their
    // character, on their colour.
    val pinKey = child?.kidKey ?: viewModel.childId
    val pinColor = childColorOf(pinKey)
    val childColors = remember(pinColor) { listOf(pinColor.from(false), pinColor.to(false)) }
    val childInitial = childInitialOf(child?.name)
    val childPhoto = LocalChildPhotos.current[pinKey] ?: ImageBitmap.imageResource(childCharacterOf(pinKey).picture)
    // The rest of the family, the same size as the child shown (prototype), only still.
    val others = children.filter { it.id != selectedChildId }
    val familyVm: FamilyPinsViewModel = hiltViewModel()
    val otherIds = others.map { it.id }
    val otherLocations by remember(otherIds) { familyVm.locations(otherIds) }.collectAsStateWithLifecycle(emptyMap())
    val otherFaces = others.map { other ->
        val color = childColorOf(other.key)
        val face = LocalChildPhotos.current[other.key] ?: ImageBitmap.imageResource(childCharacterOf(other.key).picture)
        val colors = listOf(color.from(false), color.to(false))
        other.id to PinIdentity(colors, childInitialOf(other.name), other.name, face, palette.tagLetters)
    }
    // Everyone on the live map, the child shown last so their pin is on top.
    val livePins = otherFaces.mapNotNull { (id, face) ->
        otherLocations[id]?.let { MapPin(id, it.latitude, it.longitude, face) }
    } + listOfNotNull(
        childLocation?.let {
            val face = PinIdentity(childColors, childInitial, child?.name, childPhoto, palette.tagLetters)
            MapPin(selectedChildId, it.latitude, it.longitude, face, main = true)
        },
    )
    // Every saved place's white label, but for the ones a child stands in: their pin says it.
    val marks = rememberPlaceMarks(geofences, palette)

    // ---- History / playback (reuses the travel data for this child) ----
    val travelVm: TravelHistoryViewModel = hiltViewModel()
    val travelState by travelVm.uiState.collectAsStateWithLifecycle()
    // Default to Live (current location), zoomed in; Today is a tap away, and "Replay" elsewhere opens straight on it.
    var historyMode by remember { mutableStateOf(MapDayAsk.take(viewModel.childId)) }
    // A place row asked for its own minute: that day is shown, and the replay stands there once the day has loaded.
    var askedMoment by remember { mutableStateOf(if (historyMode) MapDayAsk.takeMoment() else null) }
    LaunchedEffect(Unit) {
        askedMoment?.let { travelVm.setDate(dayOf(it)) }
    }
    CenterOnChildWhenOpened(controller, childLocation, geofences, historyMode)
    val find = { childLocation?.let { runCatching { controller.animateTo(it.latitude, it.longitude, 17.5) } } }
    // Out of the day's replay: the live map, looking at where they are now.
    val leaveDay = {
        historyMode = false
        find()
    }
    // The phone's Back leaves the day's replay for the live map, as the "Live" chip does, before it leaves the Map.
    BackHandler(enabled = historyMode) { leaveDay() }
    // Adding a place was started from the Places page: leaving it unsaved goes back there, not to the map under it.
    var addFromList by remember { mutableStateOf(false) }
    // While a pin is being dropped or an area drawn, the phone's Back stops adding, one step back; it used to leave the Map.
    BackHandler(enabled = draft.placing && !historyMode) {
        draft.cancel()
        if (addFromList) showList = true
        addFromList = false
    }
    // "Add a place" closed with nothing picked: back on the Places page it was opened from.
    LaunchedEffect(draft.showCategorySheet, draft.placing) {
        if (addFromList && !draft.showCategorySheet && !draft.placing) {
            addFromList = false
            showList = true
        }
    }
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
    val playback = rememberDayPlayback(historyMode, travelState.date, trail.isNotEmpty(), rangeMs)
    val progress = playback.progress
    val still = rememberReducedMotion()
    // From the first position of the day to the last, and what the strip under the map covers.
    val span = DaySpan(startMs, rangeMs)
    val strip = remember(travelState.date, span) { stripSpan(travelState.date, span, ZoneId.systemDefault()) }
    // The replay moved by hand (the strip, its face, the pin on the map): it stops playing and stands where it was put.
    val scrub: (Float) -> Unit = { askedMoment = null; playback.playing = false; scope.launch { progress.snapTo(it) } }
    val playOrPause: () -> Unit = { scope.launch { playback.toggle(rangeMs) } }
    LaunchedEffect(askedMoment, startMs, rangeMs) {
        val at = askedMoment
        if (at != null && rangeMs > 0L && at in startMs..(startMs + rangeMs)) {
            playback.playing = false
            progress.snapTo(stopProgress(at, startMs, rangeMs))
            askedMoment = null
        }
    }

    // Chronological numbering for the day's stops (map markers ↔ timeline list).
    val stopNumbers = remember(travelState.stops) { numberStops(travelState.stops) }
    // The replay at the moment they got to a stop: from its number on the map, or its row in the day's list.
    val toStop: (TravelStopItem) -> Unit = { item ->
        if (rangeMs > 0L) scope.launch { playback.goTo(stopProgress(item.stop.arrivalMillis, startMs, rangeMs), still) }
    }
    // Every point of the day, for the "fit day" button.
    val fitPoints = remember(trail, travelState.stops, childLocation) {
        dayFitPoints(trail, travelState.stops, childLocation?.let { it.latitude to it.longitude })
    }
    FrameDayWhenOpened(
        controller,
        historyMode,
        travelState.date,
        // Only the day itself: where they are now is part of today, not of a day gone by.
        points = remember(trail, travelState.stops) { dayFitPoints(trail, travelState.stops, null) },
    )
    // The day as the map draws it, its path in the child's own colour.
    val dayOnMap = remember(trail, historySegments, travelState.stops, stopNumbers, pinColor) {
        DayOnMap(trail, historySegments, travelState.stops, stopNumbers, pinColor.ink(false), pinColor.to(false))
    }
    // The saved places a child stands in: on the live map now, in the replay at its moment. Read while drawing.
    val standingIn: () -> Set<String> = {
        val spots = if (historyMode) {
            listOfNotNull(positionAt(trail, playbackTime(startMs, progress.value, rangeMs)))
        } else {
            livePins.map { it.lat to it.lng }
        }
        placesHolding(geofences, spots)
    }
    // How stale the live fix is (null when unknown); dims the dot + shows a chip.
    val locationAgeMs = fixAgeMs(childLocation?.timestampMillis, System.currentTimeMillis())
    val liveStale = isStaleFix(locationAgeMs)
    // The soft rings under their face run only while they are on the move; in the replay, while the moment is a stay.
    val moving = rememberMoving(viewModel.childId, childLocation, trail) && !liveStale
    val staying by remember(historyMode, travelState.stops, startMs, rangeMs) {
        derivedStateOf { historyMode && stayingAt(travelState.stops, playbackTime(startMs, progress.value, rangeMs)) }
    }
    val pulse = rememberPulse(animate = !still && (if (historyMode) staying else moving))

    val who = child?.name?.ifBlank { null } ?: str(R.string.p_your_child)
    val day = dateLabel(travelState.date)

    // The map keeps its tap listener: it is told what a tap means as things stand now.
    val tapped by rememberUpdatedState<(Double, Double) -> Unit> { lat, lng ->
        val stop = if (historyMode) density.stopTapped(controller, travelState.stops, stopNumbers, lat, lng) else null
        // A tap on another child's pin shows that child (prototype).
        val kid = if (historyMode) null else density.pinTapped(controller, livePins, lat, lng, palette.childPx, palette.labelPx)
        val label = if (stop == null && kid == null) density.markTapped(controller, marks, standingIn(), lat, lng) else null
        when {
            // While a place is being added, taps place it.
            !historyMode && draft.placing -> draft.tap(lat, lng)
            stop != null -> toStop(stop)
            kid != null -> if (kid != selectedChildId) onSelectChild(kid)
            // A saved place's label opens that place.
            label != null -> editingGeofence = label
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OpenFreeMap(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            gesturesEnabled = true,
            style = mapStyle,
            onMapClick = { lat, lng -> tapped(lat, lng) },
            overlay = {
                drawPlaceGrounds(controller, geofences)
                if (historyMode) {
                    drawDayPath(controller, dayOnMap, playbackTime(startMs, progress.value, rangeMs), palette)
                } else {
                    // In-progress drawing, then the live fix's accuracy ring.
                    drawDraft(controller, draft)
                    drawAccuracyRing(controller, childLocation, accent)
                }
                drawPlaceMarks(controller, marks, standingIn())
                if (historyMode) drawDayStops(controller, dayOnMap, palette)
            },
            pulseOverlay = {
                // Only the pins live here, so the 60fps pulse repaints just this
                // tiny layer, not the whole map overlay.
                if (historyMode) {
                    val t = playbackTime(startMs, progress.value, rangeMs)
                    positionAt(trail, t)?.let { (la, ln) ->
                        drawChildPin(
                            controller, la, ln,
                            who = PinIdentity(childColors, childInitial, timeLabel(t), childPhoto, palette.tagLetters),
                            diameterPx = palette.childPx,
                            labelTextPx = palette.labelPx,
                            pulse = pulse.value,
                        )
                    }
                } else {
                    // Their faces and names (not a plain blue dot that reads as "my location"
                    // and doesn't say whose), set side by side when they stand together.
                    drawChildPins(
                        controller,
                        livePins,
                        diameterPx = palette.childPx,
                        labelTextPx = palette.labelPx,
                        pulse = pulse.value,
                        faded = liveStale,
                    )
                }
            },
        )

        // The day's pin: a tap plays or pauses; taken hold of, it is dragged along the day's path.
        if (historyMode && trail.isNotEmpty() && rangeMs > 0L) {
            PlaybackPinHandle(
                controller,
                trail,
                pinPx = palette.childPx,
                liftPx = density.pinLift(timeLabel(startMs), palette.childPx, palette.labelPx),
                drag = PinDrag(
                    day = span,
                    progress = { progress.value },
                    onTap = playOrPause,
                    tapLabel = if (playback.playing) str(R.string.p_pause) else str(R.string.p_play),
                    onTake = { playback.playing = false },
                    onDrag = scrub,
                ),
            )
        }

        // Until the map's style and tiles are in: a "Loading map…" cover instead of a
        // blank beige screen, and a note when it can't load (offline).
        MapLoadingCover(controller, Modifier.fillMaxSize())
        WaitingForFixCard(
            show = !historyMode && childLocation == null,
            computer = onComputer,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = Spacing.xl),
        )

        val computer = onComputer
        MapTopControls(
            // Live: how to use the map, over where the child is. Today: the child and day, over what they were doing then.
            title = if (historyMode) {
                MapTitle(str(R.string.px_x_comma_x, who, inSentence(day)), onPick = { pickers.date = true }) {
                    if (trail.isEmpty()) {
                        daySummary(travelState.stops.size, dayDistanceKm, day)
                    } else {
                        momentHeadline(travelState.stops, playbackTime(startMs, progress.value, rangeMs))
                    }
                }
            } else {
                MapTitle(str(R.string.px_move_turn_and_zoom)) { whereabouts?.takeUnless { computer }?.let { liveHeadline(it) } ?: who }
            },
            night = night,
            chips = {
                if (historyMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                    ) {
                        // The app's own: back from the day's replay to where they are now.
                        MapChip(str(R.string.p_live), onClick = { leaveDay() }, modifier = Modifier.tourTarget("map.mode"))
                        others.forEach { other ->
                            MapChip(
                                other.name,
                                // Still in the replay, on the same day; at its end that day is just opened.
                                onClick = {
                                    val t = playbackTime(startMs, progress.value, rangeMs)
                                    val now = travelState.date == LocalDate.now() && (rangeMs <= 0L || atDayEnd(progress.value, rangeMs))
                                    MapDayAsk.ask(other.id, if (now) 0L else dayMoment(travelState.date, t))
                                    onSelectChild(other.id)
                                },
                                faceKey = other.key,
                                onClickLabel = str(R.string.py_show_x, other.name),
                            )
                        }
                    }
                }
                DeviceSwitch()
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
                        onAdd = { addFromList = false; draft.showCategorySheet = true },
                        onFit = {
                            if (historyMode) {
                                runCatching { controller.fitBounds(fitPoints) }
                            } else {
                                find()
                            }
                        },
                    ),
                )
            },
            showBack = showBack,
            onBack = onBack,
            placing = if (!historyMode && draft.placing) {
                PlacingBar(
                    area = AreaDraft(
                        points = draft.area.size,
                        onUndo = { draft.removePoint(draft.area.lastIndex) },
                        onFinish = { draft.showAreaSheet = true },
                    ).takeIf { draft.mode != DrawMode.PIN },
                    near = childLocation?.let { it.latitude to it.longitude },
                    onPickAddress = { hit -> draft.dropPin(hit.latitude, hit.longitude) },
                    onCancel = { addFromList = false; draft.cancel() },
                )
            } else {
                null
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // History playback bar (bottom)
        if (historyMode) {
            HistorySheet(
                dateLabel = day,
                // Only once the child is known, so the strip never shows someone else's face.
                faceKey = child?.kidKey,
                childName = who,
                placesCount = travelState.stops.size,
                stops = travelState.stops,
                progress = { onStrip(progress.value, span, strip) },
                playing = playback.playing,
                hasTrail = trail.isNotEmpty() && rangeMs > 0L,
                timeLabel = {
                    if (trail.isEmpty()) str(R.string.p_no_path_this_day)
                    else timeLabel(playbackTime(startMs, progress.value, rangeMs))
                },
                strip = strip,
                speed = playback.speed,
                accent = accent,
                onPlayPause = playOrPause,
                onScrub = { scrub(fromStrip(it, span, strip)) },
                onSpeedChange = { playback.speed = it },
                onPickDate = { pickers.date = true },
                onOpenStops = { showStops = true },
                // The sheet runs down behind the Menu, as the panel under the live map does.
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            // Under the live map: the exact position, "Refresh", "Find" and the way to the day.
            MapLivePanel(
                LivePanel(
                    name = who,
                    at = childLocation?.let { it.latitude to it.longitude },
                    ageMs = locationAgeMs,
                    refreshing = refreshing,
                    onRefresh = {
                        // Said once per ask: a second tap while the phone is still being asked does nothing.
                        if (!refreshing) OkToasts.show(str(R.string.px_asking_where_x_is, who))
                        viewModel.refreshLocation()
                    },
                    onFind = { find() },
                    onToday = { historyMode = true },
                ),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // What to add, then naming the new place or area.
    AddPlaceSheets(
        draft = draft,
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

    // The Places page
    if (showList) {
        PlacesPage(
            geofences = geofences,
            loaded = placesLoaded,
            events = events,
            childName = child?.name,
            faceKey = child?.kidKey,
            onBack = { showList = false },
            onMoment = { at ->
                // The replay of that day, standing at the minute they came or went.
                showList = false
                askedMoment = at
                travelVm.setDate(dayOf(at))
                historyMode = true
            },
            onAdd = { showList = false; addFromList = true; draft.showCategorySheet = true },
            onOpen = { editingGeofence = it },
        )
    }

    // A saved place's page (over the Places page it was opened from)
    val editing = editingGeofence
    if (editing != null) {
        EditPlacePage(
            geofence = editing,
            mapStyle = mapStyle,
            onBack = { editingGeofence = null },
            // Gone at once, back on the page it was opened from; the note there offers Undo.
            onDelete = { viewModel.deleteGeofence(it) },
            onSave = { name, radius, icon, trigger, active ->
                viewModel.updateGeofence(editing, name, radius, icon, trigger, active)
            },
        )
    }

    // The day in stops, a page of its own
    if (showStops && historyMode) {
        DayStopsPage(
            childName = who,
            dateLabel = day,
            placesCount = travelState.stops.size,
            distanceKm = dayDistanceKm,
            stops = travelState.stops,
            trail = trail,
            accent = accent,
            window = DayWindow(travelState.fromMinute, travelState.toMinute, { pickers.from = true }, { pickers.to = true }),
            onBack = { showStops = false },
            onStop = { item ->
                // Back on the map at that stop, with the replay at the moment they got there.
                showStops = false
                runCatching { controller.animateTo(item.stop.latitude, item.stop.longitude, 17.0) }
                toStop(item)
            },
            onSaveAsPlace = { la, ln, address ->
                // The new place's page pinned at this stop (drawn on the live map),
                // named by its address; closing it unsaved comes back to Today.
                showStops = false
                draft.saveStopAsPlace(la, ln, address)
                historyMode = false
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
