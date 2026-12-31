package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.util.CoordinatesPill
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.OpenFreeMapController
import kotlinx.coroutines.delay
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
    /** The day's replay is open: it frames the day instead. */
    historyMode: Boolean,
) {
    // A saved place is only somewhere to look until the child's fix arrives. It used
    // to count as the opening view: when the places answered first, the map stayed on
    // the first place (Home) with the child, at School, off screen.
    var centeredOnChild by remember { mutableStateOf(false) }
    var centeredOnPlace by remember { mutableStateOf(false) }
    val ready = mapReady(controller)
    LaunchedEffect(childLocation, geofences, historyMode, ready) {
        if (centeredOnChild || historyMode || !ready) return@LaunchedEffect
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

/** Opening the day's replay, or another day in it, shows that whole day once; after that the map stays where it is put. */
@Composable
internal fun FrameDayWhenOpened(
    controller: OpenFreeMapController,
    historyMode: Boolean,
    date: LocalDate,
    points: List<Pair<Double, Double>>,
) {
    var framed by remember { mutableStateOf<LocalDate?>(null) }
    val still = rememberReducedMotion()
    val ready = mapReady(controller)
    LaunchedEffect(historyMode, date, points.isEmpty(), ready) {
        if (!historyMode) framed = null
        val due = historyMode && framed != date && points.isNotEmpty()
        if (due && ready) {
            framed = date
            runCatching { controller.fitBounds(points, durationMs = if (still) 1 else FRAME_MS) }
        }
    }
}

private const val FRAME_MS = 700

/** Whether the map is there to be moved; what reads this is told when it comes. */
@Composable
private fun mapReady(controller: OpenFreeMapController): Boolean {
    val ready by remember(controller) { derivedStateOf { controller.tick.intValue >= 0 && controller.hasMap() } }
    return ready
}

/**
 * Whether the child is on the move right now (see [isMoving]), from what their phone has really
 * reported: the end of today's path ([trail]) and the positions that arrived while this map was
 * open. Looked at again every few seconds, since a child who stops may send nothing new.
 */
@Composable
internal fun rememberMoving(childId: String, location: ChildLocation?, trail: List<TrailPoint>): Boolean {
    val seen = remember(childId) { mutableStateListOf<TrailPoint>() }
    LaunchedEffect(childId, location) {
        if (location != null && location.timestampMillis > 0L && seen.lastOrNull()?.timestampMillis != location.timestampMillis) {
            seen += TrailPoint(location.latitude, location.longitude, location.timestampMillis)
            if (seen.size > SEEN_FIXES) seen.removeAt(0)
        }
    }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(MOVING_CHECK_MS)
            value = System.currentTimeMillis()
        }
    }
    return isMoving(trail.takeLast(RECENT_TRAIL) + seen, now, location?.accuracyMeters ?: 0f)
}

/** How many of the positions seen on this map, and of the path's last points, say whether they are moving. */
private const val SEEN_FIXES = 8
private const val RECENT_TRAIL = 40
private const val MOVING_CHECK_MS = 20_000L

/** The Today replay's clock: [progress] runs 0..1 across the day's trail. */
@Stable
internal class DayPlayback(val progress: Animatable<Float, AnimationVector1D>) {
    var playing by mutableStateOf(false)
    var speed by mutableFloatStateOf(1f)

    /** Play or Pause; at the day's end Play starts the day again from its beginning. */
    suspend fun toggle(rangeMs: Long) {
        if (!playing && atDayEnd(progress.value, rangeMs)) progress.snapTo(0f)
        playing = !playing
    }

    /** Goes to [at] (0..1) and stands there; the pin runs along the path to it, unless it is to stay [still]. */
    suspend fun goTo(at: Float, still: Boolean) {
        playing = false
        if (still) progress.snapTo(at) else progress.animateTo(at, tween(GO_MS, easing = FastOutSlowInEasing))
    }
}

/** How long the pin takes to a stop that was tapped. */
private const val GO_MS = 500

