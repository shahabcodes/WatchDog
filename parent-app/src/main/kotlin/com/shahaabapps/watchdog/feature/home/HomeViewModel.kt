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
import com.shahaabapps.core.firebase.request.stayUpUntil
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.GeoMath
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.AskAnswers
import com.shahaabapps.watchdog.feature.alerts.LastPlaces
import com.shahaabapps.watchdog.feature.geofence.arrivalLine
import com.shahaabapps.watchdog.feature.kids.deviceInWords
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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * One of a child's devices, with the short name it is shown by ("Pixel 7a", or "Phone" and "Tablet"
 * for a child with one of each) and what it said it is, null when it has not said.
 */
data class HomePhone(val id: String, val label: String, val kind: DeviceKind? = null) {
    /** The device inside a sentence: "tablet" for "Tablet", a model name as it is. */
    val inWords: String get() = deviceInWords(label, kind)
}

/** One child as Home needs to find them: their key, the device shown for them, and all their devices. */
data class HomeKidIds(val key: String, val name: String, val phoneId: String, val phones: List<HomePhone>) {
    val phoneIds: List<String> get() = phones.map { it.id }
    val merged: Boolean get() = phones.size > 1
}

/**
 * What one device of a child reports: where it is, what closes its apps now, the
 * time left on it today and whether its protection is wanted. A null field has
 * not loaded. Rules are shared between a child's devices; time counts on each.
 */
internal data class DeviceLive(
    val phoneId: String,
    val label: String,
    val location: ChildLocation? = null,
    val remembered: Boolean = false,
    val place: String? = null,
    val home: Boolean = false,
    val near: String? = null,
    val focus: FocusNow? = null,
    val leftMinutes: Int? = null,
    val hasLimits: Boolean? = null,
    val timedApps: List<TimedApp>? = null,
    val uninstallWanted: Boolean? = null,
)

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
    /** Every device of the child, in the family's order. The fields above are the shown device's. */
    val devices: List<DeviceLive> = emptyList(),
    /** The devices a parent has opened through bedtime for now; null until their asks were read. */
    val stayUp: Set<String>? = null,
) {
    fun device(phoneId: String): DeviceLive? = devices.firstOrNull { it.phoneId == phoneId }
}

