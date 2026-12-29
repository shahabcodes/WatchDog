package com.shahaabapps.shield.feature.kid

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.ChildZone
import com.shahaabapps.shield.enforcement.PhoneLocks
import com.shahaabapps.shield.enforcement.ProtectionLocalStore
import com.shahaabapps.shield.feature.ask.NOT_NOW_SHOWN_MS
import com.shahaabapps.shield.feature.retrying
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One app the parent has a rule for, as the child sees it in "My apps". */
data class MyApp(
    val packageName: String,
    val label: String,
    val iconBase64: String?,
    /** A short line about the rule: "Off for now", "1h a day · 8:00 AM – 11:00 AM", … */
    val detail: String,
    /** Blocked apps: an ask to allow it (or use it supervised) is already waiting for the parent. */
    val asked: Boolean = false,
    /** Restricted apps: the rule has allowed/blocked hours the child can ask to remove. */
    val hasHours: Boolean = false,
    /** A "remove the set hours" ask is already waiting for the parent. */
    val askedHours: Boolean = false,
    /** The waiting ask shown on this row (supervised use or set hours), to show its age and cancel it. */
    val askId: String = "",
    val askedAtMillis: Long = 0L,
    /** The parent answered this row's last ask "Not now" a short while ago. */
    val notNow: Boolean = false,
)

data class MyAppsState(
    val blocked: List<MyApp> = emptyList(),
    val restricted: List<MyApp> = emptyList(),
    val supervised: List<MyApp> = emptyList(),
    /** The lists haven't arrived yet: empty here means "not known", not "none". */
    val loading: Boolean = true,
)

