package com.shahaabapps.shield.feature.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.shield.enforcement.PhoneLocks
import com.shahaabapps.shield.feature.loaded
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The rule on each app by its package, as this phone applies it, so "All my rules" can say it
 * in one sentence. It only reads. Null until the rules load, which is not "no rules".
 */
@HiltViewModel
class RuledAppsViewModel @Inject constructor(authRepository: AuthRepository, phoneLocks: PhoneLocks) : ViewModel() {

    private val childId: String? = authRepository.currentUserIdOrNull()

    private val source: Flow<Map<String, AppRule>?> =
        if (childId == null) {
            flowOf(emptyMap())
        } else {
            phoneLocks.appRules(childId).map { rules -> rules.associateBy { it.packageName } }.loaded()
        }

    val rules: StateFlow<Map<String, AppRule>?> =
        source.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
