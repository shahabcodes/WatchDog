package com.shahaabapps.watchdog.billing

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PaywallViewModel @Inject constructor(
    private val billing: BillingRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    /** Whether Watch Dog shows the subscribe screen instead of its tabs. */
    val locked: StateFlow<Boolean> = billing.status
        .map { billing.locked(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, billing.locked(billing.status.value))

    val price: StateFlow<String?> = billing.price

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
    }

    /** On start, each return to the app, and "Restore purchase". */
    fun refresh(byHand: Boolean = false) {
        viewModelScope.launch {
            if (byHand) _busy.value = true
            billing.refresh()
            if (byHand) {
                _busy.value = false
                _message.value = when (billing.status.value) {
                    SubStatus.ACTIVE -> null
                    SubStatus.NONE -> str(R.string.p_no_subscription_was_found_for_the)
                    SubStatus.UNKNOWN -> str(R.string.p_couldnt_reach_google_play_check)
                }
            }
        }
    }

    fun subscribe(activity: Activity) {
        viewModelScope.launch {
            _message.value = null
            if (!billing.subscribe(activity, authRepository.currentUserIdOrNull())) {
                _message.value = str(R.string.p_couldnt_open_google_play_check)
            }
        }
    }

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }
}
