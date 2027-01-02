package com.shahaabapps.watchdog.feature.deskshots

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.deskshots.DeskShotsConfig
import com.shahaabapps.core.firebase.deskshots.DeskShotsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The parent's control over a computer's regular screenshots: on/off and how often. */
@HiltViewModel
class DeskShotsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: DeskShotsRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    val config: StateFlow<DeskShotsConfig> = repository.observe(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeskShotsConfig())

    fun setOn(on: Boolean) = write(config.value.copy(on = on))

    fun setEveryMinutes(minutes: Int) = write(config.value.copy(everyMinutes = minutes))

    private fun write(next: DeskShotsConfig) {
        viewModelScope.launch { repository.set(childId, next) }
    }
}
