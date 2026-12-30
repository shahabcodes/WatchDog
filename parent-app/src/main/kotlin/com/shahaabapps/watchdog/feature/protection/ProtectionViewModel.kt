package com.shahaabapps.watchdog.feature.protection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.watchdog.feature.focus.SaveNote
import com.shahaabapps.watchdog.feature.focus.tellSaved
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProtectionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val protectionRepository: ProtectionRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    /**
     * The saved settings, or null until they have really been read. Nothing may be
     * shown or edited as "off" before that: the sheet used to open on the defaults
     * and Save wrote them over the real ones.
     */
    val settings: StateFlow<ProtectionSettings?> = protectionRepository.observe(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Move an old PIN hash out of the child-readable doc to the server-only
        // store, once, so the parent doesn't have to re-enter the PIN.
        viewModelScope.launch {
            protectionRepository.observe(childId)
                .first { it.needsPinMigration }
            protectionRepository.migratePin(childId)
        }
    }

    /** Which alerts parents get for this child. */
    val alerts: StateFlow<AlertSettings?> = protectionRepository.observeAlerts(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * [newPin] is the plaintext PIN to (re)set, or null to keep the existing one. [note] is said once
     * everything is saved; that something was not is said either way.
     */
    fun save(
        uninstallBlocked: Boolean,
        blockNewApps: Boolean,
        lockSettings: Boolean,
        multiWindowBlock: MultiWindowBlock,
        newPin: String?,
        alerts: AlertSettings,
        newAppsBlocked: Boolean = false,
        note: SaveNote? = null,
    ) {
        viewModelScope.launch {
            val saved =
                protectionRepository.save(childId, uninstallBlocked, blockNewApps, lockSettings, multiWindowBlock, newPin, newAppsBlocked)
            val shown = this@ProtectionViewModel.alerts.value
            val told = if (shown != null && alerts != shown) protectionRepository.saveAlerts(childId, alerts) else saved
            tellSaved(saved is AppResult.Success && told is AppResult.Success, note)
        }
    }
}
