package com.shahaabapps.watchdog.feature.installguard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.installguard.InstallGuardRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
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

    /** Saves [transform] of the saved policy; nothing before it has loaded. */
    private fun update(transform: (InstallGuard) -> InstallGuard) {
        val current = loadedGuard.value ?: return
        val next = transform(current)
        viewModelScope.launch { installGuardRepository.setGuard(childId, next) }
    }

    fun setEnabled(enabled: Boolean) = update { it.copy(enabled = enabled) }

    fun setAllowlistMode(allowlist: Boolean) = update { it.copy(allowlist = allowlist) }

    fun togglePackage(pkg: String, on: Boolean) = update {
        val set = it.packages.toMutableList()
        if (on) { if (pkg !in set) set.add(pkg) } else set.remove(pkg)
        it.copy(packages = set)
    }
}
