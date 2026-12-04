package com.shahaabapps.watchdog.feature.alerts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.GeofenceEvent
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import android.content.Context
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.watchdog.messaging.BellLog
import com.shahaabapps.watchdog.messaging.RequestNotices
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One alert row: the raw event plus the resolved place name and whether that
 * place is a currently-saved location (so unknown places read differently).
 */
data class AlertItem(
    val event: GeofenceEvent,
    val placeName: String?,
    val known: Boolean,
    /** Which of the child's phones it came from ("" when the child has one phone). */
    val phone: String = "",
)

/** How far back answered asks stay in the bell. */
internal const val HISTORY_MS = 7 * 24 * 60 * 60 * 1000L

/**
 * The bell's history, newest first: place alerts, asks already answered in the
 * last week (and since "Clear all" at [clearedAt]), and blocked-app attempts.
 */
internal fun mergeHistory(
    places: List<AlertItem>,
    requests: List<TimeRequest>,
    blocked: List<BellLog.Attempt>,
    clearedAt: Long,
    nowMillis: Long,
): List<FeedRow> {
    val weekAgo = nowMillis - HISTORY_MS
    val answered = requests.filter {
        it.status != RequestStatus.PENDING && it.respondedAtMillis > maxOf(clearedAt, weekAgo)
    }
    return (places.map { FeedRow.Place(it) } + answered.map { FeedRow.Answered(it) } + blocked.map { FeedRow.Blocked(it) })
        .sortedByDescending { it.atMillis }
}

/** One row of the bell's history (place alerts, answered asks, blocked apps), newest first. */
sealed interface FeedRow {
    val atMillis: Long
    val key: String

    data class Place(val item: AlertItem) : FeedRow {
        override val atMillis get() = item.event.timestampMillis
        override val key get() = "p:${item.event.id}:${item.event.timestampMillis}"
    }

    /** An ask that was approved or turned down ("Not now"). */
    data class Answered(val request: TimeRequest) : FeedRow {
        override val atMillis get() = request.respondedAtMillis
        override val key get() = "r:${request.childId}:${request.id}"
    }

    /** "Leo tried to open Chrome". */
    data class Blocked(val attempt: BellLog.Attempt) : FeedRow {
        override val atMillis get() = attempt.atMillis
        override val key get() = "b:${attempt.childId}:${attempt.appPackage}:${attempt.atMillis}"
    }
}