@HiltViewModel
class MyAppsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    authRepository: AuthRepository,
    appRulesRepository: AppRulesRepository,
    pendingAppsRepository: PendingAppsRepository,
    usageRepository: UsageRepository,
    private val requestRepository: RequestRepository,
    phoneLocks: PhoneLocks,
) : ViewModel() {

    private val childId: String? = authRepository.currentUserIdOrNull()

    val state: StateFlow<MyAppsState> = (
        if (childId == null) {
            flowOf(MyAppsState(loading = false))
        } else {
            combine(
                appRulesRepository.observeInstalledApps(childId),
                phoneLocks.appRules(childId),
                pendingAppsRepository.observe(childId),
                usageRepository.observeUsage(childId, ChildZone.today().toString()),
                requestRepository.observe(childId, 30),
            ) { apps, rules, pending, usage, requests ->
                val byPkg = apps.associateBy { it.packageName }
                // Newest ask per app for each kind (requests come newest first).
                fun latest(kind: RequestKind) = requests.filter { it.kind == kind }
                    .groupBy { it.appPackage }.mapValues { it.value.first() }
                // Blocked apps offer the block screen's two asks: allow it, or use it with screenshots.
                val blockedAsks = requests.filter { it.kind == RequestKind.UNLOCK_APP || it.kind == RequestKind.SUPERVISED_ACCESS }
                    .groupBy { it.appPackage }.mapValues { it.value.first() }
                val hoursAsks = latest(RequestKind.LIFT_HOURS)
                val now = System.currentTimeMillis()
                fun TimeRequest.waiting() = status == RequestStatus.PENDING
                fun TimeRequest.saidNotNow() =
                    status == RequestStatus.DENIED && now - respondedAtMillis < NOT_NOW_SHOWN_MS
                fun MyApp.withAsk(r: TimeRequest?) = when {
                    r == null -> this
                    r.waiting() -> copy(askId = r.id, askedAtMillis = r.createdAtMillis)
                    r.saidNotNow() -> copy(notNow = true)
                    else -> this
                }
                fun app(pkg: String, fallback: String, detail: String) = byPkg[pkg]?.let {
                    MyApp(pkg, it.label.ifBlank { fallback.ifBlank { pkg } }, it.icon, detail, blockedAsks[pkg]?.waiting() == true)
                }
                val ruledPkgs = rules.map { it.packageName }.toSet()
                val newBlocked = ProtectionLocalStore.isBlockNewApps(context) &&
                    ProtectionLocalStore.isNewAppsBlocked(context)
                val newApps = pending.filter { it.packageName !in ruledPkgs }
                val blocked = (
                    rules.filter { it.blocked }
                        .mapNotNull { app(it.packageName, it.appLabel, OFF_FOR_NOW.replaceFirstChar { c -> c.uppercaseChar() }) } +
                        (if (newBlocked) newApps else emptyList())
                            .mapNotNull { app(it.packageName, it.label, str(R.string.k_new_app_x_until_your_parent_allows, OFF_FOR_NOW)) }
                    ).map { it.withAsk(blockedAsks[it.packageName]) }
                val restricted = rules.filter {
                    !it.blocked && (
                        it.dailyLimitMinutes != null || it.schedule.isNotEmpty() ||
                            it.lockedHours.isNotEmpty() || it.lockedAllowedHours.isNotEmpty() ||
                            it.noFloating || it.checkPictures || it.closeWhenHidden
                        )
                }
                    .mapNotNull { r ->
                        val parts = buildList {
                            r.dailyLimitMinutes?.let { add(str(R.string.k_x_m_of_x_today, usage[r.packageName] ?: 0, formatLimit(it))) }
                            if (r.schedule.isNotEmpty()) add(
                                str(
                                    if (r.scheduleBlocks) R.string.kc_closed_hours else R.string.kc_open_hours,
                                    hoursText(r.schedule),
                                ),
                            )
                            if (r.lockedAllowedHours.isNotEmpty()) add(str(R.string.kc_open_hours, hoursText(r.lockedAllowedHours)))
                            if (r.lockedHours.isNotEmpty()) add(str(R.string.kc_closed_hours, hoursText(r.lockedHours)))
                            if (r.noFloating) add(str(R.string.k_no_floating_player))
                            if (r.checkPictures) add(str(R.string.k_pictures_are_checked_on_this_phone))
                            if (r.closeWhenHidden) add(str(R.string.k_no_private_browsing))
                        }
                        app(r.packageName, r.appLabel, parts.joinToString(" · "))
                            ?.copy(hasHours = r.schedule.isNotEmpty(), askedHours = hoursAsks[r.packageName]?.waiting() == true)
                            ?.let { if (it.hasHours) it.withAsk(hoursAsks[r.packageName]) else it }
                    }
                val ruled = rules.map { it.packageName }.toSet()
                val supervised = rules.filter { it.watched }
                    .mapNotNull {
                        app(it.packageName, it.appLabel, str(
                            R.string.k_your_parent_sees_screenshots_of_it,
                            watchOften(it.watchEverySeconds),
                        ))
                    } +
                    (if (newBlocked) emptyList() else pending.filter { it.packageName !in ruled })
                        .mapNotNull { app(it.packageName, it.label, str(R.string.k_new_app_your_parent_sees)) }
                MyAppsState(
                    blocked = blocked.sortedBy { it.label.lowercase() },
                    restricted = restricted.sortedBy { it.label.lowercase() },
                    supervised = supervised.sortedBy { it.label.lowercase() },
                    loading = false,
                )
            }
                // A failed read is tried again; it used to end the lists (and crash the screen).
                .retrying()
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyAppsState())

    /** Ask the parent to let this blocked app be used with supervision. */
    fun askSupervised(app: MyApp) = ask(RequestKind.SUPERVISED_ACCESS, app)

    /** Ask the parent to allow this blocked app (the block screen's "Ask to allow it"). */
    fun askAllow(app: MyApp) = ask(RequestKind.UNLOCK_APP, app)

    private fun ask(kind: RequestKind, app: MyApp) {
        val id = childId ?: return
        viewModelScope.launch {
            runCatching {
                requestRepository.create(id, TimeRequest(kind = kind, appPackage = app.packageName, appLabel = app.label))
            }
        }
    }

    /** Withdraw a waiting ask. */
    fun cancelAsk(requestId: String) {
        val id = childId ?: return
        if (requestId.isBlank()) return
        viewModelScope.launch { runCatching { requestRepository.cancel(id, requestId) } }
    }

    /** Ask the parent to remove this app's allowed/blocked hours. */
    fun askLiftHours(app: MyApp) {
        val id = childId ?: return
        viewModelScope.launch {
            runCatching {
                requestRepository.create(
                    id,
                    TimeRequest(kind = RequestKind.LIFT_HOURS, appPackage = app.packageName, appLabel = app.label),
                )
            }
        }
    }
}
