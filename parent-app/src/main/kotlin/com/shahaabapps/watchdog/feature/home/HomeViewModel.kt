package com.shahaabapps.watchdog.feature.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.profile.ProfileRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.request.givenByParent
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.screenshot.ScreenshotRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.watchdog.feature.overview.DashboardMemory
import com.shahaabapps.watchdog.feature.overview.DashboardStore
import com.shahaabapps.watchdog.feature.travel.AddressResolver
import com.shahaabapps.watchdog.messaging.BellLog
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/** One child as Home needs to find them: their key, the phone shown for them, and all their phones. */
data class HomeKidIds(val key: String, val name: String, val phoneId: String, val phoneIds: List<String>)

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
    /** A bedtime, school time or quiet time that is on now. */
    val focus: FocusNow? = null,
    /** Minutes left today across the apps that have a daily limit; null until known. */
    val leftMinutes: Int? = null,
    /** Whether any app has a daily limit; null until the rules have loaded. */
    val hasLimits: Boolean? = null,
    /** The apps with a daily limit and what is left of each today; null until loaded. */
    val timedApps: List<TimedApp>? = null,
    /** Whether the parent wants uninstall protection on; null until read. */
    val uninstallWanted: Boolean? = null,
    /** Asks waiting for an answer, newest first, from any of the child's phones. */
    val asks: List<TimeRequest> = emptyList(),
    /** What happened today: places reached or left and asks answered, newest first. */
    val today: List<HomeEvent> = emptyList(),
)

