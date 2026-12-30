package com.shahaabapps.watchdog.feature.protection

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.SaveNote
import com.shahaabapps.watchdog.feature.focus.tellSaved
import com.shahaabapps.watchdog.feature.overview.alertsFor
import com.shahaabapps.watchdog.feature.overview.protectionPutBack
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
            tellSaved(saved is AppResult.Success && told is AppResult.Success, note)?.let { undoNote = it }
        }
    }

    /** The note last put up with Undo. Its Undo saves through this model, so it goes when the model does. */
    private var undoNote: Long? = null

    override fun onCleared() {
        undoNote?.let(OkToasts::clear)
    }

    /**
     * Undo of a choice that went from [before] to [after]: only what changed between the two is written back
     * over what is saved now, and "Put back" is said once it is. The PIN and the alerts stay as they are.
     */
    fun putBack(before: ProtectionSettings, after: ProtectionSettings) {
        val now = settings.value ?: return
        val tell = alerts.value ?: return
        val next = protectionPutBack(now, before, after)
        val said = SaveNote(str(R.string.pw_put_back))
        save(next.uninstallBlocked, next.blockNewApps, next.lockSettings, next.multiWindowBlock, null, tell, next.newAppsBlocked, said)
    }

    /** Undo of alert switches turned from [before] to [after]: those switches go back, the other alerts stay. */
    fun putAlertsBack(before: AlertSettings, after: AlertSettings) {
        val now = settings.value ?: return
        val tell = alerts.value ?: return
        val next = alertsFor(tell, shown = after, edited = before)
        val said = SaveNote(str(R.string.pw_put_back))
        save(now.uninstallBlocked, now.blockNewApps, now.lockSettings, now.multiWindowBlock, null, next, now.newAppsBlocked, said)
    }
}
