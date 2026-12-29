package com.shahaabapps.watchdog.feature.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AccountDeleter
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.auth.SignInOutcome
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.TOTP_CODE_LENGTH
import com.shahaabapps.watchdog.messaging.serverWords
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Which screen of the delete-account flow is showing. */
enum class DeleteAccountStep { FORM, CODE }

data class DeleteAccountUiState(
    val step: DeleteAccountStep = DeleteAccountStep.FORM,
    val password: String = "",
    val typed: String = "",
    val code: String = "",
    val busy: Boolean = false,
    val error: String? = null,
) {
    val canSubmit: Boolean get() = !busy && password.isNotEmpty() && DeleteAccount.confirmed(typed)
}

/** The word the parent types so a stray tap can't delete anything. */
object DeleteAccount {
    const val WORD = "DELETE"
    fun confirmed(typed: String): Boolean = typed.trim().equals(WORD, ignoreCase = true)
}

@HiltViewModel
class DeleteAccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val accountDeleter: AccountDeleter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DeleteAccountUiState())
    val uiState: StateFlow<DeleteAccountUiState> = _uiState.asStateFlow()

    fun onPassword(value: String) = _uiState.update { it.copy(password = value, error = null) }
    fun onTyped(value: String) = _uiState.update { it.copy(typed = value, error = null) }
    fun onCode(value: String) =
        _uiState.update { it.copy(code = value.filter { c -> c.isDigit() }.take(TOTP_CODE_LENGTH), error = null) }

    /** Confirm the password; with 2FA on, continue to the code step. */
    fun submit() {
        val s = _uiState.value
        if (!s.canSubmit) return
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val r = authRepository.reauthenticate(s.password)) {
                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = str(R.string.p_your_password_is_incorrect)) }
                is AppResult.Success -> when (r.data) {
                    is SignInOutcome.Success -> delete()
                    SignInOutcome.MfaRequired -> _uiState.update {
                        it.copy(busy = false, step = DeleteAccountStep.CODE, code = "")
                    }
                }
            }
        }
    }

    fun submitCode() {
        val s = _uiState.value
        if (s.busy || s.code.length != TOTP_CODE_LENGTH) return
        _uiState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val r = authRepository.resolveMfa(s.code)) {
                is AppResult.Success -> delete()
                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = serverWords(r.error)
                    ?: r.error.message ?: str(R.string.p_incorrect_code)) }
            }
        }
    }

    // On success the account is signed out, and the app returns to the sign-in screen by itself.
    private suspend fun delete() {
        val r = accountDeleter.delete()
        if (r is AppResult.Failure) {
            _uiState.update {
                it.copy(busy = false, error = serverWords(r.error) ?: r.error.message ?: str(R.string.p_couldnt_delete_the_account_check))
            }
        }
    }
}
