package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppFonts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pentagon
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import com.shahaabapps.watchdog.util.OpenFreeMap
import com.shahaabapps.watchdog.util.drawGeoCircle
import com.shahaabapps.watchdog.util.drawGeoPolygon
import com.shahaabapps.watchdog.util.drawGeoPolyline
import com.shahaabapps.watchdog.util.drawGeoRoute
import com.shahaabapps.watchdog.util.drawLiveDot
import com.shahaabapps.watchdog.util.drawMapMarker
import com.shahaabapps.watchdog.util.drawNumberedMarker
import com.shahaabapps.watchdog.util.drawVertex
import com.shahaabapps.watchdog.util.rememberOpenFreeMapController
import com.shahaabapps.core.ui.components.rememberReducedMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import com.shahaabapps.core.model.GeoPoint
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.CupertinoTextField
import kotlinx.coroutines.launch
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.tourTarget
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.watchdog.feature.travel.TravelHistoryViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.SegmentedButton
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

private val DEFAULT_CENTER = 25.2854 to 51.5310 // Doha fallback (lat, lng)

/** A live fix older than this is treated as stale (dot dims, chip shows age). */
private const val STALE_FIX_MS = 5 * 60_000L

private const val DEFAULT_RADIUS_M = 150f

/**
 * Space kept clear at the bottom of the map for the app's sync pill ("Syncing…"),
 * which the shell shows bottom-center; the Places button sits above it.
 */
private val BOTTOM_LANE = 60.dp

/** Past this the "Updated …" pill turns amber and warns the location may be out of date. */
private const val OUTDATED_FIX_MS = 10 * 60_000L

/** "2 min ago" / "just now" from an age in millis. */
private fun agoLabel(ageMs: Long): String {
    val mins = ageMs / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 1440 -> "${mins / 60} h ago"
        else -> "${mins / 1440} d ago"
    }
}
private enum class DrawMode { PIN, AREA }

/** Place types in the + menu: the same list as the place sheet's icons. */
private val PLACE_CATEGORIES = PlaceIcons.names

/** A starting name for a new place of this type ("" for Other, so the parent names it). */
private fun categoryName(key: String): String =
    if (key == "place") "" else PlaceIcons.nameFor(key)

