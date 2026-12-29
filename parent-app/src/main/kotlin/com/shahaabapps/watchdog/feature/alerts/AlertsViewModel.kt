package com.shahaabapps.watchdog.feature.alerts

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.message.MessageRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.childlocks.PhoneHours
import com.shahaabapps.watchdog.messaging.BellLog
import com.shahaabapps.watchdog.messaging.RequestNotices
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Feed of place arrival/departure alerts for the current child. */

/** How long a one-off read may take: a failed read is retried, not answered, so it needs a limit. */
private const val ONE_READ_MS = 8_000L
@HiltViewModel
@Suppress("LongParameterList")
class AlertsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    savedStateHandle: SavedStateHandle,
    private val geofenceRepository: GeofenceRepository,
    private val requestRepository: RequestRepository,
    private val messageRepository: MessageRepository,
    private val appRulesRepository: AppRulesRepository,
    private val pendingAppsRepository: PendingAppsRepository,
    private val kids: KidDirectory,
    private val phoneHours: PhoneHours,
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
        if (all.size < 2) "" else kids.labelOf(phone).ifBlank { str(R.string.p_phone_x, all.indexOf(phone) + 1) }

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
                requestRepository.observe(phone).map { list ->
                    list.map { it.copy(childId = phone, phone = label(phone, all)) }
                }
            }) { lists -> lists.toList().flatten().sortedByDescending { it.createdAtMillis } }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** Messages home from every phone of this child, newest first. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val allMessages = phones
        .flatMapLatest { all ->
            combine(all.map { phone -> messageRepository.observe(phone).catch { emit(emptyList()) } }) { lists ->
                lists.toList().flatten()
            }
        }
        .onStart { emit(emptyList()) }

    private val _loaded = MutableStateFlow(false)

    /** Whether the feed has really been read: before that an empty list isn't "All quiet". */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    /** Asks turned down a moment ago: hidden while their Undo is on screen, sent after. */
    private val decliningIds = MutableStateFlow<Set<String>>(emptySet())
    private val declineJobs = HashMap<String, Job>()

    /** The child's pending "asks" awaiting a parent decision. */
    val pendingRequests: StateFlow<List<TimeRequest>> = combine(allRequests, decliningIds) { list, hidden ->
        list.filter { it.status == RequestStatus.PENDING && it.id !in hidden }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The child's apps on every phone (package to app), for icons and names. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val installedApps: Flow<Map<String, InstalledApp>> = phones
        .flatMapLatest { all ->
            combine(all.map { phone ->
                appRulesRepository.observeInstalledApps(phone).onStart { emit(emptyList()) }
            }) { lists -> lists.toList().flatten().associateBy { it.packageName } }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** Icons of the apps the asks and history are about (package to Base64 PNG). */
    val appIcons: StateFlow<Map<String, String>> = installedApps
        .map { apps -> apps.mapNotNull { (pkg, a) -> a.icon?.let { pkg to it } }.toMap() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Answers an ask, then clears it from the notification shade and the widget. */
    private suspend fun answer(
        phone: String,
        requestId: String,
        approved: Boolean,
        grantUntilMillis: Long,
        appPackage: String? = null,
    ): Boolean {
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

    private fun approvedMessage(request: TimeRequest, grantUntilMillis: Long): String =
        approvedText(request, grantUntilMillis, childName.value, System.currentTimeMillis())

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
            _messages.tryEmit(str(R.string.p_too_late_to_undo_that_answer_was))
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
            val current = rulesOnce(childId)
                .firstOrNull { it.packageName == request.appPackage }
            val rule = (current ?: AppRule(packageName = request.appPackage))
                .copy(
                    appLabel = current?.appLabel?.ifBlank { null } ?: request.appLabel,
                    blocked = false,
                    watchEverySeconds = watchEverySeconds,
                )
            val saved = appRulesRepository.saveAppRule(childId, rule)
            if (saved is AppResult.Success) {
                // A new app waiting for review is decided now, too.
                runCatching { pendingAppsRepository.remove(childId, request.appPackage) }
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    val app = request.appLabel.ifBlank { str(R.string.p_the_app) }
                    _messages.tryEmit(str(R.string.p_x_is_open_with_screenshots_youll, app))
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
            val current = rulesOnce(childId)
                .firstOrNull { it.packageName == request.appPackage }
            val saved = if (current != null) {
                appRulesRepository.saveAppRule(childId, current.copy(blocked = false, watchEverySeconds = 0))
            } else {
                AppResult.Success(Unit)
            }
            if (saved is AppResult.Success) {
                runCatching { pendingAppsRepository.remove(childId, request.appPackage) }
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    _messages.tryEmit(str(R.string.pb_x_is_allowed_from_now_on, request.appLabel.ifBlank { str(R.string.p_the_app) }))
                }
            } else _messages.tryEmit(FAILED)
        }
    }

    /** Remove the app's allowed/blocked hours (its limit and access stay), then approve. */
    fun liftHours(request: TimeRequest) {
        val childId = phoneOf(request)
        viewModelScope.launch {
            val current = rulesOnce(childId)
                .firstOrNull { it.packageName == request.appPackage }
            val saved = if (current != null) {
                appRulesRepository.saveAppRule(childId, current.copy(schedule = emptyList(), scheduleBlocks = false))
            } else {
                AppResult.Success(Unit)
            }
            if (saved is AppResult.Success) {
                // Hours the child added in Shield close the app too: they go with the parent's.
                phoneHours.remove(childId, request.appPackage)
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    _messages.tryEmit(str(R.string.pb_x_can_be_used_any_time_now, request.appLabel.ifBlank { str(R.string.p_the_app) }))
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
            val guard = withTimeoutOrNull(GUARD_READ_TIMEOUT_MS) { installGuardRepository.observe(childId).first() }
                ?: run { _messages.tryEmit(FAILED); return@launch }
            val saved = guardAllowing(guard, pkg)?.let { installGuardRepository.setGuard(childId, it) }
                ?: AppResult.Success(Unit)
            if (saved is AppResult.Success) {
                if (answer(childId, request.id, true, 0L, request.appPackage)) {
                    _messages.tryEmit(
                        str(
                            R.string.pb_x_can_install_x,
                            childName.value.ifBlank { str(R.string.p_your_child) },
                            request.appLabel.ifBlank { str(R.string.pb_the_app) },
                        ),
                    )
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
        // An attempt whose name couldn't be read at push time is named from the app list.
        val named = combine(attempts, installedApps.onStart { emit(emptyMap()) }) { (since, blocked), apps ->
            since to blocked.map { a -> if (a.label.isBlank()) a.copy(label = apps[a.appPackage]?.label.orEmpty()) else a }
        }
        combine(items, allRequests, named, allMessages) { places, requests, (since, blocked), messages ->
            mergeHistory(places, requests, blocked, clearedAt = since, nowMillis = System.currentTimeMillis(), messages = messages)
        }.onEach { _loaded.value = true }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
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
        ) { events, geofences -> alertItems(events, geofences) { phone -> label(phone, all) } }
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
        const val GUARD_READ_TIMEOUT_MS = 15_000L
        const val FAILED = "Couldn't send that. Check the connection and try again."

        /** Outlives the screen, so a "Not now" is still sent after leaving it. */
        val commitScope = CoroutineScope(
            SupervisorJob() + Dispatchers.Main.immediate,
        )
    }

    /** The child's rules read once, or none when the read doesn't answer in time. */
    private suspend fun rulesOnce(childId: String): List<AppRule> =
        runCatching { withTimeout(ONE_READ_MS) { appRulesRepository.observeAppRules(childId).first() } }
            .getOrDefault(emptyList())
}
