package com.shahaabapps.watchdog.feature.geofence

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.GeoPoint
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.GeofenceShape
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.Whereabouts
import com.shahaabapps.watchdog.feature.home.stopRings
import com.shahaabapps.watchdog.feature.overview.DashboardMemory
import com.shahaabapps.watchdog.feature.travel.AddressResolver
import com.shahaabapps.watchdog.feature.usage.ChildLabel
import com.shahaabapps.watchdog.feature.usage.toChildLabel
import com.shahaabapps.watchdog.util.MIN_POLYGON_POINTS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GeofenceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val geofenceRepository: GeofenceRepository,
    private val deviceRepository: DeviceRepository,
    childRepository: ChildRepository,
    private val addressResolver: AddressResolver,
) : ViewModel() {

    val childId: String = checkNotNull(savedStateHandle["childId"])

    /** Whose map this is: the live pin shows their initial and name. */
    val child: StateFlow<ChildLabel?> = childRepository.observeChild(childId)
        .map { it?.toChildLabel() }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _placesLoaded = MutableStateFlow(false)

    /** Whether the saved places have really been read: before that an empty list isn't "none yet". */
    val placesLoaded: StateFlow<Boolean> = _placesLoaded.asStateFlow()

    val geofences: StateFlow<List<Geofence>> = geofenceRepository.observeGeofences(childId)
        .onEach { _placesLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val events: StateFlow<List<GeofenceEvent>> = geofenceRepository.observeRecentEvents(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Starts from the fix the Dashboard last showed, so the map opens on the child.
    val childLocation: StateFlow<ChildLocation?> = deviceRepository.observeLocation(childId)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            DashboardMemory.location(childId),
        )

    /**
     * Where the child is in words, for the map's headline: at home, at a saved place,
     * or near a street. Null until their name is known. Read only: the same facts
     * Home's cards are written from.
     */
    internal val whereabouts: StateFlow<Whereabouts?> =
        combine(child, childLocation, geofences, placesLoaded, addressResolver.addresses) { who, location, places, loaded, addresses ->
            val name = who?.name?.ifBlank { null } ?: return@combine null
            if (location != null) addressResolver.request(location.latitude, location.longitude)
            whereaboutsOf(
                name = name,
                location = location,
                places = places.takeIf { loaded },
                remembered = DashboardMemory.place(childId)?.name,
                near = location?.let { addresses[addressResolver.keyOf(it.latitude, it.longitude)] },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _refreshing = MutableStateFlow(false)

    /** True for a moment after [refreshLocation], while the phone is asked. */
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** "Refresh": asks the child's phone for a new position, as pulling down on their page does; the map follows by itself. */
    fun refreshLocation() {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            runCatching { deviceRepository.requestLocation(childId) }
            delay(REFRESH_SPINNER_MS)
            _refreshing.value = false
        }
    }

    fun ringDevice(message: String) {
        viewModelScope.launch { deviceRepository.sendRing(childId, message) }
    }

    /** Stops the ring on this device. [onDone] hears whether the device took it. */
    fun stopRing(onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(stopRings(deviceRepository, listOf(childId))) }
    }

    fun saveGeofence(
        name: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Float,
        trigger: GeofenceTrigger,
        icon: String = "place",
        active: Boolean = true,
    ) {
        save(
            Geofence(
                name = name.ifBlank { str(R.string.pb_place) },
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
                trigger = trigger,
                active = active,
                icon = icon,
            ),
        )
    }

    /** Saves a free-form drawn area; its bounding circle is used for triggering. */
    fun saveArea(
        name: String,
        points: List<GeoPoint>,
        trigger: GeofenceTrigger,
        icon: String = "place",
        active: Boolean = true,
    ) {
        if (points.size < MIN_POLYGON_POINTS) return
        val (centerLat, centerLon, radius) = GeoMath.boundingCircle(points)
        save(
            Geofence(
                name = name.ifBlank { str(R.string.pb_area) },
                latitude = centerLat,
                longitude = centerLon,
                radiusMeters = radius,
                trigger = trigger,
                active = active,
                shape = GeofenceShape.POLYGON,
                points = points,
                icon = icon,
            ),
        )
    }

    /** Updates an existing geofence's name, icon, alerts (and radius for circles). */
    fun updateGeofence(
        original: Geofence,
        name: String,
        radiusMeters: Float,
        icon: String,
        trigger: GeofenceTrigger,
        active: Boolean,
    ) {
        save(
            original.copy(
                name = name.ifBlank { original.name },
                radiusMeters = radiusMeters,
                icon = icon,
                trigger = trigger,
                active = active,
            ),
        )
    }

    /** Saves [place] and says so at the foot of the page ("School saved"), or that it didn't go through. */
    private fun save(place: Geofence) {
        viewModelScope.launch {
            val saved = geofenceRepository.saveGeofence(childId, place) is AppResult.Success
            OkToasts.show(if (saved) str(R.string.pu_x_saved, place.name) else str(R.string.p_that_didnt_go_through_try_again))
        }
    }

    /** The "Place deleted" note while it still offers Undo: it is taken down when this map is left, as Undo is done here. */
    private var undoNote: Long? = null

    /**
     * Deletes [place] at once. The note offers Undo, which saves the very same place again: its id,
     * name, area, icon and alerts, on every device of the child.
     */
    fun deleteGeofence(place: Geofence) {
        viewModelScope.launch {
            if (geofenceRepository.deleteGeofence(childId, place.id) is AppResult.Success) {
                OkToasts.show(str(R.string.pu_place_deleted), str(R.string.p_undo)) { restore(place) }
                undoNote = OkToasts.now.value?.id
            } else {
                OkToasts.show(str(R.string.p_that_didnt_go_through_try_again))
            }
        }
    }

    private fun restore(place: Geofence) {
        undoNote = null
        viewModelScope.launch {
            val back = geofenceRepository.saveGeofence(childId, place) is AppResult.Success
            OkToasts.show(str(if (back) R.string.pw_put_back else R.string.p_that_didnt_go_through_try_again))
        }
    }

    override fun onCleared() {
        undoNote?.let(OkToasts::clear)
    }

    private companion object {
        /** How long "Refresh" stays quiet after a tap, so the phone isn't asked twice in a row. */
        const val REFRESH_SPINNER_MS = 1_200L
    }
}