private fun categoryLabel(key: String): String = when (key) {
    "place", "" -> "a place"
    else -> "a ${PlaceIcons.nameFor(key).lowercase()}"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeofenceScreen(
    onBack: () -> Unit,
    showBack: Boolean = true,
    viewModel: GeofenceViewModel = hiltViewModel(),
    mapStyleViewModel: com.shahaabapps.watchdog.util.MapStyleViewModel = hiltViewModel(),
) {
    val mapStyle by mapStyleViewModel.style.collectAsStateWithLifecycle()
    val geofences by viewModel.geofences.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val childLocation by viewModel.childLocation.collectAsStateWithLifecycle()
    val child by viewModel.child.collectAsStateWithLifecycle()

    var mode by remember { mutableStateOf(DrawMode.PIN) }
    // Taps only drop a place after the parent picks a type from +; otherwise
    // tapping / panning just looks around. Cancel in the banner leaves this mode.
    var placing by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    /** The new place's radius while its sheet is open, drawn live on the map. */
    var pendingRadius by remember { mutableStateOf(DEFAULT_RADIUS_M) }
    var area by remember { mutableStateOf<List<Pair<Double, Double>>>(emptyList()) }
    var showCircleSheet by remember { mutableStateOf(false) }
    var showAreaSheet by remember { mutableStateOf(false) }
    var showList by remember { mutableStateOf(false) }
    var editingGeofence by remember { mutableStateOf<Geofence?>(null) }
    var selectedIcon by remember { mutableStateOf("home") }
    var showCategorySheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun removePoint(index: Int) {
        if (index !in area.indices) return
        val removed = area[index]
        area = area.filterIndexed { i, _ -> i != index }
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Point removed",
                actionLabel = "Undo",
                withDismissAction = true,
            )
            if (result == SnackbarResult.ActionPerformed) {
                area = area.toMutableList().apply { add(index.coerceAtMost(size), removed) }
            }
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

    val accent = AppTheme.colors.accent
    val density = LocalDensity.current
    val placePx = with(density) { 36.dp.toPx() }
    val childPx = with(density) { 40.dp.toPx() }
    val labelPx = with(density) { 12.sp.toPx() }
    // Same colours as the child's avatar on every other screen (seeded by kid key).
    val childColors = remember(child?.kidKey, viewModel.childId) {
        com.shahaabapps.core.ui.theme.Brand.avatarColors(child?.kidKey ?: viewModel.childId)
    }
    val childInitial = child?.name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val vertexPx = with(density) { 18.dp.toPx() }
    // Google-style route colours for history playback: blue path, green fill.
    val routeCore = Color(0xFF4285F4)
    val routeCasing = Color(0xFF1967D2)
    val routeGreen = Color(0xFF34A853)
    val routeGreenCasing = Color(0xFF1E8E3E)
    val routeCorePx = with(density) { 4.dp.toPx() }
    val routeCasingPx = with(density) { 6.dp.toPx() }
    val livePulse = liveLocationPulse(animate = !rememberReducedMotion())
    // Painters are stable (vectors are constant); build the lookup map once rather
    // than reallocating it on every recomposition of this screen.
    val painterPairs = PlaceIcons.options.map { (key, vector) -> key to rememberVectorPainter(vector) }
    val iconPainters: Map<String, Painter> = remember(painterPairs.size) { painterPairs.toMap() }
    fun painterFor(key: String): Painter? = iconPainters[key] ?: iconPainters["place"]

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
    TourScene("map.add") { showCategorySheet = it }
    TourScene("map.places") { showList = it }

    val trail = remember(travelState.trail) { travelState.trail.sortedBy { it.timestampMillis } }
    // Contiguous segments, broken where there's a dead-zone gap (no signal/GPS).
    val historySegments = remember(trail) { splitTrailSegments(trail) }
    // Total distance travelled on the day, in km (summed across the trail).
    val dayDistanceKm = remember(trail) {
        var m = 0.0
        for (i in 1 until trail.size) {
            m += com.shahaabapps.core.model.GeoMath.distanceMeters(
                trail[i - 1].latitude, trail[i - 1].longitude,
                trail[i].latitude, trail[i].longitude,
            )
        }
        m / 1000.0
    }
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
    // Drive playback. The run tracks the day's ACTUAL elapsed time (~100x real
    // time at 1x — a 1 h window ≈ 36 s), clamped to a watchable range, so a short
    // errand plays quickly and a long day takes longer. 2x / 4x skim faster.
    LaunchedEffect(playing, speed) {
        if (playing && rangeMs > 0L) {
            val remaining = (1f - progress.value).coerceAtLeast(0f)
            val base1x = (rangeMs / 100f).coerceIn(12_000f, 240_000f)
            val durationMs = (base1x * remaining / speed).toInt().coerceAtLeast(1)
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
            val cLat = trail.sumOf { it.latitude } / trail.size
            val cLng = trail.sumOf { it.longitude } / trail.size
            runCatching { controller.moveTo(cLat, cLng, 16.5) }
        }
    }

    // Chronological numbering for the day's stops (map markers ↔ timeline list).
    val stopNumbers = remember(travelState.stops) {
        travelState.stops.filter { !it.current }
            .sortedBy { it.stop.arrivalMillis }
            .mapIndexed { i, item -> item.stop.id to (i + 1) }
            .toMap()
    }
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
            onMapClick = { lat, lng ->
                if (!historyMode && placing) {
                    when (mode) {
                        DrawMode.PIN -> { pending = lat to lng; pendingRadius = DEFAULT_RADIUS_M; showCircleSheet = true }
                        DrawMode.AREA -> { area = area + (lat to lng) }
                    }
                }
            },
            overlay = {
                // Saved places (faint in history mode, for context).
                val placeAlpha = if (historyMode) 0.5f else 1f
                geofences.forEach { g ->
                    if (g.shape == GeofenceShape.POLYGON && g.points.size >= 3) {
                        drawGeoPolygon(
                            controller,
                            g.points.map { it.latitude to it.longitude },
                            fill = accent.copy(alpha = 0.18f * placeAlpha),
                            stroke = accent.copy(alpha = placeAlpha),
                            strokeWidthPx = 5f,
                        )
                    } else {
                        drawGeoCircle(
                            controller,
                            g.latitude, g.longitude, g.radiusMeters.toDouble(),
                            fill = accent.copy(alpha = 0.15f * placeAlpha),
                            stroke = accent.copy(alpha = placeAlpha),
                            strokeWidthPx = 4f,
                        )
                    }
                    if (!historyMode) {
                        drawMapMarker(controller, g.latitude, g.longitude, accent, placePx, icon = painterFor(g.icon))
                    }
                }

                if (historyMode) {
                    // Playback: split the path at the dot (road ahead blue, travelled
                    // green). Also break the line across dead-zone GAPS (no signal/GPS)
                    // so a tunnel doesn't render as a false straight line — a dashed
                    // grey connector marks each gap instead.
                    val t = startMs + (progress.value * rangeMs).toLong()
                    val cur = positionAt(trail, t)
                    historySegments.forEach { seg ->
                        val travelled = seg.filter { it.timestampMillis <= t }.map { it.latitude to it.longitude }
                        val remaining = seg.filter { it.timestampMillis > t }.map { it.latitude to it.longitude }
                        // If the dot falls inside this segment, stitch it to both halves.
                        val inSeg = cur != null && t in seg.first().timestampMillis..seg.last().timestampMillis
                        val travelledPts = if (inSeg) travelled + cur!! else travelled
                        val remainingPts = if (inSeg) listOf(cur!!) + remaining else remaining
                        drawGeoRoute(controller, remainingPts, core = routeCore, casing = routeCasing, coreWidthPx = routeCorePx, casingWidthPx = routeCasingPx)
                        drawGeoRoute(controller, travelledPts, core = routeGreen, casing = routeGreenCasing, coreWidthPx = routeCorePx, casingWidthPx = routeCasingPx)
                    }
                    // Dashed connectors across the gaps between segments.
                    for (i in 0 until historySegments.size - 1) {
                        val a = historySegments[i].last()
                        val b = historySegments[i + 1].first()
                        val pa = controller.toScreen(a.latitude, a.longitude)
                        val pb = controller.toScreen(b.latitude, b.longitude)
                        if (pa != null && pb != null) {
                            drawLine(
                                color = Color(0xFF9AA0A6),
                                start = pa,
                                end = pb,
                                strokeWidth = routeCorePx * 0.7f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 12f)),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            )
                        }
                    }
                    travelState.stops.forEach { s ->
                        val n = stopNumbers[s.stop.id]
                        if (n != null) {
                            drawNumberedMarker(controller, s.stop.latitude, s.stop.longitude, accent.copy(alpha = 0.95f), placePx * 0.85f, n)
                        }
                    }
                    cur?.let { (la, ln) -> drawLiveDot(controller, la, ln, routeGreen, childPx * 0.5f) }
                } else {
                    // In-progress drawing
                    if (mode == DrawMode.PIN) {
                        pending?.let { (la, ln) ->
                            // The radius being set in the sheet, so the parent sees what it covers.
                            drawGeoCircle(
                                controller, la, ln, pendingRadius.toDouble(),
                                fill = accent.copy(alpha = 0.18f),
                                stroke = accent,
                                strokeWidthPx = 4f,
                            )
                            drawMapMarker(controller, la, ln, accent, placePx, icon = painterFor(selectedIcon))
                        }
                    } else {
                        when {
                            area.size >= 3 -> drawGeoPolygon(controller, area, accent.copy(alpha = 0.22f), accent, 5f)
                            area.size == 2 -> drawGeoPolyline(controller, area, accent, 6f)
                        }
                        area.forEach { (la, ln) -> drawVertex(controller, la, ln, accent, vertexPx) }
                    }

                    // Child's live location — accuracy ring here (static); the
                    // pulsing dot itself is drawn in the pulseOverlay so this
                    // (expensive) layer doesn't repaint every animation frame.
                    childLocation?.let { loc ->
                        if (loc.accuracyMeters > 0f) {
                            drawGeoCircle(
                                controller,
                                loc.latitude, loc.longitude, loc.accuracyMeters.toDouble(),
                                fill = accent.copy(alpha = 0.12f),
                                stroke = accent.copy(alpha = 0.4f),
                                strokeWidthPx = 2f,
                            )
                        }
                    }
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
                            diameterPx = childPx,
                            labelTextPx = labelPx,
                            pulse = if (liveStale) 0f else livePulse,
                            faded = liveStale,
                        )
                    }
                }
            },
        )

        // No location yet: a card over the map (after a moment, so it doesn't
        // flash while the first fix is still loading).
        var waitedForFix by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(1_500); waitedForFix = true }
        androidx.compose.animation.AnimatedVisibility(
            visible = waitedForFix && !historyMode && childLocation == null,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = Spacing.xl),
        ) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp), color = AppTheme.colors.card, shadowElevation = 6.dp) {
                com.shahaabapps.watchdog.ui.AnimatedEmpty(
                    anim = com.shahaabapps.watchdog.ui.Anim.PAW_PIN,
                    title = "Waiting for a location",
                    body = "It appears once your child's phone is online with location on.",
                    size = 110.dp,
                    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                )
            }
        }

        // Top floating controls: a Google-Maps-style back circle + category pills
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(top = Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (showBack) {
                    Surface(shape = CircleShape, color = AppTheme.colors.card, shadowElevation = 4.dp) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Box(Modifier.tourTarget("map.mode")) {
                    ModeToggle(
                        historyMode = historyMode,
                        onLive = { historyMode = false },
                        onHistory = { historyMode = true },
                    )
                }
                Spacer(Modifier.weight(1f))
                com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(if (historyMode) com.shahaabapps.watchdog.feature.guide.FeatureGuides.TODAY else com.shahaabapps.watchdog.feature.guide.FeatureGuides.MAP, onMap = true)
                Spacer(Modifier.width(Spacing.sm))
                // Round + button in both modes; tap to pick what to add.
                Box(Modifier.tourTarget("map.add")) {
                    AddPlaceChip(
                        mode = mode,
                        selectedIcon = selectedIcon,
                        onClick = { showCategorySheet = true },
                    )
                }
            }

            if (historyMode) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md).tourTarget("today.pickers"),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    SelectorPill(Icons.Filled.CalendarMonth, dateLabel(travelState.date), { showDatePicker = true }, Modifier.weight(1f))
                    SelectorPill(Icons.Filled.Schedule, minuteLabel(travelState.fromMinute), { showFromPicker = true }, Modifier.weight(1f))
                    SelectorPill(Icons.Filled.Schedule, minuteLabel(travelState.toMinute), { showToPicker = true }, Modifier.weight(1f))
                }
            } else {
                if (placing) {
                    PlacingBanner(
                        text = if (mode == DrawMode.PIN) {
                            "Tap the map to drop ${categoryLabel(selectedIcon)}"
                        } else {
                            "Tap points to outline an area (3 or more)"
                        },
                        showSearch = mode == DrawMode.PIN,
                        near = childLocation?.let { it.latitude to it.longitude },
                        onPick = { hit ->
                            pending = hit.latitude to hit.longitude
                            pendingRadius = DEFAULT_RADIUS_M
                            showCircleSheet = true
                        },
                        onCancel = {
                            placing = false
                            pending = null
                            area = emptyList()
                            mode = DrawMode.PIN
                        },
                    )
                }
                if (locationAgeMs != null) {
                    // An old fix is called out (amber) so it isn't mistaken for where they are now.
                    Box(Modifier.tourTarget("map.fresh")) {
                        if (locationAgeMs > OUTDATED_FIX_MS) {
                            HintPill(
                                text = "Updated ${agoLabel(locationAgeMs)} · may be out of date",
                                color = AppTheme.colors.warn,
                            )
                        } else {
                            HintPill(text = "Updated ${agoLabel(locationAgeMs)}")
                        }
                    }
                }
            }
        }

        // Center the camera on a new place above its sheet, so the radius circle stays in view.
        LaunchedEffect(pending, showCircleSheet) {
            val p = pending
            if (showCircleSheet && p != null) {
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
                    else timeLabel(startMs + (progress.value * rangeMs).toLong())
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
                    pending = la to ln
                    pendingRadius = DEFAULT_RADIUS_M
                    selectedIcon = "home"
                    mode = DrawMode.PIN
                    placing = true
                    historyMode = false
                    showCircleSheet = true
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (mode == DrawMode.AREA && area.isNotEmpty()) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                color = AppTheme.colors.card,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = Spacing.md, end = Spacing.md, bottom = BOTTOM_LANE)
                    .fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    modifier = Modifier.padding(Spacing.sm),
                ) {
                    Text(
                        "${area.size} point${if (area.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(start = Spacing.sm),
                    )
                    IconButton(onClick = { removePoint(area.lastIndex) }) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo last point")
                    }
                    IconButton(onClick = { area = emptyList() }) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear all")
                    }
                    ExtendedFloatingActionButton(
                        onClick = { showAreaSheet = true },
                        icon = { Icon(Icons.Filled.Check, contentDescription = null) },
                        text = { Text("Save area") },
                        expanded = area.size >= 3,
                    )
                }
            }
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

    // "What do you want to add?" sheet (compact picker on the map)
    if (showCategorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showCategorySheet = false }, sheetState = sheetState) {
            TourLayer()
            CategorySheet(
                mode = mode,
                selectedIcon = selectedIcon,
                onPickCategory = { key ->
                    mode = DrawMode.PIN; area = emptyList(); selectedIcon = key
                    placing = true
                    historyMode = false // switch to Live so the map is tappable to place
                    showCategorySheet = false
                },
                onPickArea = {
                    mode = DrawMode.AREA; pending = null
                    placing = true
                    historyMode = false
                    showCategorySheet = false
                },
            )
        }
    }

    // Circle naming sheet
    val center = pending
    if (showCircleSheet && center != null) {
        // Opens half-height over a light scrim, so the place and its radius circle
        // stay visible while the slider moves; drag up for the rest.
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { showCircleSheet = false; pending = null },
            sheetState = sheetState,
            scrimColor = Color.Black.copy(alpha = 0.12f),
        ) {
            CircleEditor(
                initialIcon = selectedIcon,
                initialName = categoryName(selectedIcon),
                childName = child?.name,
                radius = pendingRadius,
                onRadiusChange = { pendingRadius = it },
                onSave = { name, radius, trigger, icon, active ->
                    viewModel.saveGeofence(name, center.first, center.second, radius, trigger, icon, active)
                    showCircleSheet = false; pending = null; placing = false
                },
            )
        }
    }

    // Area naming sheet
    if (showAreaSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showAreaSheet = false }, sheetState = sheetState) {
            AreaEditor(
                childName = child?.name,
                onSave = { name, trigger, icon, active ->
                    viewModel.saveArea(name, area.map { GeoPoint(it.first, it.second) }, trigger, icon, active)
                    showAreaSheet = false; area = emptyList(); placing = false; mode = DrawMode.PIN
                },
            )
        }
    }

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
        val dpState = rememberDatePickerState(
            initialSelectedDateMillis = travelState.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let {
                        travelVm.setDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = dpState) }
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

