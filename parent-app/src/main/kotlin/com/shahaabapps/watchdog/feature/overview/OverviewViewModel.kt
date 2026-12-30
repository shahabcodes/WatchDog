package com.shahaabapps.watchdog.feature.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.firebase.e2ee.E2eeMigrator
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.TrackingRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.BatteryStats
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.LocationStatus
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.ringOver
import com.shahaabapps.watchdog.feature.home.stopRings
import com.shahaabapps.watchdog.feature.travel.AddressResolver
import com.shahaabapps.watchdog.util.MINUTE_MS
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** One app's screen-time today, for the dashboard usage chart. */
data class AppUsageItem(
    val label: String,
    val iconBase64: String?,
    val minutes: Int,
)

/** One day's total screen time, for the weekly trend chart. */
data class DayUsage(
    val date: LocalDate,
    val minutes: Int,
    val isToday: Boolean,
)

data class OverviewUiState(
    val childName: String = "",
    val pairingCode: String = "",
    val online: Boolean = false,
    val screenTimeMinutes: Int = 0,
    val limitedOrBlocked: Int = 0,
    val placesCount: Int = 0,
    val batteryPercent: Int = 0,
    val charging: Boolean = false,
    val batteryDrainPerHour: Double = 0.0,
    val temperatureTenthsC: Int = 0,
    val batteryStats: BatteryStats? = null,
    val permissions: DevicePermissions? = null,
    val lastSeenMillis: Long = 0L,
    val deviceModel: String = "",
    val topApps: List<AppUsageItem> = emptyList(),
    val loading: Boolean = true,
)