/** One line of Home's "Today" list. */
internal data class HomeEvent(
    val atMillis: Long,
    val kidKey: String,
    /** The phone it came from, to open its Inbox. */
    val phoneId: String,
    val title: String,
    val detail: String = "",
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
    private val focusRepository: FocusRepository,
    private val timeZoneRepository: ChildTimeZoneRepository,
    private val screenshotRepository: ScreenshotRepository,
    private val requestRepository: RequestRepository,
    private val protectionRepository: ProtectionRepository,
    private val childDay: ChildDay,
    private val addressResolver: AddressResolver,
    private val dashboardStore: DashboardStore,
    profileRepository: ProfileRepository,
    authRepository: AuthRepository,
    @ApplicationContext private val appContext: Context,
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
        // Minutes left today across the apps that have a daily limit.
        val limits = childDay.today(id)
            .flatMapLatest { day -> usageRepository.observeUsage(id, day.toString()) }
            .combine(appRulesRepository.observeAppRules(id)) { usage, rules -> usage to rules }
            // The apps' pictures, for the Give time sheet; the numbers never wait for them.
            .combine(appRulesRepository.observeInstalledApps(id).onStart { emit(emptyList()) }) { (usage, rules), installed ->
                timeLeft(rules, usage, installed.associate { it.packageName to it.icon })
            }
            .map<Limits, Limits?> { it }
            .onStart { emit(null) }
        val focus = combine(
            focusRepository.observe(id).map<FocusSettings, FocusSettings?> { it }.onStart { emit(null) },
            timeZoneRepository.observe(id).onStart { emit(null) },
            tickerFlow(MINUTE_MS),
        ) { settings, zone, _ -> settings?.let { focusNow(it, zone) } }
        val uninstallWanted = protectionRepository.observe(id)
            .map<_, Boolean?> { it.uninstallBlocked }
            .onStart { emit(null) }
        val status = combine(limits, focus, uninstallWanted) { l, f, wanted -> Triple(l, f, wanted) }
        val happened = combine(placeEventsOf(kid), attemptEventsOf(kid)) { places, attempts -> places + attempts }
        return combine(whereabouts, status, requestsOf(kid), happened) { where, (l, f, wanted), requests, places ->
            val answered = requests.filter { it.status != RequestStatus.PENDING && it.respondedAtMillis > 0 }.map { r ->
                HomeEvent(
                    atMillis = r.respondedAtMillis,
                    kidKey = kid.key,
                    phoneId = r.childId,
                    title = "${kid.name} ${askSentence(r)}",
                    detail = when {
                        r.givenByParent -> "Given without being asked"
                        r.status == RequestStatus.APPROVED -> "You said yes"
                        else -> "You said not now"
                    },
                )
            }
            where.copy(
                focus = f,
                leftMinutes = l?.left,
                hasLimits = l?.any,
                timedApps = l?.apps,
                uninstallWanted = wanted,
                asks = requests.filter { it.status == RequestStatus.PENDING },
                today = (answered + places).filter { it.atMillis >= startOfToday() }.sortedByDescending { it.atMillis }.take(TODAY_ROWS),
            )
        }.distinctUntilChanged()
    }

    /** Every ask from any of the child's phones, newest first, each marked with its phone. */
    private fun requestsOf(kid: HomeKidIds): Flow<List<TimeRequest>> =
        combine(
            kid.phoneIds.map { phone ->
                requestRepository.observe(phone).map { list -> list.map { it.copy(childId = phone) } }.onStart { emit(emptyList()) }
            },
        ) { perPhone -> perPhone.flatMap { it }.sortedByDescending { it.createdAtMillis } }

    /** The saved places the child reached or left lately, named from the saved places. */
    private fun placeEventsOf(kid: HomeKidIds): Flow<List<HomeEvent>> =
        combine(
            geofenceRepository.observeRecentEvents(kid.phoneId, RECENT_PLACE_EVENTS),
            geofenceRepository.observeGeofences(kid.phoneId),
        ) { events, places ->
            val byId = places.associateBy { it.id }
            events.mapNotNull { e ->
                val place = byId[e.geofenceId]?.name?.ifBlank { null } ?: e.geofenceName.ifBlank { null } ?: return@mapNotNull null
                val did = if (e.transition == GeofenceTransition.ENTER) "arrived at" else "left"
                HomeEvent(atMillis = e.timestampMillis, kidKey = kid.key, phoneId = kid.phoneId, title = "${kid.name} $did $place")
            }
        }.onStart { emit(emptyList()) }

    /** Apps the child tried to open today while they were blocked, from this phone's own log of those alerts. */
    private fun attemptEventsOf(kid: HomeKidIds): Flow<List<HomeEvent>> =
        BellLog.changes
            .map { BellLog.attempts(appContext, kid.phoneIds, startOfToday()).map { attemptEvent(kid.name, kid.key, it) } }
            .flowOn(Dispatchers.IO)
            .catch { emit(emptyList()) }
            .onStart { emit(emptyList()) }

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

    /** Asks [key]'s phone for a picture of its screen now. The child's page shows it when it arrives. */
    fun seeScreen(key: String) {
        val phone = kids.value.firstOrNull { it.key == key }?.phoneId ?: return
        viewModelScope.launch { screenshotRepository.requestCapture(phone) }
    }

    /**
     * Gives [key] [minutes] more of one app now, without being asked. Home's
     * "Today" shows it once the server has it; [onDone] hears whether it went.
     */
    internal fun giveTime(key: String, apps: List<TimedApp>, minutes: Int, onDone: (Boolean) -> Unit) {
        val phone = kids.value.firstOrNull { it.key == key }?.phoneId ?: return onDone(false)
        viewModelScope.launch {
            val results = apps.map { requestRepository.give(phone, it.packageName, it.label, minutes) }
            onDone(apps.isNotEmpty() && results.all { it is AppResult.Success })
        }
    }

    /**
     * Closes every app on the phones of [keys] until [untilMillis], or opens them
     * again with 0. [onDone] hears whether every phone took it.
     */
    fun closeApps(keys: Set<String>, untilMillis: Long, onDone: (Boolean) -> Unit) {
        val phones = kids.value.filter { it.key in keys }.flatMap { it.phoneIds }
        Diag.info("home", "closeApps phones=${phones.size} on=${untilMillis > 0}")
        viewModelScope.launch {
            val results = phones.map { focusRepository.setClosed(it, untilMillis) }
            onDone(phones.isNotEmpty() && results.all { it is AppResult.Success })
        }
    }

    private class Fix(val location: ChildLocation?, val remembered: Boolean)

    private companion object {
        const val STOP_AFTER_MS = 5_000L
        const val LOCATE_SPINNER_MS = 1_200L
        const val MINUTE_MS = 60_000L
        const val TODAY_ROWS = 4
        const val RECENT_PLACE_EVENTS = 8L

        fun startOfToday(): Long = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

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

/** Whether any app has a daily limit, and the minutes left today across those that do. */
internal data class Limits(val any: Boolean, val left: Int, val apps: List<TimedApp> = emptyList())

/** An app with a daily limit, and the minutes left of it today. */
internal data class TimedApp(val packageName: String, val label: String, val leftMinutes: Int, val icon: String? = null)

/** Time left today: for each app with a daily limit that isn't blocked outright, what is left of it. */
internal fun timeLeft(rules: List<AppRule>, usedToday: Map<String, Int>, icons: Map<String, String?> = emptyMap()): Limits {
    val limited = rules.filter { !it.blocked && it.dailyLimitMinutes != null }
    return Limits(
        any = limited.isNotEmpty(),
        left = limited.sumOf { leftOf(it, usedToday) },
        // The ones that have run out first: those are the ones a child asks about.
        apps = limited
            .map { TimedApp(it.packageName, it.appLabel.ifBlank { it.packageName }, leftOf(it, usedToday), icons[it.packageName]) }
            .sortedWith(compareBy<TimedApp> { it.leftMinutes }.thenBy { it.label.lowercase() }),
    )
}

private fun leftOf(rule: AppRule, usedToday: Map<String, Int>): Int =
    ((rule.dailyLimitMinutes ?: 0) - (usedToday[rule.packageName] ?: 0)).coerceAtLeast(0)

/**
 * The bedtime, school time or quiet time that is on now in the child's time
 * zone ([zone], else this phone's), bedtime first.
 */
internal fun focusNow(settings: FocusSettings, zone: String?, now: ZonedDateTime? = null): FocusNow? {
    val at = now ?: ZonedDateTime.now(zone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault())
    val minute = at.hour * MINUTES_PER_HOUR + at.minute
    val day = at.dayOfWeek.value
    fun on(window: FocusWindow) = window.activeAt(minute, day)
    val school = (listOf(settings.school) + settings.schoolTimes).firstOrNull(::on)
    val quiet = settings.quietTimes.firstOrNull(::on)
    return when {
        settings.closedAt(at.toInstant().toEpochMilli()) -> {
            val until = Instant.ofEpochMilli(settings.closedUntilMillis).atZone(at.zone)
            FocusNow(FocusKind.CLOSED, until.hour * MINUTES_PER_HOUR + until.minute)
        }
        on(settings.bedtime) -> FocusNow(FocusKind.BEDTIME, settings.bedtime.endMinute)
        school != null -> FocusNow(FocusKind.SCHOOL, school.endMinute)
        quiet != null -> FocusNow(FocusKind.QUIET, quiet.endMinute)
        else -> null
    }
}

private const val MINUTES_PER_HOUR = 60
