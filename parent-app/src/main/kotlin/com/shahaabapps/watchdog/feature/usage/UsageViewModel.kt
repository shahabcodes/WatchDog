package com.shahaabapps.watchdog.feature.usage

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.childlock.ChildLockRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.request.observeActiveGrants
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.watchdog.feature.watch.LocalWatchStore
import com.shahaabapps.watchdog.feature.watch.WatchShotSync
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class AppSort(val label: String) {
    USED("Used time"),
    NAME("Name"),
    INSTALLED("Installed on"),
}

/** Which apps the list shows. */
enum class AppFilter(val label: String) {
    ALL("All apps"),
    /** A daily limit or set times (not blocked outright). */
    RESTRICTED("Has limits"),
    BLOCKED("Blocked"),
    SUPERVISED("Supervised"),
}

/**
 * One app row: the app, today's usage minutes, and its rule (if any). [newApp]: just
 * installed and awaiting review, so Shield blocks it ([newAppsBlocked]) or
 * supervises it until the parent decides.
 */
data class AppRow(
    val app: InstalledApp,
    val minutes: Int,
    val rule: AppRule?,
    val newApp: Boolean = false,
    val newAppsBlocked: Boolean = false,
    /** Today's usage has arrived; until then [minutes] is 0 and shown as "–", not "Not used". */
    val usageKnown: Boolean = true,
) {
    /** Awaiting review with no rule of its own yet. */
    val reviewing: Boolean get() = rule == null && newApp
    val blocked: Boolean get() = rule?.blocked == true || (reviewing && newAppsBlocked)
    val supervised: Boolean get() = !blocked && (rule?.watched == true || reviewing)
    /** A daily limit or allowed / blocked hours (not blocked outright). */
    val restricted: Boolean get() = !blocked && rule != null && (rule.dailyLimitMinutes != null || rule.schedule.isNotEmpty())
}

data class UsageUiState(
    /** The app list hasn't arrived yet (the rest fills in as it comes). */
    val loading: Boolean = true,
    /** Today's usage hasn't arrived yet: no total to show (it was a made-up "0m"). */
    val usageLoading: Boolean = true,
    val totalMinutes: Int = 0,
    val query: String = "",
    val sort: AppSort = AppSort.USED,
    val filter: AppFilter = AppFilter.ALL,
    val rows: List<AppRow> = emptyList(),
    /** How many apps are watched, and their screenshots on this phone from today. */
    val watchedApps: Int = 0,
    val watchShotsToday: Int = 0,
)

/** A snackbar after a rule change: what happened, and how to take it back (if it can be). */
class RuleNotice(val message: String, val undo: (() -> Unit)? = null)