/**
 * "Replay" on a child's page, and "Replay the day" in Find anything: the next Map of that
 * child should open on Today, ready to play, not on the live map. Asked just before the Map
 * is opened, and taken once by it.
 */
internal object MapDayAsk {
    @Volatile
    private var asked: String? = null

    /** The moment the replay should stand at (a place row's own time); 0 when only today was asked for. */
    @Volatile
    private var moment: Long = 0L

    /** Asks for the day of [childId]; with [atMillis], for the day of that moment, standing at it. */
    fun ask(childId: String, atMillis: Long = 0L) {
        asked = childId
        moment = atMillis
    }

    /** Whether the day was asked for [childId]; either way nothing stays asked. */
    fun take(childId: String): Boolean {
        val child = asked
        asked = null
        return child != null && child == childId
    }

    /**
     * The moment asked for with the day, or null when only today was. Taken once, by the Map that [take] said
     * yes to: its day is the one to show, and the replay stands at that minute.
     */
    fun takeMoment(): Long? {
        val at = moment
        moment = 0L
        return at.takeIf { it > 0L }
    }
}

/**
 * "Places" on Rules, and "Places" in Find anything: the next Map of that child should open on
 * the list of saved places. Asked just before the Map is opened, and taken once by it.
 */
internal object MapPlacesAsk {
    @Volatile
    private var asked: String? = null

    fun ask(childId: String) {
        asked = childId
    }

    /** Whether the places were asked for [childId]; either way nothing stays asked. */
    fun take(childId: String): Boolean {
        val child = asked
        asked = null
        return child != null && child == childId
    }
}

/**
 * Playback for the Map tab's Today view. It opens standing at the day's end (today: where they are
 * now) and goes back there when another day is picked or Today is left. A new position coming in
 * while the day is open leaves it where it stands.
 */