/** Compact chip showing the current add-selection; tap to open the full picker. */
@Composable
private fun ModeToggle(historyMode: Boolean, onLive: () -> Unit, onHistory: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ModeSegment("Live", !historyMode, onLive)
            ModeSegment("Today", historyMode, onHistory)
        }
    }
}

@Composable
private fun ModeSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(if (selected) AppTheme.colors.accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) Color.White else AppTheme.colors.secondaryLabel,
        )
    }
}

@Composable
private fun AddPlaceChip(mode: DrawMode, selectedIcon: String, onClick: () -> Unit) {
    // Round white button with a + (prototype "Add a place"); the category
    // sheet that opens on tap keeps the current pin/area choice.
    Surface(
        shape = CircleShape,
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        shadowElevation = 3.dp,
        modifier = Modifier.size(48.dp).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.Add,
                contentDescription = if (mode == DrawMode.AREA) "Draw area" else "Add a place",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySheet(
    mode: DrawMode,
    selectedIcon: String,
    onPickCategory: (String) -> Unit,
    onPickArea: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text("What do you want to add?", style = MaterialTheme.typography.headlineMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.tourTarget("add.categories"),
        ) {
            Box(Modifier.tourTarget("add.area")) {
                CategoryPill(
                    label = "Draw area",
                    icon = Icons.Filled.Pentagon,
                    selected = mode == DrawMode.AREA,
                    onClick = onPickArea,
                )
            }
            PLACE_CATEGORIES.forEach { (key, label) ->
                CategoryPill(
                    label = label,
                    icon = PlaceIcons.forKey(key),
                    selected = mode == DrawMode.PIN && selectedIcon == key,
                    onClick = { onPickCategory(key) },
                )
            }
        }
    }
}

@Composable
private fun CategoryPill(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        color = if (selected) AppTheme.colors.accent else AppTheme.colors.card,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Color.White else AppTheme.colors.accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
private fun HintPill(text: String, color: Color = Color.Black.copy(alpha = 0.55f)) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        color = color,
        modifier = Modifier.padding(horizontal = Spacing.lg),
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = 6.dp),
        )
    }
}

