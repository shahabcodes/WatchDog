package com.shahaabapps.watchdog.feature.protection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.PendingApp
import com.shahaabapps.core.model.RequestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/** How long a one-off read may take: a failed read is retried, not answered, so it needs a limit. */
private const val ONE_READ_MS = 8_000L

@HiltViewModel
class PendingAppsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val pendingAppsRepository: PendingAppsRepository,
    private val appRulesRepository: AppRulesRepository,
    private val requestRepository: RequestRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    val pending: StateFlow<List<PendingApp>> = pendingAppsRepository.observe(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Keep supervising it (a screenshot a minute) as a lasting rule, and clear it from review. */
    fun keepSupervised(packageName: String) {
        val label = pending.value.firstOrNull { it.packageName == packageName }?.label ?: packageName
        viewModelScope.launch {
            val saved = appRulesRepository.saveAppRule(
                childId,
                AppRule(packageName = packageName, appLabel = label, watchEverySeconds = 60),
            )
            if (saved is AppResult.Success) {
                pendingAppsRepository.remove(childId, packageName)
                answerRequestsFor(packageName, approved = true)
            }
        }
    }

    /** Allow the app fully (no screenshots): clear any rule and clear it from review. */
    fun allow(packageName: String) {
        viewModelScope.launch {
            appRulesRepository.deleteAppRule(childId, packageName)
            pendingAppsRepository.remove(childId, packageName)
            answerRequestsFor(packageName, approved = true)
        }
    }

    /**
     * The child may also have asked to unlock this new app; answer those asks the
     * same way, so Alerts doesn't keep showing an Approve / Not now for an app
     * that's already been decided here.
     */
    private suspend fun answerRequestsFor(packageName: String, approved: Boolean) {
        val pending = runCatching { withTimeout(ONE_READ_MS) { requestRepository.observe(childId).first() } }.getOrDefault(emptyList())
            .filter { it.status == RequestStatus.PENDING && it.appPackage == packageName }
        for (r in pending) runCatching { requestRepository.respond(childId, r.id, approved) }
    }

    /**
     * Keep it blocked: write a parent-owned block rule, then clear it from review.
     * (Shield only holds new apps back while they're pending; app rules are
     * parent-only, so the lasting block must come from here.)
     */
    fun keepBlocked(packageName: String) {
        val label = pending.value.firstOrNull { it.packageName == packageName }?.label ?: packageName
        viewModelScope.launch {
            val saved = appRulesRepository.saveAppRule(
                childId,
                AppRule(packageName = packageName, appLabel = label, blocked = true),
            )
            if (saved is AppResult.Success) {
                pendingAppsRepository.remove(childId, packageName)
                answerRequestsFor(packageName, approved = false)
            }
        }
    }
}
