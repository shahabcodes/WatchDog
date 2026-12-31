package com.shahaabapps.watchdog.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.datastore.ThemePreferences
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AccentPalette
import com.shahaabapps.core.ui.theme.ThemeMode
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.WeekendMover
import com.shahaabapps.watchdog.feature.focus.WeekendOffer
import com.shahaabapps.watchdog.messaging.serverWords
import com.shahaabapps.watchdog.util.MapStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Two-step sign-in as Settings says it: off, or on with the backup codes left ([codesLeft] is null while that is unknown). */
data class TwoStepLine(val on: Boolean, val codesLeft: Int?)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val themePreferences: ThemePreferences,
    private val authRepository: AuthRepository,
    private val weekendMover: WeekendMover,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = themePreferences.themeModeName
        .map { runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    val accentPalette: StateFlow<AccentPalette> = themePreferences.accentPaletteName
        .map { runCatching { AccentPalette.valueOf(it) }.getOrDefault(AccentPalette.GUARDIAN) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccentPalette.GUARDIAN)

    val mapStyle: StateFlow<MapStyle> = themePreferences.mapStyleName
        .map { MapStyle.from(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapStyle.DEFAULT)

    val email: String? = authRepository.currentUserEmail()

    /** Whose lock on Okiddo the switch turns on and off. */
    val uid: String? = authRepository.currentUserIdOrNull()

    private val _resetMessage = MutableStateFlow<String?>(null)
    /** Set after a reset-email attempt; shown to the user, then cleared. */
    val resetMessage: StateFlow<String?> = _resetMessage.asStateFlow()

    private val _resetSentTo = MutableStateFlow<String?>(null)
    /** The address a reset link has just gone to: "Check your inbox" is shown for it ([ResetSentScreen]) until it is cleared. */
    val resetSentTo: StateFlow<String?> = _resetSentTo.asStateFlow()

    private val _resetProblem = MutableStateFlow<String?>(null)
    /** Why the last reset link did not go; null while one is being sent and once it has gone. */
    val resetProblem: StateFlow<String?> = _resetProblem.asStateFlow()

    private val _sendingReset = MutableStateFlow(false)
    val sendingReset: StateFlow<Boolean> = _sendingReset.asStateFlow()

    fun sendPasswordReset() {
        val target = email ?: return
        if (_sendingReset.value) return
        _sendingReset.value = true
        _resetProblem.value = null
        viewModelScope.launch {
            val problem = when (val result = authRepository.sendPasswordReset(target)) {
                is AppResult.Success -> null
                is AppResult.Failure -> serverWords(result.error) ?: result.error.message ?: str(R.string.p_couldnt_send_the_reset_email)
            }
            _resetMessage.value = problem ?: str(R.string.p_password_reset_link_sent_to_x, target)
            _resetProblem.value = problem
            if (problem == null) _resetSentTo.value = target
            _sendingReset.value = false
        }
    }

    fun clearResetMessage() { _resetMessage.value = null }

    /** "Check your inbox" was left: what it said is not said again on Settings. */
    fun clearResetSent() {
        _resetSentTo.value = null
        _resetProblem.value = null
        _resetMessage.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themePreferences.setThemeModeName(mode.name) }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { themePreferences.setAccentPaletteName(palette.name) }
    }

    fun setMapStyle(style: MapStyle) {
        viewModelScope.launch { themePreferences.setMapStyleName(style.name) }
    }

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    private val _twoStep = MutableStateFlow<TwoStepLine?>(null)
    /** What Settings says under "Two-step sign-in"; null until it has been read, so nothing is guessed. Read-only. */
    val twoStep: StateFlow<TwoStepLine?> = _twoStep.asStateFlow()

    /** Reads whether two-step sign-in is on, and then how many backup codes are left. Called each time Settings shows. */
    fun refreshTwoStep() {
        val on = authRepository.isMfaEnrolled()
        _twoStep.update { before -> TwoStepLine(on, before?.codesLeft?.takeIf { on }) }
        if (!on) return
        viewModelScope.launch {
            val left = (authRepository.backupCodeStatus() as? AppResult.Success)?.data?.remaining
            if (left != null && authRepository.isMfaEnrolled()) _twoStep.value = TwoStepLine(on = true, codesLeft = left)
        }
    }

    private val _weekendOffer = MutableStateFlow<WeekendOffer?>(null)
    /** Set after the weekend changed while a child's school time is still on the old school days: asks whether to move it. */
    internal val weekendOffer: StateFlow<WeekendOffer?> = _weekendOffer.asStateFlow()

    private val _weekendMoveFailed = MutableStateFlow(false)
    /** True when the school times could not be moved; shown, then cleared. */
    val weekendMoveFailed: StateFlow<Boolean> = _weekendMoveFailed.asStateFlow()

    private var weekendJob: Job? = null

    /** The weekend's days went from [oldWeekend] to [newWeekend] (1 = Monday): look for school times to move. */
    fun weekendChanged(oldWeekend: Set<Int>, newWeekend: Set<Int>) {
        // Only the last choice counts when the parent taps through the chips.
        weekendJob?.cancel()
        _weekendOffer.value = null
        if (oldWeekend == newWeekend) return
        weekendJob = viewModelScope.launch { _weekendOffer.value = weekendMover.offer(oldWeekend, newWeekend) }
    }

    /** "Move": the school times of the open question go to the new school days. */
    fun moveSchoolTimes() {
        val offer = _weekendOffer.value ?: return
        _weekendOffer.value = null
        viewModelScope.launch { if (!weekendMover.move(offer)) _weekendMoveFailed.value = true }
    }

    /** "Leave them": the school times stay on the days they have. */
    fun leaveSchoolTimes() { _weekendOffer.value = null }

    fun clearWeekendMoveFailed() { _weekendMoveFailed.value = false }
}