/** Feed of place arrival/departure alerts for the current child. */
@HiltViewModel
class AlertsViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: Context,
    savedStateHandle: SavedStateHandle,
    private val geofenceRepository: GeofenceRepository,
    private val requestRepository: RequestRepository,
    private val appRulesRepository: AppRulesRepository,
    private val pendingAppsRepository: PendingAppsRepository,
    private val kids: KidDirectory,
    private val installGuardRepository: InstallGuardRepository,
    childRepository: ChildRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    private val child = childRepository.observeChild(childId)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** The child's name, for "Leo is asking…" ("" until known). */
    val childName: StateFlow<String> = child
        .map { it?.profile?.name.orEmpty().trim() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** Seeds the child's avatar colour, the same as on every other screen. */
    val childKey: StateFlow<String> = child
        .map { it?.kidKey ?: childId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), childId)

    /** Short messages after an answer ("Leo can use YouTube for 30 min"), or a failure. */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    /** Every phone of this child (this one first): the feed shows all of them. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val phones: Flow<List<String>> = flow {
        emit(kids.phonesOf(childId))
        kids.kids.collect { map -> emit(listOf(childId) + map[childId]?.phones.orEmpty().filter { it != childId }) }
    }.distinctUntilChanged()

    private fun label(phone: String, all: List<String>): String =
        if (all.size < 2) "" else kids.labelOf(phone).ifBlank { "Phone ${all.indexOf(phone) + 1}" }

    /** The phone a request came from. */
    private fun phoneOf(request: TimeRequest): String = request.childId.ifBlank { childId }

    /** Deep-link target from a notification: which request, and a pre-chosen action. */
    val initialRequestId: String? = savedStateHandle.get<String>("requestId")?.ifBlank { null }
    val initialAction: String = savedStateHandle.get<String>("action") ?: "VIEW"

    /** Every recent ask of this child (all phones), newest first. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val allRequests = phones
        .flatMapLatest { all ->
            combine(all.map { phone ->
                requestRepository.observe(phone, 30).map { list ->
                    list.map { it.copy(childId = phone, phone = label(phone, all)) }
                }
            }) { lists -> lists.toList().flatten().sortedByDescending { it.createdAtMillis } }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** Asks turned down a moment ago: hidden while their Undo is on screen, sent after. */
    private val decliningIds = MutableStateFlow<Set<String>>(emptySet())
    private val declineJobs = HashMap<String, Job>()

    /** The child's pending "asks" awaiting a parent decision. */
    val pendingRequests: StateFlow<List<TimeRequest>> = combine(allRequests, decliningIds) { list, hidden ->
        list.filter { it.status == RequestStatus.PENDING && it.id !in hidden }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Icons of the apps the asks are about (package to Base64 PNG), from the child's app list. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val appIcons: StateFlow<Map<String, String>> = phones
        .flatMapLatest { all ->
            combine(all.map { phone ->
                appRulesRepository.observeInstalledApps(phone)
                    .map { apps -> apps.mapNotNull { a -> a.icon?.let { a.packageName to it } } }
                    .onStart { emit(emptyList()) }
            }) { lists -> lists.toList().flatten().toMap() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Answers an ask, then clears it from the notification shade and the widget. */
    private suspend fun answer(phone: String, requestId: String, approved: Boolean, grantUntilMillis: Long, appPackage: String? = null): Boolean {
        val r = requestRepository.respond(phone, requestId, approved, grantUntilMillis)
        if (r is AppResult.Success) {
            RequestNotices.answered(appContext, requestId, phone, appPackage)
            return true
        }
        _messages.tryEmit(FAILED)
        return false
    }

    private fun requestOf(requestId: String): TimeRequest? = pendingRequests.value.firstOrNull { it.id == requestId }

    /** Approve for a while: until [grantUntilMillis] (0: the child's default window). */
    fun respond(requestId: String, approved: Boolean, grantUntilMillis: Long = 0L) {
        val request = requestOf(requestId)
        val phone = request?.childId?.ifBlank { null } ?: childId
        viewModelScope.launch {
            if (answer(phone, requestId, approved, grantUntilMillis, request?.appPackage) && approved && request != null) {
                _messages.tryEmit(approvedMessage(request, grantUntilMillis))
            }
        }
    }

    private fun approvedMessage(request: TimeRequest, grantUntilMillis: Long): String {
        val who = childName.value.ifBlank { "Your child" }
        val what = request.appLabel.ifBlank { null }
        val until = if (grantUntilMillis > 0) {
            val mins = ((grantUntilMillis - System.currentTimeMillis() + 30_000L) / 60_000L).toInt()
            if (mins in 1..240) "for ${com.shahaabapps.watchdog.messaging.AskText.duration(mins)}"
            else "until " + Instant.ofEpochMilli(grantUntilMillis).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
        } else null
        return when {
            request.kind == RequestKind.EXTEND_BEDTIME ->
                "Approved: $who can stay up" + (until?.let { " $it" } ?: " later")
            what != null -> "Approved: $who can use $what" + (until?.let { " $it" } ?: "")
            else -> "Approved for $who" + (until?.let { " $it" } ?: "")
        }
    }

    /**
     * "Not now": the ask leaves the list at once, but is only sent after
     * [UNDO_MS], so Undo can take it back before the child ever hears of it. It
     * runs outside this screen's scope, so leaving the screen still sends it.
     */
    fun notNow(request: TimeRequest) {
        val phone = request.childId.ifBlank { childId }
        decliningIds.value = decliningIds.value + request.id
        declineJobs[request.id]?.cancel()
        declineJobs[request.id] = commitScope.launch {
            delay(UNDO_MS)
            declineJobs.remove(request.id)
            answer(phone, request.id, false, 0L, request.appPackage)
            decliningIds.value = decliningIds.value - request.id
        }
    }

    /** Takes back a "Not now" whose answer hasn't been sent yet. */
    fun undoNotNow(requestId: String) {
        val job = declineJobs.remove(requestId)
        if (job == null) {
            // Already sent (the snackbar can stay up longer with TalkBack on).
            _messages.tryEmit("Too late to undo: that answer was already sent")
            return
        }
        job.cancel()
        decliningIds.value = decliningIds.value - requestId
    }

    /**
     * Approve supervised access: the app becomes Supervised (unblocked, a screenshot
     * every [watchEverySeconds]); its limit and hours are kept. The rule is saved
     * before the approval, so Shield reopens the app with the new rule in place.
     */
    fun approveSupervised(request: TimeRequest, watchEverySeconds: Int) {
        val childId = phoneOf(request)
        viewModelScope.launch {
            val current = runCatching { appRulesRepository.observeAppRules(childId).first() }.getOrDefault(emptyList())
                .firstOrNull { it.packageName == request.appPackage }
            val rule = (current ?: AppRule(packageName = request.appPackage))
                .copy(appLabel = current?.appLabel?.ifBlank { null } ?: request.appLabel, blocked = false, watchEverySeconds = watchEverySeconds)
            val saved = appRulesRepository.saveAppRule(childId, rule)
            if (saved is AppResult.Success) {
                // A new app waiting for review is decided now, too.
                runCatching { pendingAppsRepository.remove(childId, request.appPackage) }
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    _messages.tryEmit("${request.appLabel.ifBlank { "The app" }} is Supervised: you'll get screenshots while it's in use")
                }
            } else _messages.tryEmit(FAILED)
        }
    }

    /**
     * Allow the app for good: unblocked and no screenshots, keeping any daily limit
     * or hours. A new app waiting for review is cleared from review, which allows it.
     */
    fun approveAlways(request: TimeRequest) {
        val childId = phoneOf(request)
        viewModelScope.launch {
            val current = runCatching { appRulesRepository.observeAppRules(childId).first() }.getOrDefault(emptyList())
                .firstOrNull { it.packageName == request.appPackage }
            val saved = if (current != null) {
                appRulesRepository.saveAppRule(childId, current.copy(blocked = false, watchEverySeconds = 0))
            } else {
                AppResult.Success(Unit)
            }
            if (saved is AppResult.Success) {
                runCatching { pendingAppsRepository.remove(childId, request.appPackage) }
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    _messages.tryEmit("${request.appLabel.ifBlank { "The app" }} is allowed from now on")
                }
            } else _messages.tryEmit(FAILED)
        }
    }

    /** Remove the app's allowed/blocked hours (its limit and access stay), then approve. */
    fun liftHours(request: TimeRequest) {
        val childId = phoneOf(request)
        viewModelScope.launch {
            val current = runCatching { appRulesRepository.observeAppRules(childId).first() }.getOrDefault(emptyList())
                .firstOrNull { it.packageName == request.appPackage }
            val saved = if (current != null) {
                appRulesRepository.saveAppRule(childId, current.copy(schedule = emptyList(), scheduleBlocks = false))
            } else {
                AppResult.Success(Unit)
            }
            if (saved is AppResult.Success) {
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    _messages.tryEmit("${request.appLabel.ifBlank { "The app" }} can be used at any time now")
                }
            } else _messages.tryEmit(FAILED)
        }
    }

    /**
     * Approves an ask to install a sideloaded app: the install guard stops blocking
     * it (added to the allowed list, or taken off the blocked one) on every phone.
     */
    fun allowInstall(request: TimeRequest) {
        val childId = phoneOf(request)
        val pkg = request.appPackage
        viewModelScope.launch {
            val guard = withTimeoutOrNull(15_000) { installGuardRepository.observe(childId).first() }
                ?: run { _messages.tryEmit(FAILED); return@launch }
            val saved = when {
                pkg.isBlank() || !guard.blocks(pkg) -> AppResult.Success(Unit)
                guard.allowlist -> installGuardRepository.setGuard(childId, guard.copy(packages = guard.packages + pkg))
                else -> installGuardRepository.setGuard(childId, guard.copy(packages = guard.packages - pkg))
            }
            if (saved is AppResult.Success) {
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    _messages.tryEmit("${childName.value.ifBlank { "Your child" }} can install ${request.appLabel.ifBlank { "the app" }}")
                }
            } else _messages.tryEmit(FAILED)
        }
    }

    /**
     * The bell's history: place alerts, asks already answered (what was decided
     * and when) and blocked-app attempts, newest first, since the last "Clear all".
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val history: StateFlow<List<FeedRow>> by lazy {
        val attempts = phones.flatMapLatest { all ->
            BellLog.changes.map {
                val since = BellLog.clearedAt(appContext, childId)
                since to BellLog.attempts(appContext, all, since)
            }
        }
        combine(items, allRequests, attempts) { places, requests, (since, blocked) ->
            mergeHistory(places, requests, blocked, clearedAt = since, nowMillis = System.currentTimeMillis())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    }

    // Join events with the current geofences so each alert shows the saved
    // place's name, and so an event whose place no longer exists (or never had
    // one) is marked unknown.
    @OptIn(ExperimentalCoroutinesApi::class)
    val items: StateFlow<List<AlertItem>> = phones.flatMapLatest { all ->
        // Places are shared by the child's phones, so this phone's list names them.
        combine(
            combine(all.map { phone ->
                geofenceRepository.observeRecentEvents(phone, 50L).map { list -> list.map { phone to it } }
            }) { lists -> lists.toList().flatten() },
            geofenceRepository.observeGeofences(childId),
        ) { events, geofences ->
            val byId = geofences.associateBy { it.id }
            events.sortedByDescending { it.second.timestampMillis }.take(80).map { (phone, e) ->
                val saved = byId[e.geofenceId]
                val name = saved?.name?.ifBlank { null } ?: e.geofenceName.ifBlank { null }
                AlertItem(event = e, placeName = name, known = saved != null || e.geofenceName.isNotBlank(), phone = label(phone, all))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Clears the whole notifications feed for this child (every phone). Answered
     * asks stay on record for the child, so they're only hidden from here.
     */
    fun clearAll() {
        BellLog.markCleared(appContext, childId)
        viewModelScope.launch { kids.phonesOf(childId).forEach { geofenceRepository.clearEvents(it) } }
    }

    private companion object {
        const val UNDO_MS = 5_000L
        const val FAILED = "Couldn't send that. Check the connection and try again."

        /** Outlives the screen, so a "Not now" is still sent after leaving it. */
        val commitScope = CoroutineScope(
            SupervisorJob() + Dispatchers.Main.immediate,
        )
    }
}