// Injected by Hilt: one parameter per repository the Dashboard reads; bundling
// them into a holder would only hide what the screen depends on.
@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OverviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val deviceRepository: DeviceRepository,
    private val trackingRepository: TrackingRepository,
    usageRepository: UsageRepository,
    appRulesRepository: AppRulesRepository,
    geofenceRepository: GeofenceRepository,
    childRepository: ChildRepository,
    e2eeManager: E2eeManager,
    e2eeMigrator: E2eeMigrator,
    installGuardRepository: InstallGuardRepository,
    protectionRepository: ProtectionRepository,
    childDay: ChildDay,
    private val dashboardStore: DashboardStore,
    private val addressResolver: AddressResolver,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    init {
        // What this phone last showed, before the first listener is read below.
        dashboardStore.restore(childId)
        // One-time backfill: re-encrypt any pre-E2EE plaintext data for this child.
        viewModelScope.launch { runCatching { e2eeMigrator.runIfNeeded(childId) } }
        Diag.info("dashboard", "opened remembered=${DashboardMemory.state(childId) != null}")
    }

    /** Whether the parent has enabled the sideload install guard (gates the file-access permission row). */
    val installGuardEnabled: StateFlow<Boolean> = installGuardRepository.observe(childId)
        .map { it.enabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    /** Whether the parent has uninstall protection switched on (Shield then holds device admin). */
    val uninstallProtectionWanted: StateFlow<Boolean> = protectionRepository.observe(childId)
        .map { it.uninstallBlocked }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    /** The child's date, which their screen time is filed under. */
    private val day = childDay.today(childId)
    private val knownPackages = appRulesRepository.observeInstalledApps(childId)
        .map { apps -> apps.map { it.packageName }.toSet() }
        .distinctUntilChanged()

    val childLocation: StateFlow<ChildLocation?> = deviceRepository.observeLocation(childId)
        .distinctUntilChanged()
        .onEach { remember { DashboardMemory.remember(childId, it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardMemory.location(childId))

    /**
     * What the child is near (a named place or a street), for when they are at
     * no saved place. Null until the phone's geocoder has answered, or when it has none.
     */
    val nearLabel: StateFlow<String?> = childLocation
        .onEach { loc -> loc?.let { addressResolver.request(it.latitude, it.longitude) } }
        .combine(addressResolver.addresses) { loc, known ->
            loc?.let { known[addressResolver.keyOf(it.latitude, it.longitude)] }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Child-reported location-pipeline diagnostic (plaintext), for the health card. */
    val locationStatus: StateFlow<LocationStatus?> =
        deviceRepository.observeLocationStatus(childId)
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Whether this child's E2EE key has been verified out-of-band (pinned from a
     * QR scan). False prompts a one-time "verify secure connection" banner.
     */
    val keyVerified: StateFlow<Boolean> = e2eeManager.observeChildKeyVerified(childId)
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /**
     * The saved place the child is currently inside (nearest one whose circle
     * contains the live fix), or outside every one. Null until both the fix and the
     * places have answered: "Outside known areas" used to show in that gap.
     */
    val currentPlace: StateFlow<PlaceNow?> = combine(
        childLocation,
        geofenceRepository.observeGeofences(childId),
    ) { loc, geofences ->
        if (loc == null) return@combine null
        PlaceNow(nearestPlace(loc, geofences))
    }
        .onEach { remember { DashboardMemory.remember(childId, it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardMemory.place(childId))

    private fun nearestPlace(loc: ChildLocation, geofences: List<com.shahaabapps.core.model.Geofence>): String? =
        geofences
            .filter { it.active }
            .mapNotNull { g ->
                val d = GeoMath.distanceMeters(
                    loc.latitude, loc.longitude, g.latitude, g.longitude,
                )
                if (d <= g.radiusMeters) g.name.ifBlank { str(R.string.p_a_saved_place) } to d else null
            }
            .minByOrNull { it.second }
            ?.first

    /** Keeps [change] in [DashboardMemory] and on the phone for the next start. */
    private inline fun remember(change: () -> Unit) {
        change()
        dashboardStore.saveSoon(childId)
    }

    /** Last 7 days of total screen time, oldest first, with zero-filled gaps. */
    val weekly: StateFlow<List<DayUsage>> =
        combine(day, knownPackages) { d, known -> d to known }
            .flatMapLatest { (todayDate, known) ->
                usageRepository.observeDailyTotals(childId, todayDate.minusDays(WEEK_DAYS_BACK).toString(), known)
                    .map { totals -> todayDate to totals }
            }
            .map { (todayDate, totals) ->
                (0L..WEEK_DAYS_BACK).map { offset ->
                    val date = todayDate.minusDays(WEEK_DAYS_BACK - offset)
                    DayUsage(
                        date = date,
                        minutes = totals[date.toString()] ?: 0,
                        isToday = date == todayDate,
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Re-evaluate online/offline on a tick (the child doc only changes every
    // heartbeat, so without this it would never flip back to offline).
    private val ticker = tickerFlow(30_000)
    private val childWithTick = combine(childRepository.observeChild(childId), ticker) { child, _ -> child }

    val uiState: StateFlow<OverviewUiState> = combine(
        day.flatMapLatest { usageRepository.observeUsage(childId, it.toString()) },
        appRulesRepository.observeInstalledApps(childId),
        appRulesRepository.observeAppRules(childId),
        geofenceRepository.observeGeofences(childId),
        childWithTick,
    ) { usage, apps, rules, geofences, child ->
        val knownPackages = apps.map { it.packageName }.toSet()
        val screenTime = com.shahaabapps.core.firebase.usage.screenTimeMinutes(usage, knownPackages)
        val lastSeen = child?.device?.lastSeenMillis ?: 0L
        val topApps = apps
            .mapNotNull { app ->
                val m = usage[app.packageName] ?: 0
                if (m > 0) AppUsageItem(app.label.ifBlank { app.packageName }, app.icon, m) else null
            }
            .sortedByDescending { it.minutes }
            .take(TOP_APPS)
        OverviewUiState(
            childName = child?.profile?.name ?: str(R.string.p_child),
            pairingCode = child?.pairingCode ?: "",
            online = lastSeen > 0 && System.currentTimeMillis() - lastSeen < ONLINE_THRESHOLD_MS,
            screenTimeMinutes = screenTime,
            limitedOrBlocked = rules.count { it.blocked || it.dailyLimitMinutes != null },
            placesCount = geofences.size,
            batteryPercent = child?.device?.batteryPercent ?: 0,
            charging = child?.device?.charging ?: false,
            batteryDrainPerHour = child?.device?.batteryDrainPerHour ?: 0.0,
            temperatureTenthsC = child?.device?.temperatureTenthsC ?: 0,
            batteryStats = child?.device?.batteryStats,
            permissions = child?.device?.permissions,
            lastSeenMillis = lastSeen,
            deviceModel = child?.device?.model ?: "",
            topApps = topApps,
            loading = false,
        )
    }
        .onEach { remember { DashboardMemory.remember(childId, it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardMemory.state(childId) ?: OverviewUiState())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    /**
     * Manual pull-to-refresh: asks the child device to publish a fresh location fix
     * now; the dashboard's live listeners pick up the update.
     */
    fun refresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            runCatching { deviceRepository.requestLocation(childId) }
            delay(REFRESH_SPINNER_MS)
            _isRefreshing.value = false
        }
    }

    fun ringDevice(message: String) {
        viewModelScope.launch { deviceRepository.sendRing(childId, message) }
    }

    /** True once the child stopped, on this device, the ring that [ringDevice] started. */
    fun ringAnswered(): Flow<Boolean> = ringOver(deviceRepository, listOf(childId))

    /** Stops the ring on this device. [onDone] hears whether the device took it. */
    fun stopRing(onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(stopRings(deviceRepository, listOf(childId))) }
    }

    /** Ask the child to grant a missing permission (pushes a tap-to-fix prompt). */
    fun requestPermission(permission: String) {
        viewModelScope.launch { deviceRepository.requestPermission(childId, permission) }
    }

    /** The current location-tracking accuracy mode for this child. */
    val trackingMode: StateFlow<TrackingMode> =
        trackingRepository.observe(childId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackingMode.DEFAULT)

    fun setTrackingMode(mode: TrackingMode) {
        viewModelScope.launch { trackingRepository.setMode(childId, mode) }
    }

    internal companion object {
        const val ONLINE_THRESHOLD_MS = 5 * MINUTE_MS

        /** The week chart: today and the six days before it. */
        private const val WEEK_DAYS_BACK = 6L

        /** Apps listed on the screen-time card. */
        private const val TOP_APPS = 5

        /** How long the pull-to-refresh spinner shows while the phone is asked for a fix. */
        private const val REFRESH_SPINNER_MS = 1_200L
    }
}
