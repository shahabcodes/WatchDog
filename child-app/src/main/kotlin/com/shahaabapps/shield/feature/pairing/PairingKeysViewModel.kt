package com.shahaabapps.shield.feature.pairing

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * What the pairing screen shows: this device's public key (pinned by the parent
 * from the QR) and a server-issued single-use pairing code, refreshed shortly
 * before it expires so the screen always shows a working code.
 */
@HiltViewModel
class PairingKeysViewModel @Inject constructor(
    private val e2eeManager: E2eeManager,
    private val childRepository: ChildRepository,
    private val authRepository: AuthRepository,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: Context,
    private val diagnostics: DiagnosticsLogger,
) : ViewModel() {

    private val _restoring = MutableStateFlow(false)
    /** A parent restored this phone as an existing child; signing in as it. */
    val restoring: StateFlow<Boolean> = _restoring.asStateFlow()
    private val _publicKeyB64 = MutableStateFlow<String?>(null)
    val publicKeyB64: StateFlow<String?> = _publicKeyB64.asStateFlow()

    private val _code = MutableStateFlow<String?>(null)
    val code: StateFlow<String?> = _code.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.Default) {
            _publicKeyB64.value = runCatching { e2eeManager.myPublicKeyB64() }.getOrNull()
        }
        // A parent may restore this reinstalled phone as the child it was before:
        // the server leaves a one-time sign-in for this install.
        authRepository.currentUserIdOrNull()?.let { installId ->
            viewModelScope.launch {
                val token = childRepository.observeRestoreToken(installId).filterNotNull().first()
                _restoring.value = true
                diagnostics.info("restore", "restore token received install=$installId")
                val signIn = authRepository.signInWithCustomToken(token)
                if (signIn is AppResult.Success) {
                    diagnostics.info("restore", "signed in as restored child=${signIn.data} from install=$installId")
                    val done = childRepository.completeRestore(installId)
                    if (done is AppResult.Failure) diagnostics.error("restore", "completeRestore failed", done.error)
                    e2eeManager.clearSession()
                    restartApp()
                } else {
                    diagnostics.error("restore", "restore sign-in failed install=$installId", (signIn as? AppResult.Failure)?.error)
                    _restoring.value = false
                    _error.value = str(R.string.k_couldnt_restore_this_phone_ask_the)
                }
            }
        }
        // A parent's scan uses up the code shown. Once that request is answered
        // (or Deny was tapped), get a fresh code straight away instead of leaving
        // a dead one up for up to 10 minutes.
        val refreshNow = Channel<Unit>(Channel.CONFLATED)
        authRepository.currentUserIdOrNull()?.let { childId ->
            viewModelScope.launch {
                var hadRequest = false
                childRepository.observeParentRequests(childId).collect { requests ->
                    if (hadRequest && requests.isEmpty()) refreshNow.trySend(Unit)
                    hadRequest = requests.isNotEmpty()
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                when (val r = childRepository.startPairing()) {
                    is AppResult.Success -> {
                        _code.value = r.data.code
                        _error.value = null
                        // Refresh ~30 s before expiry (codes last ~10 minutes).
                        val ttl = r.data.expiresAtMillis - System.currentTimeMillis()
                        withTimeoutOrNull((ttl - REFRESH_MARGIN_MS).coerceIn(MIN_REFRESH_MS, MAX_REFRESH_MS)) {
                            refreshNow.receive()
                        }
                    }
                    is AppResult.Failure -> {
                        _code.value = null
                        _error.value = str(R.string.k_couldnt_get_a_pairing_code_check)
                        delay(RETRY_MS)
                    }
                }
            }
        }
    }

    /** Every screen and service read the old account id at start: start over as the restored child. */
    private fun restartApp() {
        val intent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        appContext.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }

    private companion object {
        const val REFRESH_MARGIN_MS = 30_000L
        const val MIN_REFRESH_MS = 60_000L
        const val MAX_REFRESH_MS = 9 * 60_000L
        const val RETRY_MS = 15_000L
    }
}