/** One line of Home's "Today" list. */
internal data class HomeEvent(
    val atMillis: Long,
    val kidKey: String,
    /** The phone it came from, to open its Inbox. */
    val phoneId: String,
    val title: String,
    val detail: String = "",
    /** The app the line is about, when its rule page can be opened from it; "" otherwise. */
    val appPackage: String = "",
    /** The name of an app the child tried to open: the line then shows the app's picture ([icon]) for the child's face. */
    val triedApp: String = "",
    val icon: String? = null,
    /** An arrival or a leaving: the line opens the Map's replay of the day at that minute. */
    val place: Boolean = false,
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
    private val requestRepository: RequestRepository,
    private val protectionRepository: ProtectionRepository,
    private val childDay: ChildDay,
    private val addressResolver: AddressResolver,
    private val dashboardStore: DashboardStore,
    private val answers: AskAnswers,
    profileRepository: ProfileRepository,
    authRepository: AuthRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val kids = MutableStateFlow<List<HomeKidIds>>(emptyList())

    private val _fixes = MutableStateFlow<Map<String, List<TrailPoint>>>(emptyMap())

    /**
     * The last few positions each device reported while Home was open, by device, oldest first:
     * kept in memory only, to tell a child on the move from one who is still. Nothing more is read for it.
     */
    internal val fixes: StateFlow<Map<String, List<TrailPoint>>> = _fixes

    /** The family as the shell lists it. Called again when a child is added, removed or merged. */
    fun show(family: List<HomeKidIds>) {
        if (family == kids.value) return
        // What this phone last showed for each child, before the first answer.
        family.flatMap { it.phoneIds }.forEach { dashboardStore.restore(it) }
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
        val devices = combine(kid.phones.map(::deviceOf)) { it.toList() }
        val happened = combine(placeEventsOf(kid), attemptEventsOf(kid)) { places, attempts -> places + attempts }
        return combine(devices, requestsOf(kid), happened, stayUpOf(kid), answers.held) { all, requests, places, stayUp, held ->
            val answered = requests.filter { it.status != RequestStatus.PENDING && it.respondedAtMillis > 0 }.map { r ->
                HomeEvent(
                    atMillis = r.respondedAtMillis,
                    kidKey = kid.key,
                    phoneId = r.childId,
                    title = "${kid.name} ${askSentence(r)}",
                    detail = when {
                        r.givenByParent -> str(R.string.p_given_without_being_asked)
                        r.status == RequestStatus.APPROVED -> str(R.string.p_you_said_yes)
                        else -> str(R.string.p_you_said_not_now)
                    },
                    // An app that was only asked to be installed has no rule page yet.
                    appPackage = if (r.kind == RequestKind.ALLOW_INSTALL) "" else r.appPackage,
                )
            }
            homeLive(
                shownId = kid.phoneId,
                computers = kid.phones.filter { it.kind == DeviceKind.COMPUTER }.map { it.id }.toSet(),
                devices = all,
                // An ask answered a moment ago is gone from Home while its Undo is still up.
                asks = requests.filter { it.status == RequestStatus.PENDING && it.id !in held },
                today = (answered + places).filter { it.atMillis >= startOfToday() }.sortedByDescending { it.atMillis }.take(TODAY_ROWS),
                stayUp = stayUp,
            )
        }.distinctUntilChanged()
    }

    /** Everything Home keeps about one device. */
    private fun deviceOf(phone: HomePhone): Flow<DeviceLive> {
        val id = phone.id
        val whereabouts = combine(
            deviceRepository.observeLocation(id).distinctUntilChanged()
                .onEach { location -> _fixes.update { seen -> seen + (id to withFix(seen[id].orEmpty(), location)) } }
                .map<ChildLocation?, Fix?> { Fix(it, remembered = false) }
                .onStart { emit(DashboardMemory.location(id)?.let { Fix(it, remembered = true) }) },
            geofenceRepository.observeGeofences(id).map<List<Geofence>, List<Geofence>?> { it }.onStart { emit(null) },
            addressResolver.addresses,
        ) { fix, places, addresses -> whereaboutsOf(phone, fix, places, addresses) }
        // Minutes left today across the apps that have a daily limit, counted on this device alone.
        // Extra time given today counts too, looked at again every minute while it runs.
        val asks = combine(requestRepository.observe(id).onStart { emit(emptyList()) }, tickerFlow(MINUTE_MS)) { list, _ -> list }
        val limits = childDay.today(id)
            .flatMapLatest { day -> usageRepository.observeUsage(id, day.toString()) }
            .combine(appRulesRepository.observeAppRules(id)) { usage, rules -> usage to rules }
            // The apps' pictures, for the Give time sheet; the numbers never wait for them.
            .combine(appRulesRepository.observeInstalledApps(id).onStart { emit(emptyList()) }) { day, installed -> day to installed }
            .combine(asks) { (day, installed), given ->
                timeLeft(day.second, day.first, installed.associate { it.packageName to it.icon }, given)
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
        return combine(whereabouts, limits, focus, uninstallWanted) { where, l, f, wanted ->
            where.copy(focus = f, leftMinutes = l?.left, hasLimits = l?.any, timedApps = l?.apps, uninstallWanted = wanted)
        }
    }

    /** Every ask from any of the child's phones, newest first, each marked with its phone. */
    private fun requestsOf(kid: HomeKidIds): Flow<List<TimeRequest>> =
        combine(
            kid.phoneIds.map { phone ->
                requestRepository.observe(phone).map { list -> list.map { it.copy(childId = phone) } }.onStart { emit(emptyList()) }
            },
        ) { perPhone -> perPhone.flatMap { it }.sortedByDescending { it.createdAtMillis } }

    /** The devices whose bedtime a parent has opened for now; null until every device's asks were read. */
    private fun stayUpOf(kid: HomeKidIds): Flow<Set<String>?> =
        combine(
            kid.phoneIds.map { phone ->
                combine(requestRepository.observe(phone), tickerFlow(MINUTE_MS)) { list, _ ->
                    setOfNotNull(phone.takeIf { stayUpUntil(list, System.currentTimeMillis()) > 0L })
                }.map<Set<String>, Set<String>?> { it }.onStart { emit(null) }
            },
        ) { perPhone -> if (perPhone.any { it == null }) null else perPhone.flatMap { it.orEmpty() }.toSet() }

    /** The saved places the child reached or left lately on any device, named from that device's saved places. */
    private fun placeEventsOf(kid: HomeKidIds): Flow<List<HomeEvent>> =
        combine(
            kid.phones.map { phone ->
                combine(
                    geofenceRepository.observeRecentEvents(phone.id, RECENT_PLACE_EVENTS),
                    geofenceRepository.observeGeofences(phone.id),
                ) { events, places ->
                    val byId = places.associateBy { it.id }
                    events.mapNotNull { e ->
                        val saved = byId[e.geofenceId]
                        val place = saved?.name?.ifBlank { null } ?: e.geofenceName.ifBlank { null }
                            ?: return@mapNotNull null
                        val entered = e.transition == GeofenceTransition.ENTER
                        HomeEvent(
                            atMillis = e.timestampMillis,
                            kidKey = kid.key,
                            phoneId = phone.id,
                            title = arrivalLine(kid.name, entered, place, "", home = isHomePlace(place, saved?.icon.orEmpty())),
                            // Two devices can be in two places: say which one this was.
                            detail = if (kid.merged) phone.label else "",
                            place = true,
                        )
                    }
                }.onStart { emit(emptyList()) }
            },
        ) { perPhone -> perPhone.flatMap { it } }

    /** Apps the child tried to open today while they were blocked, from this phone's own log of those alerts. */
    private fun attemptEventsOf(kid: HomeKidIds): Flow<List<HomeEvent>> {
        val tried = BellLog.changes
            .map { BellLog.attempts(appContext, kid.phoneIds, startOfToday()).map { attemptEvent(kid.name, kid.key, it) } }
            .flowOn(Dispatchers.IO)
            .catch { emit(emptyList()) }
            .onStart { emit(emptyList()) }
        return combine(tried, iconsOf(kid)) { events, icons -> events.map { it.copy(icon = icons[it.phoneId]?.get(it.appPackage)) } }
    }

    /** The pictures of the apps on each of the child's devices; the lines they are for never wait for them. */
    private fun iconsOf(kid: HomeKidIds): Flow<Map<String, Map<String, String?>>> =
        combine(
            kid.phoneIds.map { phone ->
                appRulesRepository.observeInstalledApps(phone)
                    .map { apps -> phone to apps.associate { it.packageName to it.icon } }
                    .onStart { emit(phone to emptyMap()) }
            },
        ) { perPhone -> perPhone.toMap() }

    private fun whereaboutsOf(phone: HomePhone, fix: Fix?, places: List<Geofence>?, addresses: Map<String, String>): DeviceLive {
        val location = fix?.location ?: return DeviceLive(phone.id, phone.label)
        addressResolver.request(location.latitude, location.longitude)
        val near = addresses[addressResolver.keyOf(location.latitude, location.longitude)]
        // Until the places answer, the place this phone remembered for the child.
        val inside = if (places != null) nearestPlace(location, places) else null
        val placeName = if (places != null) inside?.name?.ifBlank { str(
            R.string.p_a_saved_place,
        ) } else DashboardMemory.place(phone.id)?.name
        val home = if (inside != null) isHomePlace(inside.name, inside.icon) else placeName?.let { isHomePlace(it, "") } == true
        // Kept for the "needs help" banner over the pages, which then says where they are without reading anything more.
        LastPlaces.remember(phone.id, placeName, near, location.timestampMillis)
        return DeviceLive(phone.id, phone.label, location, fix.remembered, placeName, home, near)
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

    /**
     * Answers [ask] of the child called [childName] where it is read: "Not now", or what one tap on
     * Allow gives in the Inbox. The answer is held for its Undo, and a note names the child.
     */
    fun answerAsk(ask: TimeRequest, childName: String, phoneId: String, allow: Boolean) =
        answers.answerWithNote(ask.childId.ifBlank { phoneId }, ask, childName, allow)

    /** The devices of the children in [keys]; [only] narrows it to those devices (empty means all of them). */
    private fun phonesOf(keys: Set<String>, only: Set<String>): List<String> =
        kids.value.filter { it.key in keys }.flatMap { it.phoneIds }.filter { only.isEmpty() || it in only }

    /**
     * Rings the devices of each child in [keys], loud even on silent, with [message]
     * on screen: all of them, or only those in [only].
     */
    fun ring(keys: Set<String>, message: String, only: Set<String> = emptySet()) {
        val phones = phonesOf(keys, only)
        Diag.info("home", "ring phones=${phones.size}")
        viewModelScope.launch { phones.forEach { deviceRepository.sendRing(it, message) } }
    }

    /** True once the child stopped, on their device, the ring that [ring] started with the same [keys] and [only]. */
    fun ringAnswered(keys: Set<String>, only: Set<String>): Flow<Boolean> = ringOver(deviceRepository, phonesOf(keys, only))

    /** Stops the ring on the devices [ring] rang with the same [keys] and [only]. [onDone] hears whether every one took it. */
    fun stopRing(keys: Set<String>, only: Set<String>, onDone: (Boolean) -> Unit) {
        val phones = phonesOf(keys, only)
        Diag.info("home", "stopRing phones=${phones.size}")
        viewModelScope.launch { onDone(stopRings(deviceRepository, phones)) }
    }

    /**
     * Gives each child in [keys] [minutes] more of [apps] now, without being asked,
     * on every device of theirs or only on [only]. A child gets an app only where
     * it has a time a day for them. "Today" shows it once the server has it;
     * [onDone] hears what was given, for [takeBack], or null when not all of it went.
     */
    internal fun giveTime(keys: Set<String>, only: Set<String>, apps: List<TimedApp>, minutes: Int, onDone: (List<Gift>?) -> Unit) {
        val gifts = giftsFor(kids.value.filter { it.key in keys }, live.value, only, apps.map { it.packageName }.toSet())
        Diag.info("home", "giveTime children=${keys.size} gifts=${gifts.size}")
        viewModelScope.launch {
            val results = gifts.map { requestRepository.give(it.phoneId, it.packageName, it.label, minutes) }
            onDone(gifts.takeIf { gifts.isNotEmpty() && results.all { it is AppResult.Success } })
        }
    }

    /** Undo of [giveTime]: takes the same [minutes] off again. [onDone] hears whether all of it went. */
    internal fun takeBack(gifts: List<Gift>, minutes: Int, onDone: (Boolean) -> Unit) {
        Diag.info("home", "takeBack gifts=${gifts.size}")
        viewModelScope.launch {
            val results = gifts.map { requestRepository.shorten(it.phoneId, it.packageName, minutes) }
            onDone(results.all { it is AppResult.Success && it.data > 0 })
        }
    }

    /**
     * Opens the apps for one more hour on the devices of [keys] that are in bedtime
     * now (or only those of them in [only]), without being asked. A device that is
     * not in bedtime gets nothing. [onDone] hears whether every one took it.
     */
    fun openAtBedtime(keys: Set<String>, only: Set<String>, onDone: (Boolean) -> Unit) {
        val phones = kids.value.filter { it.key in keys }
            .flatMap { asleepPhones(live.value[it.key]) }
            .filter { only.isEmpty() || it in only }
        Diag.info("home", "openAtBedtime phones=${phones.size}")
        viewModelScope.launch {
            val results = phones.map { requestRepository.openAtBedtime(it) }
            onDone(phones.isNotEmpty() && results.all { it is AppResult.Success })
        }
    }

    /**
     * Closes every app on every device of [keys] until [untilMillis], or opens
     * them again with 0. [words] is what to say once it is known whether every
     * device took it; when they did, the note offers Undo, which writes back
     * what each device had saved before.
     */
    fun closeApps(keys: Set<String>, untilMillis: Long, words: (Boolean) -> String) {
        val phones = phonesOf(keys, emptySet())
        Diag.info("home", "closeApps phones=${phones.size} on=${untilMillis > 0}")
        viewModelScope.launch {
            val was = closedBefore(focusRepository, phones)
            val results = phones.map { focusRepository.setClosed(it, untilMillis) }
            val ok = phones.isNotEmpty() && results.all { it is AppResult.Success }
            val back = if (ok) closeUndo(was, untilMillis) else emptyList()
            closeNote = tellClosed(words(ok), undoClose(back))
        }
    }

    /** Undo for a Close apps that changed [back]; null when there is nothing to put back. */
    private fun undoClose(back: List<ClosedWas>): (() -> Unit)? {
        if (back.isEmpty()) return null
        return { viewModelScope.launch { putClosedBack(focusRepository, back) } }
    }

    /** The note last put up with Undo. Its Undo writes through this model, so it goes when the model does. */
    private var closeNote: Long? = null

    override fun onCleared() {
        closeNote?.let(OkToasts::clear)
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

/** One app on one device that Give time adds minutes to. */
internal data class Gift(val phoneId: String, val packageName: String, val label: String)

/**
 * What Give time sends: for each child in [kids], on each of their devices (or
 * only those in [only]), every app in [packages] that has a time a day there.
 */
internal fun giftsFor(kids: List<HomeKidIds>, live: Map<String, HomeLive>, only: Set<String>, packages: Set<String>): List<Gift> =
    kids.flatMap { kid ->
        live[kid.key]?.devices.orEmpty()
            .filter { only.isEmpty() || it.phoneId in only }
            .flatMap { device ->
                device.timedApps.orEmpty().filter { it.packageName in packages }.map { Gift(device.phoneId, it.packageName, it.label) }
            }
    }

/**
 * A child's summary from their devices. The place, bedtime and time shown for
 * the child are those of the device opened for them ([shownId]), else the first.
 */
internal fun homeLive(
    shownId: String,
    devices: List<DeviceLive>,
    asks: List<TimeRequest>,
    today: List<HomeEvent>,
    stayUp: Set<String>? = null,
    computers: Set<String> = emptySet(),
): HomeLive {
    val shown = devices.firstOrNull { it.phoneId == shownId } ?: devices.firstOrNull()
    // A computer has no place: with one shown, where the child is comes from the device they carry.
    val placed = shown?.takeIf { it.phoneId !in computers } ?: devices.firstOrNull { it.phoneId !in computers }
    // A bedtime a parent opened for an hour is not on: the card says where they are and the time left again.
    val on: (DeviceLive) -> FocusNow? = { device -> shownFocus(device.focus, stayUp?.contains(device.phoneId) == true) }
    return HomeLive(
        location = placed?.location,
        remembered = placed?.remembered == true,
        place = placed?.place,
        home = placed?.home == true,
        near = placed?.near,
        // Close apps and bedtime cover every device: one that is closed shows on the card.
        focus = shown?.let(on) ?: devices.firstNotNullOfOrNull(on),
        leftMinutes = shown?.leftMinutes,
        hasLimits = shown?.hasLimits,
        timedApps = shown?.timedApps,
        uninstallWanted = shown?.uninstallWanted,
        asks = asks,
        today = today,
        devices = devices,
        stayUp = stayUp,
    )
}

/** What closes a device's apps as a card says it: a bedtime that was [opened] for an hour says nothing. */
internal fun shownFocus(focus: FocusNow?, opened: Boolean): FocusNow? =
    focus?.takeUnless { opened && it.kind == FocusKind.BEDTIME }

/**
 * The devices of a child that "one more hour" opens: in bedtime now, and not
 * already opened through it. None until both are known, and none while a parent's
 * "Close apps" is on, which a bedtime hour does not lift.
 */
internal fun asleepPhones(live: HomeLive?): List<String> {
    val opened = live?.stayUp ?: return emptyList()
    return live.devices.filter { it.focus?.kind == FocusKind.BEDTIME && it.phoneId !in opened }.map { it.phoneId }
}

/** Whether any app has a daily limit, and the minutes left today across those that do. */
internal data class Limits(val any: Boolean, val left: Int, val apps: List<TimedApp> = emptyList())

/** An app with a daily limit, and the minutes left of it today. */
internal data class TimedApp(val packageName: String, val label: String, val leftMinutes: Int, val icon: String? = null)

/** Time left today: for each app with a daily limit that isn't blocked outright, what is left of it. */
internal fun timeLeft(
    rules: List<AppRule>,
    usedToday: Map<String, Int>,
    icons: Map<String, String?> = emptyMap(),
    asks: List<TimeRequest> = emptyList(),
    nowMillis: Long = System.currentTimeMillis(),
): Limits {
    val leftOf: (AppRule) -> Int = { leftToday(it, usedToday[it.packageName] ?: 0, asks, nowMillis) }
    val limited = rules.filter { !it.blocked && it.dailyLimitMinutes != null }
    return Limits(
        any = limited.isNotEmpty(),
        left = limited.sumOf(leftOf),
        // The ones that have run out first: those are the ones a child asks about.
        apps = limited
            .map { TimedApp(it.packageName, it.appLabel.ifBlank { it.packageName }, leftOf(it), icons[it.packageName]) }
            .sortedWith(compareBy<TimedApp> { it.leftMinutes }.thenBy { it.label.lowercase() }),
    )
}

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
