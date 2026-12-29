package com.shahaabapps.shield.feature.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.childlock.ChildLockRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.PhoneLocks
import com.shahaabapps.shield.feature.loaded
import com.shahaabapps.shield.feature.retrying
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PhoneLocksState(
    /** Restrictions added on this phone, oldest first. */
    val locks: List<ChildLock> = emptyList(),
    /** Apps on this phone (Shield excluded), by name. Null until they load. */
    val apps: List<InstalledApp>? = null,
    /** The protection in force (the parent's, with this phone's on top). Null until it loads. */
    val protection: ProtectionSettings? = null,
    /**
     * A parent is linked: only then can anyone remove what's added. Null while that
     * isn't known yet (still loading, or the read failed and is being tried again),
     * which is not the same as "no parent".
     */
    val supervised: Boolean? = null,
) {
    companion object {
        /** Nobody is signed in: nothing to wait for, and no parent to remove anything. */
        val SignedOut = PhoneLocksState(apps = emptyList(), protection = ProtectionSettings(), supervised = false)
    }
}

/** Where "Added on this phone" gets its state. Any of these may take a while, or fail. */
internal data class PhoneLocksSources(
    val locks: Flow<List<ChildLock>>,
    val apps: Flow<List<InstalledApp>>,
    val protection: Flow<ProtectionSettings>,
    val child: Flow<ChildAccount?>,
)

/**
 * The state behind "Add a restriction". Whether a parent is linked stays unknown
 * (null) until this phone's own record is read: a record that can't be read comes
 * back as null too, and that used to read as "Link a parent first" on a linked phone.
 */
internal fun phoneLocksState(sources: PhoneLocksSources, shieldPackage: String): Flow<PhoneLocksState> = combine(
    sources.locks.retrying(),
    sources.apps.loaded(),
    sources.protection.loaded(),
    sources.child.retrying().map { it?.isLinked }.onStart { emit(null) },
) { locks, apps, protection, supervised ->
    PhoneLocksState(
        locks = locks,
        apps = apps?.filter { it.packageName != shieldPackage }?.sortedBy { it.label.ifBlank { it.packageName }.lowercase() },
        protection = protection,
        supervised = supervised,
    )
}

/** Shield's "Added on this phone": the list, and adding to it (never removing). */
@HiltViewModel
class PhoneLocksViewModel @Inject constructor(
    authRepository: AuthRepository,
    phoneLocks: PhoneLocks,
    appRulesRepository: AppRulesRepository,
    childRepository: ChildRepository,
    private val repository: ChildLockRepository,
) : ViewModel() {

    private val childId: String? = authRepository.currentUserIdOrNull()

    val state: StateFlow<PhoneLocksState> = (
        if (childId == null) {
            flowOf(PhoneLocksState.SignedOut)
        } else {
            phoneLocksState(
                PhoneLocksSources(
                    locks = phoneLocks.locks(childId),
                    apps = appRulesRepository.observeInstalledApps(childId),
                    protection = phoneLocks.protection(childId),
                    child = childRepository.observeChild(childId),
                ),
                shieldPackage = SHIELD,
            )
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhoneLocksState())

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    /** Adds [lock]; [done] gets null when it's saved, else what went wrong. */
    fun add(lock: ChildLock, done: (String?) -> Unit) {
        val id = childId ?: return done(str(R.string.kx_okiddo_kids_isnt_signed_in))
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            val r = repository.add(id, lock.copy(createdAtMillis = System.currentTimeMillis()))
            _saving.value = false
            done(if (r is AppResult.Success) null else str(R.string.kx_couldnt_add_it))
        }
    }

    private companion object {
        const val SHIELD = "com.shahaabapps.shield"
    }
}
