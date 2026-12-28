package com.shahaabapps.watchdog.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.profile.ProfileRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.firebase.usage.screenTimeMinutes
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.watchdog.feature.overview.DashboardMemory
import com.shahaabapps.watchdog.feature.overview.DashboardStore
import com.shahaabapps.watchdog.feature.travel.AddressResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One child as Home needs to find them: their key, the phone shown for them, and all their phones. */
data class HomeKidIds(val key: String, val phoneId: String, val phoneIds: List<String>)

/**
 * What Home shows for one child beyond their name. A null field has not loaded:
 * the card then says so, never "Out" or "0 min".
 */
internal data class HomeLive(
    val location: ChildLocation? = null,
    /** The position came from this phone's memory of last time, not from the server yet. */
    val remembered: Boolean = false,
    /** The saved place they are inside; null when at none, or not known yet. */
    val place: String? = null,
    val home: Boolean = false,
    val near: String? = null,
    /** Screen time today in minutes. */
    val minutesToday: Int? = null,
    /** Whether the parent wants uninstall protection on; null until read. */
    val uninstallWanted: Boolean? = null,
    /** Asks waiting for an answer, newest first, from any of the child's phones. */
    val asks: List<TimeRequest> = emptyList(),
)

/**
 * A light summary of every child for Home: where they are, their screen time
 * today and what waits for the parent. Each child's page still loads the rest.
 */
// Injected by Hilt: one parameter per repository Home reads.
@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val deviceRepository: DeviceRepository,
    private val geofenceRepository: GeofenceRepository,
    private val usageRepository: UsageRepository,
    private val appRulesRepository: AppRulesRepository,
    private val requestRepository: RequestRepository,
    private val protectionRepository: ProtectionRepository,
    private val childDay: ChildDay,
    private val addressResolver: AddressResolver,
    private val dashboardStore: DashboardStore,
    profileRepository: ProfileRepository,
    authRepository: AuthRepository,
) : ViewModel() {

    private val kids = MutableStateFlow<List<HomeKidIds>>(emptyList())

    /** The family as the shell lists it. Called again when a child is added, removed or merged. */
    fun show(family: List<HomeKidIds>) {
        if (family == kids.value) return
        // What this phone last showed for each child, before the first answer.
        family.forEach { dashboardStore.restore(it.phoneId) }
        Diag.info("home", "showing children=${family.size}")
        kids.value = family
    }

    /** Each child's summary, by their key. A child missing from the map has nothing loaded yet. */
    internal val live: StateFlow<Map<String, HomeLive>> = kids
        .flatMapLatest { family ->
            if (family.isEmpty()) flowOf(emptyMap())
            else combine(family.map { kid -> liveOf(kid).map { kid.key to it } }) { it.toMap() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyMap())

    /** The parent's own name, for the greeting. */
    val parentName: StateFlow<String?> = authRepository.currentUserId
        .flatMapLatest { uid -> if (uid == null) flowOf(null) else profileRepository.observeProfile(uid) }
        .map { it?.name?.ifBlank { null } }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    private fun liveOf(kid: HomeKidIds): Flow<HomeLive> {
        val id = kid.phoneId
        val whereabouts = combine(
            deviceRepository.observeLocation(id).distinctUntilChanged()
                .map<ChildLocation?, Fix?> { Fix(it, remembered = false) }
                .onStart { emit(DashboardMemory.location(id)?.let { Fix(it, remembered = true) }) },
            geofenceRepository.observeGeofences(id).map<List<Geofence>, List<Geofence>?> { it }.onStart { emit(null) },
            addressResolver.addresses,
        ) { fix, places, addresses -> whereaboutsOf(id, fix, places, addresses) }
        val minutes = childDay.today(id)
            .flatMapLatest { day -> usageRepository.observeUsage(id, day.toString()) }
            .combine(appRulesRepository.observeInstalledApps(id)) { usage, apps ->
                screenTimeMinutes(usage, apps.map { it.packageName }.toSet())
            }
            .map<Int, Int?> { it }
            // Remembered only once the child's page has loaded it: its own default is 0.
            .onStart { emit(DashboardMemory.state(id)?.takeIf { !it.loading }?.screenTimeMinutes) }
        val uninstallWanted = protectionRepository.observe(id)
            .map<_, Boolean?> { it.uninstallBlocked }
            .onStart { emit(null) }
        return combine(whereabouts, minutes, uninstallWanted, asksOf(kid)) { where, min, wanted, asks ->
            where.copy(minutesToday = min, uninstallWanted = wanted, asks = asks)
        }.distinctUntilChanged()
    }

    private fun whereaboutsOf(id: String, fix: Fix?, places: List<Geofence>?, addresses: Map<String, String>): HomeLive {
        val location = fix?.location ?: return HomeLive()
        addressResolver.request(location.latitude, location.longitude)
        val near = addresses[addressResolver.keyOf(location.latitude, location.longitude)]
        // Until the places answer, the place this phone remembered for the child.
        val inside = if (places != null) nearestPlace(location, places) else null
        val placeName = if (places != null) inside?.name?.ifBlank { "a saved place" } else DashboardMemory.place(id)?.name
        val home = if (inside != null) isHomePlace(inside.name, inside.icon) else placeName?.let { isHomePlace(it, "") } == true
        return HomeLive(location = location, remembered = fix.remembered, place = placeName, home = home, near = near)
    }

    private fun asksOf(kid: HomeKidIds): Flow<List<TimeRequest>> =
        combine(
            kid.phoneIds.map { phone ->
                requestRepository.observe(phone)
                    .map { list -> list.filter { it.status == RequestStatus.PENDING }.map { it.copy(childId = phone) } }
                    .onStart { emit(emptyList()) }
            },
        ) { perPhone -> perPhone.flatMap { it }.sortedByDescending { it.createdAtMillis } }

    private val _locating = MutableStateFlow(false)

    /** True for a moment after [locate], while the phones are asked. */
    val locating: StateFlow<Boolean> = _locating

    /** Asks every child's phone for a fresh position; the cards and the map follow by themselves. */
    fun locate() {
        if (_locating.value) return
        viewModelScope.launch {
            _locating.value = true
            kids.value.flatMap { it.phoneIds }.forEach { runCatching { deviceRepository.requestLocation(it) } }
            delay(LOCATE_SPINNER_MS)
            _locating.value = false
        }
    }

    /** Rings every phone of each child in [keys], loud even on silent, with [message] on screen. */
    fun ring(keys: Set<String>, message: String) {
        val phones = kids.value.filter { it.key in keys }.flatMap { it.phoneIds }
        Diag.info("home", "ring phones=${phones.size}")
        viewModelScope.launch { phones.forEach { deviceRepository.sendRing(it, message) } }
    }

    private class Fix(val location: ChildLocation?, val remembered: Boolean)

    private companion object {
        const val STOP_AFTER_MS = 5_000L
        const val LOCATE_SPINNER_MS = 1_200L

        /** The nearest active saved place whose circle holds [loc], as the child's page works it out. */
        fun nearestPlace(loc: ChildLocation, places: List<Geofence>): Geofence? =
            places
                .filter { it.active }
                .mapNotNull { g ->
                    val d = GeoMath.distanceMeters(loc.latitude, loc.longitude, g.latitude, g.longitude)
                    if (d <= g.radiusMeters) g to d else null
                }
                .minByOrNull { it.second }
                ?.first
    }
}
