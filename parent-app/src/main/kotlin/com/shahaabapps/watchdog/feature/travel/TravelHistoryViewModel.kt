package com.shahaabapps.watchdog.feature.travel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.model.TravelStop
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.LAST_MINUTE_OF_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS
import com.shahaabapps.watchdog.util.MIN_POLYGON_POINTS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/** A travel stop plus the saved place (geofence) it falls inside, if any. */
data class TravelStopItem(
    val stop: TravelStop,
    val placeName: String?,
    val placeIcon: String? = null,
    /** True for the synthesized "where the child is right now" row. */
    val current: Boolean = false,
    /** Reverse-geocoded street/area label for stops not in a saved place. */
    val address: String? = null,
    /** They are at this stop still: it is today's latest, and a fresh position says so. */
    val stillThere: Boolean = false,
)

data class TravelHistoryUiState(
    val loading: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    val fromMinute: Int = 0,
    val toMinute: Int = LAST_MINUTE_OF_DAY,
    val stops: List<TravelStopItem> = emptyList(),
    val trail: List<TrailPoint> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TravelHistoryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    deviceRepository: DeviceRepository,
    geofenceRepository: GeofenceRepository,
    private val addressResolver: AddressResolver,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val fromMinute = MutableStateFlow(0)
    private val toMinute = MutableStateFlow(24 * 60 - 1)

    private val trailFlow = selectedDate.flatMapLatest { date ->
        deviceRepository.observeTrail(childId, date.toString())
    }

    private val filters = combine(selectedDate, fromMinute, toMinute) { d, f, t -> Triple(d, f, t) }

    private val base: Flow<TravelHistoryUiState> = combine(
        trailFlow,
        deviceRepository.observeTravelHistory(childId),
        geofenceRepository.observeGeofences(childId),
        deviceRepository.observeLocation(childId),
        filters,
    ) { trail, stops, geofences, live, filter ->
        val (date, from, to) = filter
        val zone = ZoneId.systemDefault()
        val trailPts = trail.filter { p ->
            val z = Instant.ofEpochMilli(p.timestampMillis).atZone(zone)
            z.toLocalDate() == date && minuteOfDay(z) in from..to
        }
        val recordedRaw = stops.filter { s ->
            val z = Instant.ofEpochMilli(s.arrivalMillis).atZone(zone)
            // Older Shields saved shorter stays too; only stays of more than
            // [MIN_STOP_MS] count as stops.
            z.toLocalDate() == date && minuteOfDay(z) in from..to &&
                s.departureMillis - s.arrivalMillis > MIN_STOP_MS
        }
        // Derive stops from the trail too — the on-device stop tracker can miss a
        // stay if the service is killed mid-visit, but the trail is recorded
        // reliably (incl. the periodic backstop), so dwells can be recovered from
        // it. Keep a recorded stop over an overlapping derived one.
        val derivedRaw = deriveStops(trailPts).filter { d ->
            recordedRaw.none { overlaps(it, d) }
        }
        val recorded = (recordedRaw + derivedRaw)
            .sortedByDescending { it.arrivalMillis }
            .map { s ->
                val place = placeFor(s.latitude, s.longitude, geofences)
                TravelStopItem(s, savedName(place), place?.icon)
            }
        // When viewing today, prepend where the child is right now (so the
        // current place shows before they leave it), unless it's already the
        // most recent recorded stop.
        val latest = recorded.firstOrNull()
        val sameAsLatest = date == LocalDate.now() && live != null && latest != null &&
            GeoMath.distanceMeters(latest.stop.latitude, latest.stop.longitude, live.latitude, live.longitude) <= SAME_STOP_METERS
        val current = if (date == LocalDate.now() && live != null) {
            val place = placeFor(live.latitude, live.longitude, geofences)
            if (sameAsLatest) {
                null
            } else {
                TravelStopItem(
                    stop = TravelStop(
                        id = "current",
                        latitude = live.latitude,
                        longitude = live.longitude,
                        arrivalMillis = live.timestampMillis,
                        departureMillis = live.timestampMillis,
                    ),
                    placeName = savedName(place),
                    placeIcon = place?.icon,
                    current = true,
                )
            }
        } else {
            null
        }
        val fresh = live != null && System.currentTimeMillis() - live.timestampMillis <= STILL_THERE_MS
        val stays = if (sameAsLatest && fresh) recorded.mapIndexed { i, item -> item.copy(stillThere = i == 0) } else recorded
        val stopItems = listOfNotNull(current) + stays
        TravelHistoryUiState(
            loading = false,
            date = date,
            fromMinute = from,
            toMinute = to,
            stops = stopItems,
            trail = trailPts,
        )
    }

    /**
     * The day as the map reads it, before any street name is looked up: the child's page draws
     * its "Today's places" strip from this, which needs when each stay was, not what it is called.
     */
    val day: StateFlow<TravelHistoryUiState> =
        base.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), TravelHistoryUiState())

    // Layer reverse-geocoded street/area labels onto stops that aren't in a saved
    // place, filling in as they resolve (and triggering lookups on demand).
    val uiState: StateFlow<TravelHistoryUiState> = combine(base, addressResolver.addresses) { state, addrs ->
        val stops = state.stops.map { item ->
            if (!item.current && item.placeName == null) {
                addressResolver.request(item.stop.latitude, item.stop.longitude)
                item.copy(address = addrs[addressResolver.keyOf(item.stop.latitude, item.stop.longitude)])
            } else {
                item
            }
        }
        state.copy(stops = stops)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TravelHistoryUiState())

    fun setDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun setTimeRange(from: Int, to: Int) {
        fromMinute.value = from.coerceIn(0, LAST_MINUTE_OF_DAY)
        toMinute.value = to.coerceIn(from, LAST_MINUTE_OF_DAY)
    }

    private fun minuteOfDay(z: ZonedDateTime): Int = z.hour * MINUTES_PER_HOUR + z.minute

    /** Two stops overlap in time (so they're the same stay from two sources). */
    private fun overlaps(a: TravelStop, b: TravelStop): Boolean =
        a.arrivalMillis <= b.departureMillis && b.arrivalMillis <= a.departureMillis

    /**
     * Clusters consecutive trail points that stay within [STOP_RADIUS_M] of the
     * cluster's anchor for more than [MIN_STOP_MS] into a stop (arrival→departure).
     * Recovers dwells (gym/home/office) from the reliably-recorded trail when the
     * on-device stop tracker missed them.
     */
    private fun deriveStops(trail: List<TrailPoint>): List<TravelStop> {
        if (trail.size < 2) return emptyList()
        val out = mutableListOf<TravelStop>()
        var i = 0
        while (i < trail.size) {
            val anchor = trail[i]
            var j = i
            while (j + 1 < trail.size &&
                GeoMath.distanceMeters(anchor.latitude, anchor.longitude, trail[j + 1].latitude, trail[j + 1].longitude) <= STOP_RADIUS_M
            ) {
                j++
            }
            val span = trail[j].timestampMillis - anchor.timestampMillis
            if (j > i && span > MIN_STOP_MS) {
                val lat = (i..j).sumOf { trail[it].latitude } / (j - i + 1)
                val lng = (i..j).sumOf { trail[it].longitude } / (j - i + 1)
                out += TravelStop(
                    id = "trail-${anchor.timestampMillis}",
                    latitude = lat,
                    longitude = lng,
                    arrivalMillis = anchor.timestampMillis,
                    departureMillis = trail[j].timestampMillis,
                )
            }
            i = if (j > i) j + 1 else i + 1
        }
        return out
    }

    /** A saved place's name; one stored without a name is still a saved place, and is called one. */
    private fun savedName(place: Geofence?): String? = place?.name?.ifBlank { str(R.string.p_a_saved_place) }

    private fun placeFor(lat: Double, lon: Double, geofences: List<Geofence>): Geofence? {
        // A drawn area the stop falls inside wins outright (shape-accurate).
        geofences.firstOrNull { g ->
            g.shape == GeofenceShape.POLYGON && g.points.size >= MIN_POLYGON_POINTS &&
                GeoMath.containsPoint(g.points, lat, lon)
        }?.let { return it }
        // Otherwise the nearest place whose centre is within its radius plus a
        // GPS-forgiving margin (the recorded stop point carries drift and sits at
        // the dwell-cluster anchor, not the exact centre).
        return geofences
            .map { it to GeoMath.distanceMeters(lat, lon, it.latitude, it.longitude) }
            .filter { (g, d) -> d <= g.radiusMeters + MATCH_MARGIN_METERS }
            .minByOrNull { it.second }
            ?.first
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
        /** Extra slack beyond a place's radius when labelling a stop (metres). */
        const val MATCH_MARGIN_METERS = 80.0
        const val STOP_RADIUS_M = 150.0
        const val MIN_STOP_MS = 15 * MINUTE_MS // a stay of more than 15 minutes is a stop

        /** A position no older than this says they are still where they were last. */
        const val STILL_THERE_MS = 15 * MINUTE_MS

        /** Where the child is now counts as the latest recorded stop within this distance (metres). */
        const val SAME_STOP_METERS = 120.0
    }
}
