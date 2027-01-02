package com.shahaabapps.watchdog.feature.deskshots

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A stretch of desktop screenshots close together in time, newest first. */
data class DeskSession(
    val entries: List<DeskEntry>,
) {
    val startMillis: Long get() = entries.last().capturedAtMillis
    val endMillis: Long get() = entries.first().capturedAtMillis
}

data class DeskShotsGalleryUiState(
    val sessions: List<DeskSession> = emptyList(),
    val loaded: Boolean = false,
)

@HiltViewModel
class DeskShotsGalleryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    deskShotSync: DeskShotSync,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])
    private val parentUid: String get() = authRepository.currentUserIdOrNull() ?: "unknown"

    private val entries = MutableStateFlow<List<DeskEntry>>(emptyList())

    val uiState: StateFlow<DeskShotsGalleryUiState> = entries
        .map { DeskShotsGalleryUiState(sessions = sessionsOf(it), loaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeskShotsGalleryUiState())

    /** Reload requests, merged: shots arrive one by one, often many at once. */
    private val reloads = Channel<Unit>(Channel.CONFLATED)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            reloads.receiveAsFlow().collect {
                entries.value = LocalDeskShotStore.list(context, parentUid, childId)
                delay(RELOAD_GAP_MS)
            }
        }
        refresh()
        viewModelScope.launch { deskShotSync.run(childId) { refresh() } }
    }

    fun delete(entry: DeskEntry) = delete(listOf(entry))

    /** Deletes these captures from this phone (they won't download again). */
    fun delete(toDelete: Collection<DeskEntry>) {
        if (toDelete.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            LocalDeskShotStore.delete(toDelete, context, parentUid, childId)
            entries.value = LocalDeskShotStore.list(context, parentUid, childId)
        }
    }

    private fun refresh() {
        reloads.trySend(Unit)
    }

    private companion object {
        /** Captures this close together belong to the same stretch. */
        const val SESSION_GAP_MS = 15 * 60_000L
        /** At most this often while shots stream in (the first one shows at once). */
        const val RELOAD_GAP_MS = 250L

        fun sessionsOf(entries: List<DeskEntry>): List<DeskSession> {
            val sessions = mutableListOf<DeskSession>()
            var current = mutableListOf<DeskEntry>()
            for (e in entries) { // newest first
                val last = current.lastOrNull()
                if (last != null && last.capturedAtMillis - e.capturedAtMillis > SESSION_GAP_MS) {
                    sessions += DeskSession(current)
                    current = mutableListOf()
                }
                current += e
            }
            if (current.isNotEmpty()) sessions += DeskSession(current)
            return sessions
        }
    }
}
