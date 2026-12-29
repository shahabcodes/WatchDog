package com.shahaabapps.shield.feature.kid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.request.observeActiveGrants
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.firebase.usage.screenTimeMinutes
import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.enforcement.ChildZone
import com.shahaabapps.shield.enforcement.PhoneLocks
import com.shahaabapps.shield.enforcement.RuleEvaluator
import com.shahaabapps.shield.enforcement.TrustedClock
import com.shahaabapps.shield.feature.retrying
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.util.Calendar
import java.util.TimeZone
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
    val packageName: String = "",
    /** Its rule's set hours close it right now (worked out the way the phone decides, for showing only). */
    val closedByHours: Boolean = false,
)

data class KidDay(val label: String, val minutes: Int, val isToday: Boolean)

/**
 * While [loading], the numbers and lists here are placeholders, not answers: the
 * tabs show "—" and a loading card, never "0m" or "Nothing tracked yet".
 */
data class KidUiState(
    val totalMinutes: Int = 0,
    val apps: List<KidApp> = emptyList(),
    val weekly: List<KidDay> = emptyList(),
    val focus: FocusSettings = FocusSettings(),
    val loading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class KidViewModel @Inject constructor(
    authRepository: AuthRepository,
    usageRepository: UsageRepository,
    appRulesRepository: AppRulesRepository,
    phoneLocks: PhoneLocks,
    requestRepository: RequestRepository,
) : ViewModel() {

    private val childId: String? = authRepository.currentUserIdOrNull()
    // The day Shield files screen time under (the child's home zone).
    private val today: LocalDate = ChildZone.today()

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
                    requestRepository.observeActiveGrants(childId),
                ) { f, g -> f to g },
            ) { usage, apps, rules, totals, (focus, allowedUntil) ->
                val known = apps.map { it.packageName }.toSet()
                val total = screenTimeMinutes(usage, known)
                val ruleByPkg = rules.associateBy { it.packageName }
                // The clock and zone the phone itself decides with.
                val clock = Calendar.getInstance(TimeZone.getTimeZone(ChildZone.zone())).apply { timeInMillis = TrustedClock.now() }
                val appList = apps.mapNotNull { app ->
                    val m = usage[app.packageName] ?: 0
                    val rule = ruleByPkg[app.packageName]
                    if (m > 0 || rule != null) {
                        KidApp(
                            label = app.label.ifBlank { app.packageName },
                            iconBase64 = app.icon,
                            minutes = m,
                            limitMinutes = rule?.dailyLimitMinutes,
                            blocked = rule?.blocked == true,
                            allowedUntilMillis = allowedUntil[app.packageName] ?: 0L,
                            packageName = app.packageName,
                            closedByHours = RuleEvaluator.evaluate(rule, m, clock).kind == BlockAttemptReason.HOURS,
                        )
                    } else {
                        null
                    }
                }.sortedByDescending { it.minutes }
                val firstDayBack = DAYS_PER_WEEK - 1L
                val week = (0L..firstDayBack).map { offset ->
                    val date = today.minusDays(firstDayBack - offset)
                    KidDay(
                        label = date.dayOfWeek.name.take(1),
                        minutes = totals[date.toString()] ?: 0,
                        isToday = date == today,
                    )
                }
                KidUiState(total, appList, week, focus, loading = false)
            }
                // A failed read is tried again, keeping what's on screen.
                .retrying()
        }

    val uiState: StateFlow<KidUiState> =
        source.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KidUiState())
}
