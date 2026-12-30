package com.shahaabapps.watchdog.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.firebase.auth.SignInOutcome
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.serverWords
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthMode { SIGN_IN, SIGN_UP, FORGOT }

private val EMAIL_RE = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val mode: AuthMode = AuthMode.SIGN_IN,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    /** Sign-in hit a TOTP second factor; show the 6-digit code step. */
    val mfaRequired: Boolean = false,
    val mfaCode: String = "",
    /** On the MFA step: signing in with a backup code instead of the authenticator. */
    val useBackupCode: Boolean = false,
    val backupCode: String = "",
    /**
     * Somebody is signed in: what was typed was taken, and the app is about to open. Until it does the
     * page stays as it was, to show that (the tick on the button, the code circling the mark).
     */
    val signedIn: Boolean = false,
) {
    val isSignUp: Boolean get() = mode == AuthMode.SIGN_UP
    val isForgot: Boolean get() = mode == AuthMode.FORGOT

    /** True only while signing up with two passwords that don't match. */
    /** True when an email has been typed but doesn't look like one. */
    val emailInvalid: Boolean
        get() = email.isNotEmpty() && !EMAIL_RE.matches(email)

    val passwordsMismatch: Boolean
        get() = isSignUp && confirmPassword.isNotEmpty() && confirmPassword != password

    val canSubmit: Boolean
        get() = when {
            isSubmitting -> false
            isForgot -> email.contains("@")
            isSignUp -> !emailInvalid && email.isNotEmpty() && PasswordRule.problem(password) == null && confirmPassword == password
            // Sign-in still accepts passwords set before the current rule.
            else -> !emailInvalid && email.isNotEmpty() && password.length >= 6
        }
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        // Once signed in, forget the secrets typed to get there: this view model
        // outlives the session, and after Log out the sign-in form used to still
        // hold the password, so one tap on Sign in reopened the account.
        viewModelScope.launch {
            authRepository.currentUserId.collect { uid ->
                if (uid != null) {
                    _uiState.update {
                        it.copy(
                            password = "", confirmPassword = "", mfaCode = "", backupCode = "",
                            mfaRequired = false, useBackupCode = false, isSubmitting = false,
                            errorMessage = null, infoMessage = null, mode = AuthMode.SIGN_IN,
                            signedIn = true,
                        )
                    }
                } else {
                    _uiState.update { it.copy(signedIn = false) }
                }
            }
        }
    }

    fun onEmailChange(value: String) =
        _uiState.update { it.copy(email = value.trim(), errorMessage = null, infoMessage = null) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, errorMessage = null, infoMessage = null) }

    fun onConfirmPasswordChange(value: String) =
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null, infoMessage = null) }

    fun setMode(mode: AuthMode) = _uiState.update {
        it.copy(mode = mode, confirmPassword = "", errorMessage = null, infoMessage = null)
    }

    fun submit() {
        val current = _uiState.value
        if (!current.canSubmit) return
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }

        viewModelScope.launch {
            when (current.mode) {
                AuthMode.FORGOT -> {
                    when (val result = authRepository.sendPasswordReset(current.email)) {
                        is AppResult.Success -> _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                infoMessage = str(R.string.p_reset_link_sent_to_x, current.email),
                            )
                        }
                        is AppResult.Failure -> _uiState.update {
                            it.copy(isSubmitting = false, errorMessage = saidBy(result.error, R.string.p_couldnt_send_reset_email))
                        }
                    }
                }
                else -> {
                    if (current.isSignUp) {
                        when (val result = authRepository.signUpWithEmail(current.email, current.password)) {
                            is AppResult.Success -> {
                                // Pairing needs a verified email: send the link now, not
                                // only after the first pairing attempt fails.
                                authRepository.sendEmailVerification()
                                _uiState.update { it.copy(isSubmitting = false) }
                            }
                            is AppResult.Failure -> _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    errorMessage = PasswordRule.signInError(result.error, signUp = true),
                                )
                            }
                        }
                    } else {
                        when (val result = authRepository.signInWithEmail(current.email, current.password)) {
                            is AppResult.Success -> when (result.data) {
                                is SignInOutcome.Success -> _uiState.update { it.copy(isSubmitting = false, signedIn = true) }
                                SignInOutcome.MfaRequired -> _uiState.update {
                                    it.copy(isSubmitting = false, mfaRequired = true, mfaCode = "")
                                }
                            }
                            is AppResult.Failure -> _uiState.update {
                                it.copy(isSubmitting = false, errorMessage = PasswordRule.signInError(result.error))
                            }
                        }
                    }
                    // On success the top-level ParentAppViewModel reacts to the auth state change.
                }
            }
        }
    }

    fun onMfaCodeChange(value: String) =
        _uiState.update { it.copy(mfaCode = value.filter { c -> c.isDigit() }.take(TOTP_CODE_LENGTH), errorMessage = null) }

    fun onBackupCodeChange(value: String) =
        _uiState.update { it.copy(backupCode = value.take(BACKUP_CODE_MAX_LENGTH), errorMessage = null) }

    /** Switch the MFA step between the authenticator code and a backup code. */
    fun toggleBackupCode() =
        _uiState.update { it.copy(useBackupCode = !it.useBackupCode, mfaCode = "", backupCode = "", errorMessage = null) }

    /** Cancel the MFA step and return to the sign-in form. */
    fun cancelMfa() = _uiState.update {
        it.copy(mfaRequired = false, mfaCode = "", useBackupCode = false, backupCode = "", errorMessage = null)
    }

    /** Submit the 6-digit authenticator code (or a backup code) to finish an MFA-gated sign-in. */
    fun submitMfa() {
        if (_uiState.value.useBackupCode) return submitBackupCode()
        val code = _uiState.value.mfaCode
        if (code.length != TOTP_CODE_LENGTH || _uiState.value.isSubmitting) return
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = authRepository.resolveMfa(code)) {
                is AppResult.Success -> _uiState.update { it.copy(isSubmitting = false, mfaRequired = false, signedIn = true) }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = saidBy(result.error, R.string.p_incorrect_code))
                }
            }
        }
    }

    /**
     * Lost authenticator: a backup code (with the password already entered) turns
     * 2FA off server-side and signs in. The shell then prompts to set 2FA up again.
     */
    private fun submitBackupCode() {
        val s = _uiState.value
        if (s.backupCode.isBlank() || s.isSubmitting) return
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = authRepository.signInWithBackupCode(s.email, s.password, s.backupCode)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, mfaRequired = false, useBackupCode = false, backupCode = "", signedIn = true)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = saidBy(result.error, R.string.p_wrong_backup_code))
                }
            }
        }
    }
}

/** The error in the app's own words when its reason is known, else as it came, else [fallback]. */
private fun saidBy(error: Throwable, fallback: Int): String = serverWords(error) ?: error.message ?: str(fallback)
