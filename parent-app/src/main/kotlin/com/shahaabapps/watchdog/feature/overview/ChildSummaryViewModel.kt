package com.shahaabapps.watchdog.feature.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.request.shortenable
import com.shahaabapps.core.firebase.request.stayUpUntil
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.watchdog.feature.home.ClosedWas
import com.shahaabapps.watchdog.feature.home.FocusNow
import com.shahaabapps.watchdog.feature.home.closeUndo
import com.shahaabapps.watchdog.feature.home.closedBefore
import com.shahaabapps.watchdog.feature.home.focusNow
import com.shahaabapps.watchdog.feature.home.leftToday
import com.shahaabapps.watchdog.feature.home.putClosedBack
import com.shahaabapps.watchdog.feature.home.tellClosed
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

/** What the child's approved asks give right now: the apps with extra time running, and whether bedtime was opened. */
internal data class GrantsNow(val shortenable: Set<String>, val stayUp: Boolean)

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
        // Extra time given today counts too; [focus] looks again every minute while it runs.
        requestRepository.observe(childId).onStart { emit(emptyList()) },
    ) { usage, rules, installed, focusNow, asks ->
        val now = System.currentTimeMillis()
        val byPackage = installed.associateBy { it.packageName }
        val apps = rules
            .filter { !it.blocked && it.dailyLimitMinutes != null }
            .map { rule ->
                val app = byPackage[rule.packageName]
                LimitedApp(
                    packageName = rule.packageName,
                    label = app?.label?.ifBlank { null } ?: rule.appLabel.ifBlank { rule.packageName.substringAfterLast('.') },
                    icon = app?.icon,
                    leftMinutes = leftToday(rule, usage[rule.packageName] ?: 0, asks, now),
                )
            }
            .sortedBy { it.leftMinutes }
        ChildSummary(apps = apps, leftMinutes = apps.sumOf { it.leftMinutes }, focus = focusNow)
    }.map<ChildSummary, ChildSummary?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /** What "- 15 min" and "one more hour" go by. Null until the child's asks were read, so neither shows early. */
    val grants: StateFlow<GrantsNow?> = combine(requestRepository.observe(childId), tickerFlow(MINUTE_MS)) { list, _ ->
        val now = System.currentTimeMillis()
        GrantsNow(shortenable(list, now), stayUpUntil(list, now) > 0L)
    }.map<GrantsNow, GrantsNow?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /**
     * Takes [minutes] (15 unless said) off the extra time [app] has running. [onDone] hears the minutes
     * taken, or null when it failed.
     */
    fun shorten(app: LimitedApp, minutes: Int? = null, onDone: (Int?) -> Unit) {
        viewModelScope.launch {
            val done = if (minutes == null) {
                requestRepository.shorten(childId, app.packageName)
            } else {
                requestRepository.shorten(childId, app.packageName, minutes)
            }
            onDone((done as? AppResult.Success)?.data)
        }
    }

    /** Opens the apps on this device for one more hour at bedtime. [onDone] hears whether it went through. */
    fun openAtBedtime(onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(requestRepository.openAtBedtime(childId) is AppResult.Success) }
    }

    /** More time today for one app, without being asked. [onDone] hears whether it went through. */
    fun give(app: LimitedApp, minutes: Int, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            onDone(requestRepository.give(childId, app.packageName, app.label, minutes) is AppResult.Success)
        }
    }

    /**
     * Closes every app on each of the child's [phones] until [untilMillis]; 0 opens them again. [words] is what
     * to say once it is known whether it went through; when it did, the note offers Undo, which writes back what
     * each device had saved before.
     */
    fun closeApps(phones: List<String>, untilMillis: Long, words: (Boolean) -> String) {
        viewModelScope.launch {
            val all = phones.ifEmpty { listOf(childId) }
            val was = closedBefore(focusRepository, all)
            val ok = all.map { focusRepository.setClosed(it, untilMillis) }.all { it is AppResult.Success }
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

    private companion object {
        const val MINUTE_MS = 60_000L
        const val STOP_AFTER_MS = 5_000L
    }
}