/**
 * Shown only while adding a place: what to tap, an address search as another way
 * to pick the spot, and Cancel to go back to just looking at the map.
 */
@Composable
private fun PlacingBanner(
    text: String,
    showSearch: Boolean,
    near: Pair<Double, Double>?,
    onPick: (AddressHit) -> Unit,
    onCancel: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AddressHit>?>(null) }
    var searching by remember { mutableStateOf(false) }
    fun search() {
        if (query.isBlank()) return
        searching = true
        scope.launch {
            results = searchAddress(context, query, near)
            searching = false
        }
    }
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        color = AppTheme.colors.card,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
    ) {
        Column(modifier = Modifier.padding(start = Spacing.md, end = 4.dp, top = 4.dp, bottom = Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
            if (showSearch) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = Spacing.sm)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; results = null },
                        singleLine = true,
                        label = { Text("Or search an address") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { search() }),
                        trailingIcon = {
                            IconButton(onClick = { search() }, enabled = query.isNotBlank() && !searching) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Search")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val found = results
                when {
                    searching -> Text(
                        "Searching…",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                    found != null && found.isEmpty() -> Text(
                        "No matches. Try a street and city, or tap the map instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.sm, end = Spacing.sm),
                    )
                    found != null -> Column(modifier = Modifier.padding(top = 4.dp, end = Spacing.sm)) {
                        found.forEach { hit ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { results = null; onPick(hit) },
                            ) {
                                Icon(
                                    Icons.Filled.Place,
                                    contentDescription = null,
                                    tint = AppTheme.colors.accent,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    hit.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = Spacing.sm),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Moves the camera so [lat]/[lng] sits in the upper part of the screen, above a
 * half-height sheet, keeping the zoom.
 */
private fun showAboveSheet(controller: com.shahaabapps.watchdog.util.OpenFreeMapController, lat: Double, lng: Double) {
    val map = controller.map ?: return
    val point = controller.toScreen(lat, lng) ?: return
    // The camera target projects to the middle of the map view, giving its size.
    val target0 = map.cameraPosition.target ?: return
    val mid = controller.toScreen(target0.latitude, target0.longitude) ?: return
    val height = mid.y * 2f
    if (height <= 0f) return
    // Shift the camera so the point lands a quarter of the way down, horizontally centered.
    val target = map.projection.fromScreenLocation(
        android.graphics.PointF(point.x, mid.y + (point.y - height * 0.25f)),
    )
    map.animateCamera(
        org.maplibre.android.camera.CameraUpdateFactory.newLatLng(target),
        500,
    )
}

private fun triggerFor(enter: Boolean, exit: Boolean): GeofenceTrigger = when {
    enter && exit -> GeofenceTrigger.ENTER_EXIT
    exit -> GeofenceTrigger.EXIT
    else -> GeofenceTrigger.ENTER
}

@Composable
private fun AlertToggles(
    enter: Boolean,
    exit: Boolean,
    onEnter: (Boolean) -> Unit,
    onExit: (Boolean) -> Unit,
    childName: String?,
) {
    val who = childName?.ifBlank { null }
    Text("Alerts", style = MaterialTheme.typography.titleMedium)
    CupertinoCard {
        Column {
            AlertToggleRow(
                title = if (who != null) "Tell me when $who arrives" else "Tell me when they arrive",
                checked = enter,
                onChange = onEnter,
                showDivider = true,
            )
            AlertToggleRow(
                title = if (who != null) "Tell me when $who leaves" else "Tell me when they leave",
                checked = exit,
                onChange = onExit,
                showDivider = false,
            )
        }
    }
}

/** A whole-row switch: the row toggles, and is read out as one switch with its state. */
@Composable
private fun AlertToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, showDivider: Boolean) {
    CupertinoListRow(
        title = title,
        showDivider = showDivider,
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        trailing = {
            CupertinoSwitch(
                checked = checked,
                onCheckedChange = onChange,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
    )
}

/** A labelled name field ("Name" above the box). */
@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Name", style = MaterialTheme.typography.titleMedium)
        CupertinoTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            modifier = Modifier.semantics { contentDescription = "Name" },
        )
    }
}

@Composable
private fun RadiusSlider(radius: Float, onChange: (Float) -> Unit) {
    Text("Size: ${radius.toInt()} m around the pin", style = MaterialTheme.typography.bodyMedium)
    Slider(
        value = radius,
        onValueChange = onChange,
        valueRange = 50f..1000f,
        modifier = Modifier.semantics { stateDescription = "${radius.toInt()} metres" },
    )
}

@Composable
private fun CircleEditor(
    initialIcon: String = "place",
    initialName: String = "",
    childName: String?,
    radius: Float,
    onRadiusChange: (Float) -> Unit,
    onSave: (name: String, radius: Float, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var icon by remember { mutableStateOf(initialIcon) }
    var notifyEnter by remember { mutableStateOf(true) }
    var notifyExit by remember { mutableStateOf(true) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        // Save sits by the title so it's reachable while the sheet is half-height.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("New place", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            TextButton(
                onClick = { onSave(name, radius, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        }
        NameField(value = name, onValueChange = { name = it }, placeholder = "e.g. School")
        // Radius first: it's what the parent watches on the map above the sheet.
        RadiusSlider(radius = radius, onChange = onRadiusChange)
        Text("Type", style = MaterialTheme.typography.titleMedium)
        IconPicker(selected = icon, onSelect = { icon = it })
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = "Save place",
            onClick = { onSave(name, radius, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
        )
    }
}

@Composable
private fun AreaEditor(
    childName: String?,
    onSave: (name: String, trigger: GeofenceTrigger, icon: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("place") }
    var notifyEnter by remember { mutableStateOf(true) }
    var notifyExit by remember { mutableStateOf(true) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text("New area", style = MaterialTheme.typography.headlineMedium)
        NameField(value = name, onValueChange = { name = it }, placeholder = "e.g. Neighbourhood")
        Text("Type", style = MaterialTheme.typography.titleMedium)
        IconPicker(selected = icon, onSelect = { icon = it })
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = "Save area",
            onClick = { onSave(name, triggerFor(notifyEnter, notifyExit), icon, notifyEnter || notifyExit) },
        )
    }
}

@Composable
private fun EditGeofenceEditor(
    geofence: Geofence,
    childName: String?,
    onSave: (name: String, radius: Float, icon: String, trigger: GeofenceTrigger, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(geofence.name) }
    var radius by remember { mutableStateOf(geofence.radiusMeters) }
    var icon by remember { mutableStateOf(geofence.icon) }
    var notifyEnter by remember {
        mutableStateOf(geofence.active && geofence.trigger != GeofenceTrigger.EXIT)
    }
    var notifyExit by remember {
        mutableStateOf(geofence.active && geofence.trigger != GeofenceTrigger.ENTER)
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text("Edit place", style = MaterialTheme.typography.headlineMedium)
        NameField(value = name, onValueChange = { name = it }, placeholder = "e.g. School")
        Text("Type", style = MaterialTheme.typography.titleMedium)
        IconPicker(selected = icon, onSelect = { icon = it })
        if (geofence.shape == GeofenceShape.CIRCLE) {
            RadiusSlider(radius = radius, onChange = { radius = it })
        } else {
            Text(
                "This is a drawn area — its shape can't be changed here. Delete and redraw to change the shape.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        AlertToggles(notifyEnter, notifyExit, { notifyEnter = it }, { notifyExit = it }, childName)
        CupertinoPrimaryButton(
            text = "Save changes",
            onClick = {
                onSave(name, radius, icon, triggerFor(notifyEnter, notifyExit), notifyEnter || notifyExit)
            },
        )
    }
}

@Composable
private fun IconPicker(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // The same types, names and order as the + menu.
        PlaceIcons.options.forEach { (key, vector) ->
            val isSelected = key == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(key) })
                    .padding(vertical = 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) AppTheme.colors.accent.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .then(
                            if (isSelected) Modifier.border(
                                1.5.dp,
                                AppTheme.colors.accent,
                                androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            ) else Modifier,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        vector,
                        contentDescription = null,
                        tint = if (isSelected) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    PlaceIcons.nameFor(key),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                    maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun PlacesList(
    geofences: List<Geofence>,
    events: List<GeofenceEvent>,
    onDelete: (String) -> Unit,
    onEdit: (Geofence) -> Unit,
    onFocus: (Geofence) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<Geofence?>(null) }
    pendingDelete?.let { target ->
        ConfirmDialog(
            title = "Delete \"${target.name}\"?",
            message = "This place and its alerts will be removed for this child.",
            confirmText = "Delete",
            onConfirm = { onDelete(target.id); pendingDelete = null },
            onDismiss = { pendingDelete = null },
        )
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl)) {
        Text("Places & areas", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = Spacing.sm))
        if (geofences.isEmpty()) {
            Text(
                "None yet. Tap + at the top of the map to add one.",
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.tourTarget("places.list"),
            )
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 220.dp).tourTarget("places.list"),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(geofences, key = { it.id }) { g ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onFocus(g) }.padding(vertical = 4.dp),
                    ) {
                        Icon(
                            PlaceIcons.forKey(g.icon),
                            contentDescription = null,
                            tint = AppTheme.colors.accent,
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(g.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (g.shape == GeofenceShape.POLYGON) "Area · ${g.points.size} points"
                                else "${g.radiusMeters.toInt()} m radius",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = AppTheme.colors.secondaryLabel)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit") },
                                    onClick = { menuOpen = false; onEdit(g) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Edit, contentDescription = null, tint = AppTheme.colors.accent)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = AppTheme.colors.destructive) },
                                    onClick = { menuOpen = false; pendingDelete = g },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Delete, contentDescription = null, tint = AppTheme.colors.destructive)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (events.isNotEmpty()) {
            Text(
                "Recent activity",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.sm).tourTarget("places.recent"),
            )
            val names = geofences.associate { it.id to it.name }
            LazyColumn(
                modifier = Modifier.heightIn(max = 180.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(events, key = { it.id }) { e ->
                    val entered = e.transition == GeofenceTransition.ENTER
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (entered) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = if (entered) AppTheme.colors.success else AppTheme.colors.warn,
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(
                                "${if (entered) "Arrived at" else "Left"} ${names[e.geofenceId] ?: e.geofenceName.ifBlank { "a place" }}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                relativeTime(e.timestampMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A repeating 0→1 pulse for the live-location dot; 0 (static) when reduced motion. */
@Composable
private fun liveLocationPulse(animate: Boolean): Float {
    if (!animate) return 0f
    val transition = rememberInfiniteTransition(label = "livePulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
    return pulse
}

/**
 * One bottom sheet (prototype Map): drag handle, a "Today · N places · km"
 * header, an inline playback scrubber (dark circular play + thin progress bar +
 * time) and the day's stop timeline, always visible.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(
    dateLabel: String,
    placesCount: Int,
    distanceKm: Double,
    stops: List<com.shahaabapps.watchdog.feature.travel.TravelStopItem>,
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
    onSaveAsPlace: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Collapsed by default so the sheet stays small; tap the header to expand
    // the stop timeline.
    var expanded by rememberSaveable { mutableStateOf(false) }
    val digest = remember(stops) { dayDigest(stops) }
    // Chronological numbering (matches the numbered map markers).
    val numbers = remember(stops) {
        stops.filter { !it.current }
            .sortedBy { it.stop.arrivalMillis }
            .mapIndexed { i, item -> item.stop.id to (i + 1) }
            .toMap()
    }
    // Where each stop falls along the timeline (for ticks + snap / step).
    val stopFractions = remember(stops, startMs, rangeMs) {
        if (rangeMs <= 0L) emptyList()
        else stops.filter { !it.current }
            .map { ((it.stop.arrivalMillis - startMs).toFloat() / rangeMs).coerceIn(0f, 1f) }
            .sorted()
    }
    val chevronRotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "sheetChevron",
    )
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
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
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .clickable(onClickLabel = if (expanded) "Hide stops" else "Show stops") { expanded = !expanded }
                    .heightIn(min = 48.dp)
                    .padding(top = Spacing.sm),
            ) {
                Text(
                    if (placesCount == 0 && distanceKm < 0.05) {
                        "No trips ${if (dateLabel == "Today") "yet today" else "this day"}"
                    } else {
                        "$placesCount place${if (placesCount == 1) "" else "s"} · ${"%.1f".format(distanceKm)} km"
                    },
                    fontFamily = AppFonts.display,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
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
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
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
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = Color.White.copy(alpha = if (hasTrail) 1f else 0.4f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                        .background(AppTheme.colors.separator)
                        .then(
                            if (hasTrail) {
                                Modifier
                                    .androidx_pointerTap { onScrub(it) }
                                    .androidx_pointerDrag { onScrub(it) }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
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
                    val canStep = stopFractions.isNotEmpty()
                    StepButton(Icons.Filled.SkipPrevious, "Previous stop", enabled = canStep) {
                        val cur = progress.value
                        onScrub(stopFractions.lastOrNull { it < cur - 0.001f } ?: 0f)
                    }
                    // A 48dp segmented control, so the unselected speeds don't look disabled.
                    val speeds = listOf(1f, 2f, 4f)
                    androidx.compose.material3.SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.weight(1f).padding(horizontal = Spacing.sm),
                    ) {
                        speeds.forEachIndexed { i, s ->
                            SegmentedButton(
                                selected = speed == s,
                                onClick = { onSpeedChange(s) },
                                shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, speeds.size),
                                icon = {},
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Speed ${s.toInt()} times" },
                            ) {
                                Text("${s.toInt()}×", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    StepButton(Icons.Filled.SkipNext, "Next stop", enabled = canStep) {
                        val cur = progress.value
                        onScrub(stopFractions.firstOrNull { it > cur + 0.001f } ?: 1f)
                    }
                }
                // Nearest place at the current playback moment (scrub tooltip).
                val tMs = startMs + (progress.value * rangeMs).toLong()
                val near = stops.firstOrNull {
                    !it.current && tMs in it.stop.arrivalMillis..it.stop.departureMillis
                }?.placeName ?: stops.filter { !it.current && it.placeName != null }
                    .minByOrNull { kotlin.math.abs(it.stop.arrivalMillis - tMs) }
                    ?.takeIf { kotlin.math.abs(it.stop.arrivalMillis - tMs) < 10 * 60_000L }
                    ?.placeName
                if (near != null) {
                    Text(
                        "near $near",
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
                        "No stops recorded for this window. Pick another day or widen the time range.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(vertical = Spacing.sm),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.sm),
                    ) {
                        itemsIndexed(stops, key = { _, it -> it.stop.id }) { i, item ->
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
                                    { onSaveAsPlace(item.stop.latitude, item.stop.longitude) }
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
private fun Modifier.androidx_pointerTap(onFraction: (Float) -> Unit): Modifier =
    pointerInput(Unit) {
        detectTapGestures { offset ->
            onFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
        }
    }

/** Drag horizontally on a bar → fraction of its width. */
private fun Modifier.androidx_pointerDrag(onFraction: (Float) -> Unit): Modifier =
    pointerInput(Unit) {
        detectHorizontalDragGestures { change, _ ->
            onFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
        }
    }

@Composable
private fun TimelineRow(
    item: com.shahaabapps.watchdog.feature.travel.TravelStopItem,
    accent: Color,
    isLast: Boolean,
    leg: String?,
    number: Int?,
    onSaveAsPlace: (() -> Unit)?,
    onClick: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        // Filled dot joined by a rail (prototype timeline). The current place
        // gets a ringed dot.
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 4.dp)) {
            if (item.current) {
                Box(
                    modifier = Modifier.size(16.dp).clip(CircleShape).background(accent.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(accent))
                }
            } else if (number != null) {
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$number", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(accent))
            }
            if (!isLast) {
                Box(modifier = Modifier.width(2.dp).heightIn(min = 34.dp).background(AppTheme.colors.separator))
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md, bottom = Spacing.md)) {
            Text(
                item.placeName ?: item.address ?: if (item.current) "Current location" else "Stop",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (item.current) {
                    "Here now"
                } else {
                    "${timeLabel(item.stop.arrivalMillis)} – ${timeLabel(item.stop.departureMillis)} · ${durationShort(item.stop.durationMinutes)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (item.current) accent else AppTheme.colors.secondaryLabel,
                fontWeight = if (item.current) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (onSaveAsPlace != null) {
                Text(
                    "+ Save as place",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp).clickable(onClick = onSaveAsPlace),
                )
            }
            // Faint travel leg to the next (older) stop.
            if (leg != null) {
                Text(
                    leg,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppTheme.colors.secondaryLabel.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** "12 min · 3.1 km" travel between an older stop and the newer one above it. */
private fun legLabel(
    newer: com.shahaabapps.core.model.TravelStop,
    older: com.shahaabapps.core.model.TravelStop,
): String {
    val meters = com.shahaabapps.core.model.GeoMath.distanceMeters(
        older.latitude, older.longitude, newer.latitude, newer.longitude,
    )
    val gapMin = ((newer.arrivalMillis - older.departureMillis) / 60_000L).coerceAtLeast(0)
    val dist = if (meters >= 1000) "%.1f km".format(meters / 1000.0) else "${meters.toInt()} m"
    return "↕ ${durationShort(gapMin)} · $dist"
}

/** "Home 7:50 → Office 16:05" endpoints of the day (null when no recorded stops). */
private fun dayDigest(stops: List<com.shahaabapps.watchdog.feature.travel.TravelStopItem>): String? {
    val recorded = stops.filter { !it.current }
    if (recorded.isEmpty()) return null
    val chrono = recorded.sortedBy { it.stop.arrivalMillis }
    val first = chrono.first()
    val last = chrono.last()
    fun name(it: com.shahaabapps.watchdog.feature.travel.TravelStopItem) = it.placeName ?: it.address ?: "a stop"
    return if (chrono.size == 1) {
        "${name(first)} · ${timeLabel(first.stop.arrivalMillis)}"
    } else {
        "${name(first)} ${timeLabel(first.stop.arrivalMillis)} → ${name(last)} ${timeLabel(last.stop.arrivalMillis)}"
    }
}

private fun durationShort(minutes: Long): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

private fun relativeTime(millis: Long): String {
    if (millis <= 0) return ""
    val diff = System.currentTimeMillis() - millis
    val mins = diff / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 1440 -> "${mins / 60} h ago"
        else -> "${mins / 1440} d ago"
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

@Composable
private fun MapRoundButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Surface(shape = CircleShape, color = AppTheme.colors.card, shadowElevation = 4.dp) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = contentDescription, tint = AppTheme.colors.accent)
        }
    }
}

@Composable
private fun SelectorPill(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = AppTheme.colors.card,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeRangePickerDialog(initialMinutes: Int, onDismiss: () -> Unit, onConfirm: (minutes: Int) -> Unit) {
    val tpState = rememberTimePickerState(initialHour = initialMinutes / 60, initialMinute = initialMinutes % 60, is24Hour = false)
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = "Pick a time",
        confirmText = "OK",
        onConfirm = { onConfirm(tpState.hour * 60 + tpState.minute) },
        dismissText = "Cancel",
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            TimePicker(state = tpState)
        }
    }
}

/** Interpolated position along the trail at playback time [t]. */
/** A gap longer than this between consecutive fixes breaks the drawn path. */
private const val TRAIL_GAP_MS = 5 * 60_000L

/** Splits a trail into contiguous segments, breaking at dead-zone time gaps. */
private fun splitTrailSegments(trail: List<TrailPoint>): List<List<TrailPoint>> {
    if (trail.isEmpty()) return emptyList()
    val segments = mutableListOf<MutableList<TrailPoint>>()
    var current = mutableListOf(trail.first())
    for (i in 1 until trail.size) {
        if (trail[i].timestampMillis - trail[i - 1].timestampMillis > TRAIL_GAP_MS) {
            segments.add(current)
            current = mutableListOf(trail[i])
        } else {
            current.add(trail[i])
        }
    }
    segments.add(current)
    return segments
}

private fun positionAt(trail: List<TrailPoint>, t: Long): Pair<Double, Double>? {
    if (trail.isEmpty()) return null
    if (t <= trail.first().timestampMillis) return trail.first().latitude to trail.first().longitude
    if (t >= trail.last().timestampMillis) return trail.last().latitude to trail.last().longitude
    for (i in 0 until trail.size - 1) {
        val a = trail[i]
        val b = trail[i + 1]
        if (t in a.timestampMillis..b.timestampMillis) {
            val span = (b.timestampMillis - a.timestampMillis).coerceAtLeast(1L)
            val f = (t - a.timestampMillis).toDouble() / span
            return (a.latitude + (b.latitude - a.latitude) * f) to (a.longitude + (b.longitude - a.longitude) * f)
        }
    }
    return trail.last().latitude to trail.last().longitude
}

private val playbackTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val playbackDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

private fun timeLabel(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime().format(playbackTimeFormatter)

private fun minuteLabel(min: Int): String {
    val h = min / 60
    val m = min % 60
    val ampm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

private fun dateLabel(date: LocalDate): String =
    if (date == LocalDate.now()) "Today" else date.format(playbackDateFormatter)