@Composable
internal fun rememberDayPlayback(historyMode: Boolean, date: LocalDate, hasTrail: Boolean, rangeMs: Long): DayPlayback {
    val playback = remember { DayPlayback(Animatable(1f)) }
    LaunchedEffect(historyMode, date, hasTrail) {
        playback.playing = false
        runCatching { playback.progress.snapTo(1f) }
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
    /** "Which day?": the last few days at a tap. */
    var date by mutableStateOf(false)

    /** The calendar, for a day further back. */
    var calendar by mutableStateOf(false)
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
        DaySheet(
            date = date,
            onPick = { onPickDate(it); pickers.date = false },
            onAnother = { pickers.date = false; pickers.calendar = true },
            onDismiss = { pickers.date = false },
        )
    }
    if (pickers.calendar) {
        DayPickerDialog(
            date = date,
            onPick = { onPickDate(it) },
            onDismiss = { pickers.calendar = false },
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

/** "Places": the page of saved places and the latest arrivals and departures. */
@Composable
internal fun PlacesPage(
    geofences: List<Geofence>,
    events: List<GeofenceEvent>,
    /** The child shown: their name and face lead each arrival. */
    childName: String?,
    faceKey: String?,
    onBack: () -> Unit,
    /** A place was tapped: its own page. */
    onOpen: (Geofence) -> Unit,
    /** An arrival or departure was tapped: the map at that moment of its day. */
    onMoment: (Long) -> Unit,
    /** "Add a place": the same sheet the map's Add opens. */
    onAdd: () -> Unit,
    loaded: Boolean = true,
) {
    MapPage(str(R.string.p_places), onBack) {
        val leave = LocalLeavePage.current
        PlacesList(
            geofences = geofences,
            events = events,
            childName = childName,
            faceKey = faceKey,
            onOpen = onOpen,
            onMoment = { at -> leave({}, { onMoment(at) }) },
            onAdd = { leave({}, onAdd) },
            loaded = loaded,
        )
    }
}

/** The page of a saved place, headed by its name: still map, name, size, icon and alerts. */
@Composable
internal fun EditPlacePage(
    geofence: Geofence,
    mapStyle: MapStyle,
    onBack: () -> Unit,
    /** "Delete" was tapped: the place goes at once, a note offers Undo, and the page closes ([onBack]). */
    onDelete: (Geofence) -> Unit,
    /** "Save": kept at once, then the page closes. */
    onSave: (name: String, radius: Float, icon: String, trigger: GeofenceTrigger, active: Boolean) -> Unit,
) {
    MapPage(geofence.name.ifBlank { str(R.string.p_new_place) }, onBack) {
        val leave = LocalLeavePage.current
        EditGeofenceEditor(
            geofence = geofence,
            mapStyle = mapStyle,
            onDelete = { leave({ onDelete(geofence) }, onBack) },
            onSave = { name, radius, icon, trigger, active -> leave({ onSave(name, radius, icon, trigger, active) }, onBack) },
        )
    }
}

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

/** What the panel under the live map shows and does. */
internal class LivePanel(
    val name: String,
    /** The last position, or null while none has arrived: the numbers and "Find" are then left out. */
    val at: Pair<Double, Double>?,
    /** How old that position is; null when unknown. */
    val ageMs: Long?,
    /** The phone was just asked for a new position. */
    val refreshing: Boolean,
    val onRefresh: () -> Unit,
    val onFind: () -> Unit,
    /** Opens the replay of the day. */
    val onToday: () -> Unit,
)

/**
 * Under the live map (prototype "Live"): the page colour rising over the map with
 * the exact position (and how old it is), then "Refresh", "Find Leo" and the way
 * to the day's replay. It runs down behind the Menu.
 */
@Composable
internal fun MapLivePanel(panel: LivePanel, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        MapCredit()
        Surface(shape = PANEL_SHAPE, color = AppTheme.colors.groupedBackground, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = LocalBottomBarInset.current + 14.dp),
            ) {
                panel.at?.let { (lat, lng) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(OkIcons.Pin, contentDescription = null, tint = PIN_RED, modifier = Modifier.size(19.dp))
                        CoordinatesPill(lat, lng, onMap = false, flat = true)
                        if (panel.ageMs != null) {
                            // An old fix is called out (amber) so it isn't mistaken for where they are now.
                            Text(
                                freshnessLabel(panel.ageMs),
                                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 18.sp),
                                color = if (panel.ageMs > OUTDATED_FIX_MS) AppTheme.colors.warn else AppTheme.colors.secondaryLabel,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                modifier = Modifier.weight(1f).tourTarget("map.fresh"),
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 4.dp)) {
                    MapMiniButton(
                        str(R.string.p_refresh),
                        onClick = panel.onRefresh,
                        ink = if (panel.refreshing) AppTheme.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
                    )
                    if (panel.at != null) {
                        MapMiniButton(
                            str(R.string.map_find_x, panel.name),
                            onClick = panel.onFind,
                            modifier = Modifier.tourTarget("map.recenter"),
                        )
                    }
                    // The app's own: the only way from the map to the day's replay.
                    MapMiniButton(str(R.string.p_today), onClick = panel.onToday, modifier = Modifier.tourTarget("map.mode"))
                }
            }
        }
    }
}

/** The map's looks, one to a row; the chosen one is ticked. Settings shows the same choice. */
@Composable
internal fun MapStyleSheet(selected: MapStyle, onPick: (MapStyle) -> Unit, onDismiss: () -> Unit) {
    OkSheet(str(R.string.map_style_title), onDismiss) {
        STYLE_ORDER.forEach { style ->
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
                Text(
                    style.label,
                    style = OkType.label.copy(fontSize = 16.5.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                OkChoiceDot(chosen)
            }
        }
    }
}

/** The looks in the design's order. */
private val STYLE_ORDER =
    listOf(MapStyle.AUTO, MapStyle.THREE_D, MapStyle.LIBERTY, MapStyle.BRIGHT, MapStyle.POSITRON, MapStyle.DARK)
