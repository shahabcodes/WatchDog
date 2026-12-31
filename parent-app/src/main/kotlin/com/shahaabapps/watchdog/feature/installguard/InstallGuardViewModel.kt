package com.shahaabapps.watchdog.feature.installguard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.SaveNote
import com.shahaabapps.watchdog.feature.focus.savedNote
import com.shahaabapps.watchdog.feature.focus.tellSaved
import com.shahaabapps.watchdog.feature.usage.toChildLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InstallGuardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val installGuardRepository: InstallGuardRepository,
    appRulesRepository: AppRulesRepository,
    childRepository: ChildRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    /** Whose phone the screen is about ("Leo"), or null until known. */
    val childName: StateFlow<String?> = childRepository.observeChild(childId)
        .map { it?.toChildLabel()?.name }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * The saved policy; null until the first read arrives (the live guide waits
     * for it). Every change is made to this value, so it must be the one the
     * screen collects: a second, uncollected flow would stay at the defaults
     * and each save would wipe the list and switch the guard off.
     */
    val loadedGuard: StateFlow<InstallGuard?> = installGuardRepository.observe(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val installedApps: StateFlow<List<InstalledApp>> = appRulesRepository.observeInstalledApps(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Saves [transform] of the saved policy; nothing before it has loaded. [note] is said once it is
     * saved; that it was not is said either way.
     */
    private fun update(note: SaveNote? = null, transform: (InstallGuard) -> InstallGuard) {
        val current = loadedGuard.value ?: return
        val next = transform(current)
        viewModelScope.launch {
            tellSaved(installGuardRepository.setGuard(childId, next) is AppResult.Success, note)?.let { undoNote = it }
        }
    }

    /** The note last put up with Undo. Its Undo saves through this model, so it goes when the model does. */
    private var undoNote: Long? = null

    override fun onCleared() {
        undoNote?.let(OkToasts::clear)
    }

    /**
     * Switching the guard off can be undone from its note, which switches it on again. Switching it on is not:
     * taking that back would switch it off.
     */
    fun setEnabled(enabled: Boolean) {
        val wasOn = loadedGuard.value?.enabled == true
        val back = { update(SaveNote(str(R.string.pw_put_back))) { it.copy(enabled = true) } }
        val undo: (() -> Unit)? = if (wasOn && !enabled) back else null
        update(SaveNote(str(R.string.pw_saved), undo)) { it.copy(enabled = enabled) }
    }

    fun setAllowlistMode(allowlist: Boolean) = update(savedNote()) { it.copy(allowlist = allowlist) }

    /** One app ticked or unticked: the tick itself is the answer, so only a failed save is said. */
    fun togglePackage(pkg: String, on: Boolean) = toggle(pkg, on, note = null)

    /** A package typed by name: it may be far down the list, so that it was added is said. */
    fun addPackage(pkg: String) = toggle(pkg, on = true, note = SaveNote(str(R.string.qr_added_to_the_list)))

    private fun toggle(pkg: String, on: Boolean, note: SaveNote?) = update(note) {
        val set = it.packages.toMutableList()
        if (on) { if (pkg !in set) set.add(pkg) } else set.remove(pkg)
        it.copy(packages = set)
    }
}
