package com.shahaabapps.shield.feature.kid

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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import android.content.Context
import com.shahaabapps.shield.enforcement.ChildZone
import com.shahaabapps.shield.enforcement.PhoneLocks
import com.shahaabapps.shield.enforcement.ProtectionLocalStore
import com.shahaabapps.shield.feature.ask.NOT_NOW_SHOWN_MS

/** One app the parent has a rule for, as the child sees it in "My apps". */
data class MyApp(
    val packageName: String,
    val label: String,
    val iconBase64: String?,
    /** A short line about the rule: "Always blocked", "1h a day · 8:00 AM – 11:00 AM", … */
    val detail: String,
    /** Blocked apps: a "use it supervised" ask is already waiting for the parent. */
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
)

@HiltViewModel
class MyAppsViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context,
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
            flowOf(MyAppsState())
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
                val supervisedAsks = latest(RequestKind.SUPERVISED_ACCESS)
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
                    MyApp(pkg, it.label.ifBlank { fallback.ifBlank { pkg } }, it.icon, detail, supervisedAsks[pkg]?.waiting() == true)
                }
                val ruledPkgs = rules.map { it.packageName }.toSet()
                val newBlocked = ProtectionLocalStore.isBlockNewApps(context) &&
                    ProtectionLocalStore.isNewAppsBlocked(context)
                val newApps = pending.filter { it.packageName !in ruledPkgs }
                val blocked = (
                    rules.filter { it.blocked }
                        .mapNotNull { app(it.packageName, it.appLabel, "Always blocked") } +
                        (if (newBlocked) newApps else emptyList())
                            .mapNotNull { app(it.packageName, it.label, "New app: blocked until your parent allows it") }
                    ).map { it.withAsk(supervisedAsks[it.packageName]) }
                val restricted = rules.filter {
                    !it.blocked && (
                        it.dailyLimitMinutes != null || it.schedule.isNotEmpty() ||
                            it.lockedHours.isNotEmpty() || it.lockedAllowedHours.isNotEmpty()
                        )
                }
                    .mapNotNull { r ->
                        val parts = buildList {
                            r.dailyLimitMinutes?.let { add("${usage[r.packageName] ?: 0}m of ${formatLimit(it)} today") }
                            if (r.schedule.isNotEmpty()) {
                                add(
                                    (if (r.scheduleBlocks) "Closed " else "Open ") +
                                        r.schedule.joinToString(", ") { "${clock(it.startMinuteOfDay)} – ${clock(it.endMinuteOfDay)}" },
                                )
                            }
                            if (r.lockedAllowedHours.isNotEmpty()) {
                                add("Open " + r.lockedAllowedHours.joinToString(", ") { "${clock(it.startMinuteOfDay)} – ${clock(it.endMinuteOfDay)}" })
                            }
                            if (r.lockedHours.isNotEmpty()) {
                                add("Closed " + r.lockedHours.joinToString(", ") { "${clock(it.startMinuteOfDay)} – ${clock(it.endMinuteOfDay)}" })
                            }
                        }
                        app(r.packageName, r.appLabel, parts.joinToString(" · "))
                            ?.copy(hasHours = r.schedule.isNotEmpty(), askedHours = hoursAsks[r.packageName]?.waiting() == true)
                            ?.let { if (it.hasHours) it.withAsk(hoursAsks[r.packageName]) else it }
                    }
                val ruled = rules.map { it.packageName }.toSet()
                val supervised = rules.filter { it.watched }
                    .mapNotNull { app(it.packageName, it.appLabel, "Your parent sees screenshots of it, ${often(it.watchEverySeconds)}") } +
                    (if (newBlocked) emptyList() else pending.filter { it.packageName !in ruled })
                        .mapNotNull { app(it.packageName, it.label, "New app: your parent sees screenshots of it until they decide") }
                MyAppsState(
                    blocked = blocked.sortedBy { it.label.lowercase() },
                    restricted = restricted.sortedBy { it.label.lowercase() },
                    supervised = supervised.sortedBy { it.label.lowercase() },
                )
            }
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyAppsState())

    /** Ask the parent to let this blocked app be used with supervision. */
    fun askSupervised(app: MyApp) {
        val id = childId ?: return
        viewModelScope.launch {
            runCatching {
                requestRepository.create(
                    id,
                    TimeRequest(kind = RequestKind.SUPERVISED_ACCESS, appPackage = app.packageName, appLabel = app.label),
                )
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

    private companion object {
        fun formatLimit(min: Int): String = when {
            min % 60 == 0 -> "${min / 60}h"
            min > 60 -> "${min / 60}h ${min % 60}m"
            else -> "${min}m"
        }

        fun clock(minuteOfDay: Int): String {
            val h = (minuteOfDay / 60) % 24
            val m = minuteOfDay % 60
            val h12 = if (h % 12 == 0) 12 else h % 12
            return "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
        }

        fun often(seconds: Int): String = when {
            seconds >= 300 -> "about every ${seconds / 60} minutes"
            seconds >= 60 -> "about once a minute"
            else -> "about ${60 / seconds} times a minute"
        }
    }
}
