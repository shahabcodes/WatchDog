package com.shahaabapps.watchdog.feature.childlocks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.KidDirectory
import com.shahaabapps.core.firebase.childlock.ChildLockRepository
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceNameOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * A restriction added on one of the child's phones. [phone] names it when there
 * are several; [ids] are all the restrictions it stands for (ChildLocks.rows).
 */
data class PhoneLock(val childId: String, val phone: String, val lock: ChildLock, val ids: List<String> = listOf(lock.id))

/**
 * The restrictions added on the child's phones in Shield. The phone can only add
 * them; a parent removes them here.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChildLocksViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ChildLockRepository,
    private val kids: KidDirectory,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    /** Every phone of this child, then each one's restrictions, newest first. */
    val locks: StateFlow<List<PhoneLock>?> = flow { emit(kids.phonesOf(childId)) }
        .flatMapLatest { phones ->
            combine(
                phones.map { phone ->
                    repository.observe(phone).map { list ->
                        val label = if (phones.size > 1) deviceNameOf(kids.labelOf(phone)).ifBlank { str(R.string.p_another_phone) } else ""
                        ChildLocks.rows(list).map { PhoneLock(phone, label, it.lock, it.ids) }
                    }
                },
            ) { lists -> lists.toList().flatten().sortedByDescending { it.lock.createdAtMillis } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun remove(item: PhoneLock) {
        viewModelScope.launch {
            // Every restriction behind the row: removing only the newest would leave the older one on.
            val failed = item.ids.map { repository.remove(item.childId, it) }.any { it is AppResult.Failure }
            if (failed) _error.value = str(R.string.p_couldnt_remove_it_check_the)
        }
    }

    fun clearError() {
        _error.value = null
    }
}
