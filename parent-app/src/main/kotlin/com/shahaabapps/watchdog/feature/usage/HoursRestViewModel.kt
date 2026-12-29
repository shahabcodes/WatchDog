package com.shahaabapps.watchdog.feature.usage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.model.FocusSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Keep reading this long after the page is left, so a turn of the screen does not read again. */
private const val STOP_AFTER_MS = 5_000L

/**
 * The child's bedtime and school time, for the ready-made times of an app's
 * "Hours" ("After school", "Not at night"). Null until they have been read, and
 * when they can't be: those chips are then not offered. Nothing is written here.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HoursRestViewModel @Inject constructor(private val focusRepository: FocusRepository) : ViewModel() {
    private val childId = MutableStateFlow("")

    /** The device whose bedtime and school time are read. */
    fun show(id: String) {
        childId.value = id
    }

    val rest: StateFlow<FocusSettings?> = childId
        .flatMapLatest { id ->
            if (id.isBlank()) flowOf<FocusSettings?>(null) else focusRepository.observeSaved(id).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), null)
}
