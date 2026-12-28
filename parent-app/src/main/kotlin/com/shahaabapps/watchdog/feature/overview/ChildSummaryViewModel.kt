package com.shahaabapps.watchdog.feature.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.watchdog.feature.home.FocusNow
import com.shahaabapps.watchdog.feature.home.focusNow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One app with a daily limit, and what is left of it today. */
internal data class LimitedApp(val packageName: String, val label: String, val icon: String?, val leftMinutes: Int)

/** The top of a child's page: the time left today, the apps it is spread over, and what is on now. */
internal data class ChildSummary(
    /** Apps with a daily limit, the one with the least left first. */
    val apps: List<LimitedApp>,
    val leftMinutes: Int,
    val focus: FocusNow?,
)

/** Works out a child's time left today. Null until their rules and today's use have arrived. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class ChildSummaryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    usageRepository: UsageRepository,
    appRulesRepository: AppRulesRepository,
    private val focusRepository: FocusRepository,
    private val requestRepository: RequestRepository,
    timeZoneRepository: ChildTimeZoneRepository,
    childDay: ChildDay,
) : ViewModel() {
    private val childId: String = savedStateHandle["childId"] ?: ""

    private val focus = combine(
        focusRepository.observe(childId).map<FocusSettings, FocusSettings?> { it }.onStart { emit(null) },
        timeZoneRepository.observe(childId).onStart { emit(null) },
        tickerFlow(MINUTE_MS),
    ) { settings, zone, _ -> settings?.let { focusNow(it, zone) } }

    val summary: StateFlow<ChildSummary?> = combine(
        childDay.today(childId).flatMapLatest { day -> usageRepository.observeUsage(childId, day.toString()) },
        appRulesRepository.observeAppRules(childId),
        appRulesRepository.observeInstalledApps(childId).onStart { emit(emptyList()) },
        focus,
    ) { usage, rules, installed, focusNow ->
        val byPackage = installed.associateBy { it.packageName }
        val apps = rules
            .filter { !it.blocked && it.dailyLimitMinutes != null }
            .map { rule ->
                val app = byPackage[rule.packageName]
                LimitedApp(
                    packageName = rule.packageName,
                    label = app?.label?.ifBlank { null } ?: rule.appLabel.ifBlank { rule.packageName.substringAfterLast('.') },
                    icon = app?.icon,
                    leftMinutes = ((rule.dailyLimitMinutes ?: 0) - (usage[rule.packageName] ?: 0)).coerceAtLeast(0),
                )
            }
            .sortedBy { it.leftMinutes }
        ChildSummary(apps = apps, leftMinutes = apps.sumOf { it.leftMinutes }, focus = focusNow)
    }.map<ChildSummary, ChildSummary?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** More time today for one app, without being asked. [onDone] hears whether it went through. */
    fun give(app: LimitedApp, minutes: Int, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            onDone(requestRepository.give(childId, app.packageName, app.label, minutes) is AppResult.Success)
        }
    }

    /** Closes every app on each of the child's [phones] until [untilMillis]; 0 opens them again. */
    fun closeApps(phones: List<String>, untilMillis: Long, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val results = phones.ifEmpty { listOf(childId) }.map { focusRepository.setClosed(it, untilMillis) }
            onDone(results.all { it is AppResult.Success })
        }
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val STOP_AFTER_MS = 5_000L
    }
}
