package com.shahaabapps.watchdog.feature.quicksetup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.watchdog.ui.AppLook
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** What Quick setup knows about the child it is for. */
data class QuickState(
    val childId: String,
    /** No app rule, no bedtime and no school time yet: Quick setup is offered. */
    val fresh: Boolean,
    /** The video and game apps on the device, which get the time a day. */
    val playApps: List<InstalledApp>,
    val rules: List<AppRule>,
    val focus: FocusSettings,
    val installed: List<InstalledApp>,
)

/** Reads what a child has set and writes Quick setup's answers through the same repositories the pages use. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QuickSetupViewModel @Inject constructor(
    private val appRulesRepository: AppRulesRepository,
    private val focusRepository: FocusRepository,
    private val protectionRepository: ProtectionRepository,
) : ViewModel() {
    private val childId = MutableStateFlow("")

    /** The child (by a device of theirs) Quick setup is about. */
    fun show(id: String) {
        childId.value = id
    }

    /** Null until the child's rules and bedtime have loaded: nothing is offered before that. */
    val state: StateFlow<QuickState?> = childId
        .flatMapLatest { id ->
            if (id.isBlank()) {
                flowOf(null)
            } else {
                combine(
                    appRulesRepository.observeAppRules(id),
                    focusRepository.observeSaved(id),
                    appRulesRepository.observeInstalledApps(id).onStart { emit(emptyList()) },
                ) { rules, focus, installed ->
                    // Bedtime that can't be opened here: nothing is offered, as a save would replace it.
                    focus?.let { QuickState(id, isFresh(rules, it), playApps(installed), rules, it, installed) }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    /**
     * What "Same as Emma" would copy from [sourceId] (a device of the other child):
     * their app rules and their bedtime and school times, as [copyFrom] reads them.
     * Null where the times can't be opened, so nothing is listed that could not be copied.
     */
    fun copySource(sourceId: String): Flow<Pair<List<AppRule>, FocusSettings>?> =
        combine(appRulesRepository.observeAppRules(sourceId), focusRepository.observeSaved(sourceId)) { rules, focus ->
            focus?.let { rules to it }
        }

    /** Writes [answers] for the child. [onDone] hears whether all of it went through. */
    fun use(answers: QuickAnswers, onDone: (Boolean) -> Unit) {
        val s = state.value ?: return onDone(false)
        val plan = quickPlan(answers, s.installed, s.rules, s.focus, System.currentTimeMillis(), AppLook.schoolDays())
        Diag.info("quicksetup", "use rules=${plan.rules.size} focus=${plan.focus != null} ask=${plan.askBeforeNewApps}")
        write(s.childId, plan.rules, plan.focus, plan.askBeforeNewApps, onDone)
    }

    /**
     * "Same as Emma": copies the app rules the child does not have yet, and the
     * bedtime and school times, from [sourceId] (a device of the other child).
     */
    fun copyFrom(sourceId: String, onDone: (Boolean) -> Unit) {
        val s = state.value ?: return onDone(false)
        viewModelScope.launch {
            val rules = withTimeoutOrNull(READ_MS) { appRulesRepository.observeAppRules(sourceId).first() }
            val focus = withTimeoutOrNull(READ_MS) { focusRepository.observeSaved(sourceId).first() }
            if (rules == null || focus == null) return@launch onDone(false)
            Diag.info("quicksetup", "copy rules=${rules.size}")
            write(s.childId, rulesToCopy(rules, s.rules, System.currentTimeMillis()), focusToCopy(focus), askFirst = false, onDone)
        }
    }

    private fun write(id: String, rules: List<AppRule>, focus: FocusSettings?, askFirst: Boolean, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val results = mutableListOf<AppResult<Unit>>()
            rules.forEach { results += appRulesRepository.saveAppRule(id, it) }
            if (focus != null) results += focusRepository.save(id, focus)
            // Writes only the new-app switches, both on: nothing else in protection changes.
            if (askFirst) results += protectionRepository.askBeforeNewApps(id)
            onDone(results.all { it is AppResult.Success })
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
        const val READ_MS = 8_000L
    }
}
