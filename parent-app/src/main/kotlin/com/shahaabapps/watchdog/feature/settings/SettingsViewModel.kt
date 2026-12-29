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
import kotlinx.coroutines.launch
import javax.inject.Inject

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

    private val _resetMessage = MutableStateFlow<String?>(null)
    /** Set after a reset-email attempt; shown to the user, then cleared. */
    val resetMessage: StateFlow<String?> = _resetMessage.asStateFlow()

    private val _sendingReset = MutableStateFlow(false)
    val sendingReset: StateFlow<Boolean> = _sendingReset.asStateFlow()

    fun sendPasswordReset() {
        val target = email ?: return
        if (_sendingReset.value) return
        _sendingReset.value = true
        viewModelScope.launch {
            _resetMessage.value = when (val result = authRepository.sendPasswordReset(target)) {
                is AppResult.Success -> str(R.string.p_password_reset_link_sent_to_x, target)
                is AppResult.Failure -> serverWords(result.error) ?: result.error.message ?: str(R.string.p_couldnt_send_the_reset_email)
            }
            _sendingReset.value = false
        }
    }

    fun clearResetMessage() { _resetMessage.value = null }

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
