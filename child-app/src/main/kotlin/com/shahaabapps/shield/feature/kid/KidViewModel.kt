package com.shahaabapps.shield.feature.kid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.FocusSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

/** One app's screen time today, for the child's "My time" list. */
data class KidApp(
    val label: String,
    val iconBase64: String?,
    val minutes: Int,
    val limitMinutes: Int?,
    val blocked: Boolean,
    /** Allowed by the parent until then, despite its rule (0 = not). */
    val allowedUntilMillis: Long = 0L,
)

data class KidDay(val label: String, val minutes: Int, val isToday: Boolean)

data class KidUiState(
    val totalMinutes: Int = 0,
    val apps: List<KidApp> = emptyList(),
    val weekly: List<KidDay> = emptyList(),
    val focus: FocusSettings = FocusSettings(),
    val loading: Boolean = true,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class KidViewModel @Inject constructor(
    authRepository: AuthRepository,
    usageRepository: UsageRepository,
    appRulesRepository: AppRulesRepository,
    phoneLocks: com.shahaabapps.shield.enforcement.PhoneLocks,
    requestRepository: com.shahaabapps.core.firebase.request.RequestRepository,
) : ViewModel() {

    private val childId: String? = authRepository.currentUserIdOrNull()
    // The day Shield files screen time under (the child's home zone).
    private val today: LocalDate = com.shahaabapps.shield.enforcement.ChildZone.today()

    private val source =
        if (childId == null) {
            flowOf(KidUiState(loading = false))
        } else {
            combine(
                usageRepository.observeUsage(childId, today.toString()),
                appRulesRepository.observeInstalledApps(childId),
                phoneLocks.appRules(childId),
                appRulesRepository.observeInstalledApps(childId)
                    .map { apps -> apps.map { it.packageName }.toSet() }
                    .distinctUntilChanged()
                    .flatMapLatest { usageRepository.observeDailyTotals(childId, today.minusDays(6).toString(), it) },
                combine(
                    phoneLocks.focus(childId),
                    // Apps the parent let through for now: they aren't "now blocked".
                    combine(
                        requestRepository.observe(childId, 30),
                        kotlinx.coroutines.flow.flow { while (true) { emit(Unit); kotlinx.coroutines.delay(30_000) } },
                    ) { list, _ ->
                        val now = System.currentTimeMillis()
                        list.filter {
                            it.status == com.shahaabapps.core.model.RequestStatus.APPROVED &&
                                it.appPackage.isNotBlank() && it.grantUntilMillis > now
                        }.groupBy { it.appPackage }.mapValues { (_, r) -> r.maxOf { it.grantUntilMillis } }
                    },
                ) { f, g -> f to g },
            ) { usage, apps, rules, totals, (focus, allowedUntil) ->
                val known = apps.map { it.packageName }.toSet()
                val total = com.shahaabapps.core.firebase.usage.screenTimeMinutes(usage, known)
                val ruleByPkg = rules.associateBy { it.packageName }
                val appList = apps.mapNotNull { app ->
                    val m = usage[app.packageName] ?: 0
                    val rule = ruleByPkg[app.packageName]
                    if (m > 0 || rule?.blocked == true || rule?.dailyLimitMinutes != null) {
                        KidApp(
                            label = app.label.ifBlank { app.packageName },
                            iconBase64 = app.icon,
                            minutes = m,
                            limitMinutes = rule?.dailyLimitMinutes,
                            blocked = rule?.blocked == true,
                            allowedUntilMillis = allowedUntil[app.packageName] ?: 0L,
                        )
                    } else {
                        null
                    }
                }.sortedByDescending { it.minutes }
                val week = (0L..6L).map { offset ->
                    val date = today.minusDays(6 - offset)
                    KidDay(
                        label = date.dayOfWeek.name.take(1),
                        minutes = totals[date.toString()] ?: 0,
                        isToday = date == today,
                    )
                }
                KidUiState(total, appList, week, focus, loading = false)
            }
        }

    val uiState: StateFlow<KidUiState> =
        source.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KidUiState())
}