// Injected by Hilt: one parameter per repository the Apps tab reads; bundling
// them into a holder would only hide what the screen depends on.
@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UsageViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    usageRepository: UsageRepository,
    private val appRulesRepository: AppRulesRepository,
    private val pendingAppsRepository: PendingAppsRepository,
    protectionRepository: ProtectionRepository,
    watchShotSync: WatchShotSync,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val requestRepository: RequestRepository,
    childDay: ChildDay,
    childRepository: ChildRepository,
    private val childLockRepository: ChildLockRepository,
    private val kids: KidDirectory,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(AppSort.USED)
    private val filter = MutableStateFlow(AppFilter.ALL)
    /** Today's watched-app screenshots stored on this phone; refreshed as new ones arrive. */
    private val shotsToday = MutableStateFlow(0)

    /** Whose apps these are: shown in the title and the rule sheet so a rule isn't set on the wrong child. */
    val child: StateFlow<ChildLabel?> = childRepository.observeChild(childId)
        .map { it?.toChildLabel() }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _notices = Channel<RuleNotice>(Channel.BUFFERED)
    /** Rule saves report here (a snackbar) instead of the full-screen celebration. */
    val notices: Flow<RuleNotice> = _notices.receiveAsFlow()

    private fun notify(message: String, undo: (() -> Unit)? = null) {
        _notices.trySend(RuleNotice(message, undo))
    }

    private val whoName: String get() = child.value?.name ?: "your child"
    private val couldNotSave = "Couldn't save. Check your connection and try again."

    init {
        countShotsToday()
        viewModelScope.launch { watchShotSync.run(childId) { countShotsToday() } }
    }

    private fun countShotsToday() {
        viewModelScope.launch(Dispatchers.IO) {
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val uid = authRepository.currentUserIdOrNull() ?: return@launch
            shotsToday.value = LocalWatchStore
                .list(context, uid, childId).count { it.capturedAtMillis >= start && it.file != null }
        }
    }

    /**
     * The restrictions added on the child's phones that belong in an app's rule
     * ([ChildLocks.inRule]), each with the phone it's on. They show as the rule's
     * own switches, and saving or removing the rule removes them.
     */
    private val phoneLocks: StateFlow<List<Pair<String, ChildLock>>> = flow { emit(kids.phonesOf(childId)) }
        .flatMapLatest { phones ->
            combine(
                phones.map { phone ->
                    childLockRepository.observe(phone).onStart { emit(emptyList()) }
                        .map { list -> list.filter(ChildLocks::inRule).map { phone to it } }
                },
            ) { lists -> lists.toList().flatten() }
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The parent's rules with the phones' own restrictions switched on in them. */
    private val shownRules: Flow<List<AppRule>> =
        combine(appRulesRepository.observeAppRules(childId), phoneLocks) { rules, locks ->
            ChildLocks.shownRules(rules, locks.map { it.second })
        }

    /**
     * Removes the phones' restrictions that [packageName]'s rule stands for: the
     * rule just saved (or removed) is now the only word on them.
     */
    private suspend fun removePhoneLocks(packageName: String) {
        phoneLocks.value.filter { it.second.packageName == packageName }
            .forEach { (phone, lock) -> childLockRepository.remove(phone, lock.id) }
    }

    /** When this screen began loading, for the first-answer timings in diagnostics. */
    private val openedAt = SystemClock.elapsedRealtime()

    /**
     * [this] with null first and the first answer's time logged. Each stream fills in
     * on its own: the list had waited for the slowest of six.
     */
    private fun <T> Flow<T>.filling(name: String): Flow<T?> {
        var logged = false
        return map<T, T?> { value ->
            if (!logged) {
                logged = true
                Diag.info("timing", "apps tab $name first answer after ${SystemClock.elapsedRealtime() - openedAt}ms")
            }
            value
        }.onStart { emit(null) }
    }

    val uiState: StateFlow<UsageUiState> = combine(
        childDay.today(childId).flatMapLatest { usageRepository.observeUsage(childId, it.toString()) }.filling("usage"),
        appRulesRepository.observeInstalledApps(childId).filling("apps"),
        combine(
            shownRules.filling("rules"),
            pendingAppsRepository.observe(childId).filling("review"),
            protectionRepository.observe(childId).filling("protection"),
        ) { r, p, prot -> Triple(r.orEmpty(), p.orEmpty(), prot?.let { it.blockNewApps && it.newAppsBlocked } == true) },
        combine(query, filter) { a, b -> a to b },
        combine(sort, shotsToday) { a, b -> a to b },
    ) { usageOrNull, appsOrNull, (rules, pending, newAppsBlocked), (q, selectedFilter), (selectedSort, todayShots) ->
        if (appsOrNull == null) return@combine UsageUiState(query = q, sort = selectedSort, filter = selectedFilter)
        val apps: List<InstalledApp> = appsOrNull
        val usage = usageOrNull.orEmpty()
        val rulesByPackage = rules.associateBy { it.packageName }
        val newApps = pending.map { it.packageName }.toSet()
        val total = apps.sumOf { usage[it.packageName] ?: 0 }
        val allRows = apps.map { app ->
            AppRow(
                app = app,
                minutes = usage[app.packageName] ?: 0,
                rule = rulesByPackage[app.packageName],
                newApp = app.packageName in newApps,
                newAppsBlocked = newAppsBlocked,
                usageKnown = usageOrNull != null,
            )
        }
        var rows = when (selectedFilter) {
            AppFilter.ALL -> allRows
            AppFilter.RESTRICTED -> allRows.filter { it.restricted }
            AppFilter.BLOCKED -> allRows.filter { it.blocked }
            AppFilter.SUPERVISED -> allRows.filter { it.supervised }
        }
        if (q.isNotBlank()) {
            rows = rows.filter { it.app.label.contains(q, ignoreCase = true) }
        }
        rows = when (selectedSort) {
            AppSort.USED -> rows.sortedWith(compareByDescending<AppRow> { it.minutes }.thenBy { it.app.label.lowercase() })
            AppSort.NAME -> rows.sortedBy { it.app.label.lowercase() }
            AppSort.INSTALLED -> rows.sortedByDescending { it.app.installedAtMillis }
        }
        UsageUiState(
            loading = false,
            usageLoading = usageOrNull == null,
            totalMinutes = total,
            query = q,
            sort = selectedSort,
            filter = selectedFilter,
            rows = rows,
            watchedApps = allRows.count { it.supervised },
            watchShotsToday = todayShots,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UsageUiState())

    /**
     * Apps the parent let through for now (an approved ask still running), by
     * package, to when. The list said "Blocked" right after approving.
     */
    val allowedUntil: StateFlow<Map<String, Long>> =
        requestRepository.observeActiveGrants(childId)
            .catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The child's pending "remove the set hours" asks, by app package. */
    val hoursAsks: StateFlow<Map<String, TimeRequest>> =
        requestRepository.observe(childId)
            .map { list ->
                list.filter {
                    it.status == RequestStatus.PENDING &&
                        it.kind == RequestKind.LIFT_HOURS && it.appPackage.isNotBlank()
                }.associateBy { it.appPackage }
            }
            .catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Approve the child's ask: the app keeps its rule but loses its hours. */
    fun liftHours(request: TimeRequest) {
        viewModelScope.launch {
            val current = runCatching { appRulesRepository.observeAppRules(childId).first() }.getOrDefault(emptyList())
                .firstOrNull { it.packageName == request.appPackage }
            val saved = if (current != null) {
                appRulesRepository.saveAppRule(childId, current.copy(schedule = emptyList(), scheduleBlocks = false))
            } else {
                AppResult.Success(Unit)
            }
            if (saved is AppResult.Success) {
                requestRepository.respond(childId, request.id, true, 0L)
                val app = current?.appLabel?.ifBlank { null } ?: request.appPackage
                notify("Set times removed from $app for $whoName")
            } else {
                notify(couldNotSave)
            }
        }
    }

    /** Keep the hours: decline the child's ask. */
    fun declineHoursAsk(request: TimeRequest) {
        viewModelScope.launch { requestRepository.respond(childId, request.id, false, 0L) }
    }

    fun setQuery(value: String) { query.value = value }
    fun setSort(value: AppSort) { sort.value = value }
    fun setFilter(value: AppFilter) { filter.value = value }

    fun saveRule(
        app: InstalledApp,
        dailyLimitMinutes: Int?,
        blocked: Boolean,
        schedule: List<TimeWindow>,
        watchEverySeconds: Int,
        /** [schedule] holds blocked hours, not allowed hours. */
        scheduleBlocks: Boolean = false,
        /** The app may not run in a floating player. */
        noFloating: Boolean = false,
        /** Shield checks the app's screen for explicit pictures. */
        checkPictures: Boolean = false,
        /** With [checkPictures]: how readily a picture counts, and minutes the app then stays closed. */
        pictureLevel: Int = PictureCheck.EXPLICIT,
        pictureHoldMinutes: Int = PictureCheck.DEFAULT_HOLD,
        /** Shield closes the app while it hides its screen (a private tab). */
        closeWhenHidden: Boolean = false,
        /** A new app awaiting review: the saved rule is the parent's decision. */
        clearReview: Boolean = false,
    ) {
        val rule = AppRule(
            packageName = app.packageName,
            appLabel = app.label,
            dailyLimitMinutes = dailyLimitMinutes,
            blocked = blocked,
            schedule = schedule,
            watchEverySeconds = watchEverySeconds,
            scheduleBlocks = scheduleBlocks,
            noFloating = noFloating,
            checkPictures = checkPictures,
            pictureLevel = if (checkPictures) PictureCheck.level(pictureLevel) else PictureCheck.EXPLICIT,
            pictureHoldMinutes = if (checkPictures) PictureCheck.hold(pictureHoldMinutes) else PictureCheck.DEFAULT_HOLD,
            closeWhenHidden = closeWhenHidden,
        )
        // What was there before, so Undo can put it back.
        val previous = uiState.value.rows.firstOrNull { it.app.packageName == app.packageName }?.rule
        viewModelScope.launch {
            val saved = appRulesRepository.saveAppRule(childId, rule)
            if (saved is AppResult.Success) removePhoneLocks(app.packageName)
            if (clearReview && saved is AppResult.Success) {
                pendingAppsRepository.remove(childId, app.packageName)
            }
            // Hours removed by hand (or the app blocked/limited without hours):
            // a waiting "remove the hours" ask is answered yes.
            if (schedule.isEmpty() && saved is AppResult.Success) {
                hoursAsks.value[app.packageName]?.let { requestRepository.respond(childId, it.id, true, 0L) }
            }
            if (saved is AppResult.Success) {
                notify(ruleSavedMessage(app.label, rule, child.value?.name)) { restore(app.packageName, previous) }
            } else {
                notify(couldNotSave)
            }
        }
    }

    /** Undo: put back the rule that was there before (or none). */
    private fun restore(packageName: String, previous: AppRule?) {
        viewModelScope.launch {
            if (previous != null) {
                appRulesRepository.saveAppRule(childId, previous)
            } else {
                appRulesRepository.deleteAppRule(childId, packageName)
            }
        }
    }

    fun clearRule(packageName: String) {
        val previous = uiState.value.rows.firstOrNull { it.app.packageName == packageName }?.rule
        viewModelScope.launch {
            val removed = appRulesRepository.deleteAppRule(childId, packageName)
            if (removed is AppResult.Success) {
                removePhoneLocks(packageName)
                val app = previous?.appLabel?.ifBlank { null } ?: packageName
                val undo: (() -> Unit)? = previous?.let { rule -> { restore(packageName, rule) } }
                notify("Rule removed from $app for $whoName", undo)
            } else {
                notify(couldNotSave)
            }
        }
    }
}
