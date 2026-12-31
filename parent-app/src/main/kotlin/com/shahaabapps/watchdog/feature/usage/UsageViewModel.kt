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
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** A note after a rule change: what happened, and how to take it back (if it can be). */
class RuleNotice(val message: String, val undo: (() -> Unit)? = null)

// Injected by Hilt: one parameter per repository the Apps tab reads; bundling
// them into a holder would only hide what the screen depends on.

/** How long a one-off read may take: a failed read is retried, not answered, so it needs a limit. */
private const val ONE_READ_MS = 8_000L

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UsageViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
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
    private val _shotsTodayByApp = MutableStateFlow<Map<String, Int>?>(null)

    /** Today's screenshots kept on this phone, counted per app (by package); null until they have been counted. */
    val shotsTodayByApp: StateFlow<Map<String, Int>?> = _shotsTodayByApp

    /** Whose apps these are: shown in the title and the rule page so a rule isn't set on the wrong child. */
    val child: StateFlow<ChildLabel?> = childRepository.observeChild(childId)
        .map { it?.toChildLabel() }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _notices = Channel<RuleNotice>(Channel.BUFFERED)
    /** Rule saves report here (a note over the page) instead of the full-screen celebration. */
    val notices: Flow<RuleNotice> = _notices.receiveAsFlow()

    private fun notify(message: String, undo: (() -> Unit)? = null) {
        _notices.trySend(RuleNotice(message, undo))
    }

    private val whoName: String get() = child.value?.name ?: str(R.string.pa_your_child)
    private val couldNotSave = str(R.string.p_couldnt_save_check_your_connection)

    init {
        countShotsToday()
    }

    private fun countShotsToday() {
        viewModelScope.launch(Dispatchers.IO) {
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val uid = authRepository.currentUserIdOrNull() ?: return@launch
            val today = LocalWatchStore.list(context, uid, childId).filter { it.capturedAtMillis >= start && it.file != null }
            shotsToday.value = today.size
            _shotsTodayByApp.value = today.groupingBy { it.packageName }.eachCount()
        }
    }

    /**
     * The restrictions added on the child's phones that belong in an app's rule
     * ([ChildLocks.inRule]), each with the phone it's on. They show as the rule's
     * own switches, and saving or removing the rule removes them. Null until every
     * phone's list has really arrived: "not loaded" must not read as "none", or a
     * rule opened too soon would show (and save) without them.
     */
    private val phoneLocks: StateFlow<List<Pair<String, ChildLock>>?> = flow { emit(kids.phonesOf(childId)) }
        .flatMapLatest { phones ->
            combine(
                phones.map { phone ->
                    childLockRepository.observe(phone).map { list -> list.filter(ChildLocks::onAppPage).map { phone to it } }
                },
            ) { lists -> lists.toList().flatten() }
        }
        .map<List<Pair<String, ChildLock>>, List<Pair<String, ChildLock>>?> { it }
        // A failed read leaves them not loaded (the rule page waits) rather than "none".
        .catch { Diag.warn("apps", "phone restrictions read failed child=$childId", it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * The parent's rules with the phones' own restrictions switched on in them.
     * Emits only once both have loaded.
     */
    private val shownRules: Flow<List<AppRule>> =
        combine(appRulesRepository.observeAppRules(childId), phoneLocks.filterNotNull()) { rules, locks ->
            ChildLocks.shownRules(rules, locks.map { it.second })
        }

    /**
     * Removes the phones' restrictions that [packageName]'s rule stands for: the
     * rule just saved (or removed) is now the only word on them.
     */
    private suspend fun removePhoneLocks(packageName: String, which: (ChildLock) -> Boolean = ChildLocks::inRule) {
        phoneLocks.value.orEmpty().filter { it.second.packageName == packageName && which(it.second) }
            .forEach { (phone, lock) -> childLockRepository.remove(phone, lock.id) }
    }

    /**
     * Removes the set hours the child added to [packageName] in Shield. The
     * parent's own rule stays as it is. A waiting "remove the set hours" ask is
     * answered yes when no hours are left on the app.
     */
    fun removePhoneHours(packageName: String) {
        viewModelScope.launch {
            removePhoneLocks(packageName, ChildLocks::setHours)
            val rule = data.value.ruleOf(packageName)
            if (rule?.schedule.isNullOrEmpty()) {
                hoursAsks.value[packageName]?.let { requestRepository.respond(childId, it.id, true, 0L) }
            }
            val app = rule?.appLabel?.ifBlank { null } ?: packageName
            notify(str(R.string.p_hours_added_on_the_phone_removed, app, whoName))
        }
    }

    /** When this screen began loading, for the first-answer timings in diagnostics. */
    private val openedAt = SystemClock.elapsedRealtime()

    /**
     * [this] with null until its first answer (whose time is logged). Each stream
     * fills in on its own: the list had waited for the slowest of six. Collected
     * again (the tab comes back after a while), it starts from its last answer
     * instead of from "not loaded".
     */
    private fun <T : Any> Flow<T>.filling(name: String): Flow<T?> {
        var last: T? = null
        return map<T, T?> { value ->
            if (last == null) {
                Diag.info("timing", "apps tab $name first answer after ${SystemClock.elapsedRealtime() - openedAt}ms")
            }
            last = value
            value
        }.onStart { emit(last) }
    }

    /** Everything the tab reads, each part null until it has really arrived. */
    private val data: StateFlow<AppsData> = combine(
        childDay.today(childId).flatMapLatest { usageRepository.observeUsage(childId, it.toString()) }.filling("usage"),
        appRulesRepository.observeInstalledApps(childId).filling("apps"),
        shownRules.filling("rules"),
        pendingAppsRepository.observe(childId).map { list -> list.map { it.packageName }.toSet() }.filling("review"),
        protectionRepository.observe(childId).map { it.blockNewApps && it.newAppsBlocked }.filling("protection"),
    ) { usage, apps, rules, pending, newAppsBlocked -> AppsData(usage, apps, rules, pending, newAppsBlocked) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), AppsData())

    init {
        // Screenshots come down after the list has what it shows (or a short wait),
        // so nothing the tab opens with queues behind megabytes of pictures.
        viewModelScope.launch {
            withTimeoutOrNull(SHOTS_WAIT_MS) { data.first { it.rulesLoaded && it.apps != null } }
            watchShotSync.run(childId) { countShotsToday() }
        }
    }

    val uiState: StateFlow<UsageUiState> = combine(
        data,
        combine(query, filter, sort) { q, f, s -> ListChoice(q, f, s) },
        shotsToday,
    ) { loaded, choice, todayShots -> usageUiState(loaded, choice, todayShots) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), UsageUiState())

    /** The app whose rule page is open, kept across a restart of the app. */
    private val editingApp: StateFlow<String?> = savedStateHandle.getStateFlow(KEY_EDITING_APP, null)

    /** True from the moment a rule page is asked for until it is closed. */
    val rulePageOpen: Boolean get() = editingApp.value != null

    /**
     * The open rule page (null: none). It stays [RulePageState.Loading] until the
     * rules and the phone's own restrictions have loaded: opened sooner, it showed
     * "Allowed, no limit" for an app with a rule, and saving wrote that over it.
     */
    internal val rulePage: StateFlow<RulePageState?> = combine(editingApp, data) { pkg, loaded -> rulePageState(pkg, loaded) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), rulePageState(editingApp.value, AppsData()))

    /** Opens [packageName]'s rule page. */
    fun openRule(packageName: String) { savedStateHandle[KEY_EDITING_APP] = packageName }

    fun closeRule() { savedStateHandle[KEY_EDITING_APP] = null }

    /**
     * Fifteen more minutes of [app] today, without being asked: the same gift as
     * Give time on Home. The note over the app's page says whether it went through, and offers Undo.
     */
    internal fun giveNow(app: InstalledApp) {
        viewModelScope.launch {
            val label = app.label.ifBlank { app.packageName }
            val given = requestRepository.give(childId, app.packageName, label, GIVE_NOW_MINUTES) is AppResult.Success
            if (given) {
                notify(str(R.string.qs_15_minutes_given_to_x, whoName)) { takeBackGift(app.packageName) }
            } else {
                notify(str(R.string.py_couldnt_give_the_time))
            }
        }
    }

    /** Undo after "15 minutes now": the same minutes come off the app's extra time again. */
    private fun takeBackGift(packageName: String) {
        viewModelScope.launch {
            val taken = (requestRepository.shorten(childId, packageName, GIVE_NOW_MINUTES) as? AppResult.Success)?.data ?: 0
            notify(str(if (taken > 0) R.string.pw_put_back else R.string.p_that_didnt_go_through_try_again))
        }
    }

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
            val current = runCatching { withTimeout(ONE_READ_MS) { appRulesRepository.observeAppRules(childId).first() } }
                .getOrDefault(emptyList())
                .firstOrNull { it.packageName == request.appPackage }
            val saved = if (current != null) {
                appRulesRepository.saveAppRule(childId, current.copy(schedule = emptyList(), scheduleBlocks = false))
            } else {
                AppResult.Success(Unit)
            }
            if (saved is AppResult.Success) {
                // Hours the child added in Shield close the app too: they go with the parent's.
                removePhoneLocks(request.appPackage, ChildLocks::setHours)
                requestRepository.respond(childId, request.id, true, 0L)
                val app = current?.appLabel?.ifBlank { null } ?: request.appPackage
                notify(str(R.string.p_set_times_removed_from_x_for_x, app, whoName))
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

    /**
     * Saves [draft] as [app]'s rule. Only a page that is [RulePageState.Ready] calls
     * this, so [draft] started from the loaded rule. [onFailed] runs when it didn't save.
     */
    internal fun saveRule(
        app: InstalledApp,
        draft: RuleDraft,
        /** A new app awaiting review: the saved rule is the parent's decision. */
        clearReview: Boolean = false,
        onFailed: () -> Unit = {},
        /** What to say once it is saved, in place of the rule in words. It comes with no Undo. */
        note: String? = null,
        onSaved: () -> Unit = {},
    ) {
        val rule = draft.toRule(app.packageName, app.label)
        // What was there before, so Undo can put it back.
        val previous = data.value.ruleOf(app.packageName)
        val waiting = previous == null && app.packageName in data.value.pending.orEmpty()
        val before = RuleDraft.of(previous, waiting, waiting && data.value.newAppsBlocked == true)
        viewModelScope.launch {
            val saved = appRulesRepository.saveAppRule(childId, rule)
            if (saved is AppResult.Success) removePhoneLocks(app.packageName)
            if (clearReview && saved is AppResult.Success) {
                pendingAppsRepository.remove(childId, app.packageName)
            }
            // Hours removed by hand (or the app blocked/limited without hours):
            // a waiting "remove the hours" ask is answered yes.
            val phoneHoursLeft = phoneLocks.value.orEmpty()
                .any { it.second.packageName == app.packageName && ChildLocks.setHours(it.second) }
            if (rule.schedule.isEmpty() && !phoneHoursLeft && saved is AppResult.Success) {
                hoursAsks.value[app.packageName]?.let { requestRepository.respond(childId, it.id, true, 0L) }
            }
            if (saved is AppResult.Success) {
                onSaved()
                if (note != null) {
                    notify(note)
                } else {
                    val label = app.label.ifBlank { app.packageName }
                    notify(ruleChangeNote(label, before, draft, phoneOf(child.value))) { restore(app.packageName, previous) }
                }
            } else {
                onFailed()
                notify(couldNotSave)
            }
        }
    }

    /**
     * The list's switch: blocks the app all day, or opens it again. Its limit and
     * hours are kept either way (Shield ignores them while it is blocked).
     */
    internal fun setOpen(row: AppRow, open: Boolean) {
        if (open == !row.blocked) return
        val draft = RuleDraft.of(row.rule, row.newApp, row.newAppsBlocked)
        saveRule(row.app, draft.opened(open), clearReview = row.newApp)
    }

    /**
     * One of the four answers about a new app ("Look"): saves that rule as the parent's decision.
     * [onDone] hears whether it saved. There is no Undo: taking the rule back would not make the
     * app wait for a decision again, it would leave it open with no rule.
     */
    internal fun decide(page: RulePageState.Ready, answer: LookAnswer, onDone: (saved: Boolean) -> Unit) {
        saveRule(
            app = page.app,
            draft = page.start.answered(answer),
            clearReview = page.newApp,
            onFailed = { onDone(false) },
            note = lookSavedNote(page.app.label.ifBlank { page.app.packageName }, answer),
            onSaved = { onDone(true) },
        )
    }

    /** Undo: put back the rule that was there before (or none), and say so once it is. */
    private fun restore(packageName: String, previous: AppRule?) {
        viewModelScope.launch {
            val back = if (previous != null) {
                appRulesRepository.saveAppRule(childId, previous)
            } else {
                appRulesRepository.deleteAppRule(childId, packageName)
            }
            notify(if (back is AppResult.Success) str(R.string.pw_put_back) else couldNotSave)
        }
    }

    fun clearRule(packageName: String) {
        val previous = data.value.ruleOf(packageName)
        viewModelScope.launch {
            val removed = appRulesRepository.deleteAppRule(childId, packageName)
            if (removed is AppResult.Success) {
                // Removing the rule clears everything on the app, the phone's set hours included.
                removePhoneLocks(packageName) { true }
                val app = previous?.appLabel?.ifBlank { null } ?: packageName
                val undo: (() -> Unit)? = previous?.let { rule -> { restore(packageName, rule) } }
                notify(str(R.string.qs_x_is_open_no_rules, app), undo)
            } else {
                notify(couldNotSave)
            }
        }
    }

    private companion object {
        const val KEY_EDITING_APP = "editingApp"
        const val STOP_AFTER_MS = 5_000L
        const val SHOTS_WAIT_MS = 8_000L
        const val GIVE_NOW_MINUTES = 15
    }
}
