package com.shahaabapps.watchdog.feature.alerts

import android.content.Context
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.watchdog.messaging.BellLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * "Clear the list" in the Inbox, held for [HOLD_MS] before anything is removed: the
 * family's history is empty at once ([held]), and [undo] brings it back untouched. It
 * outlives the page, so leaving the Inbox still clears the list.
 */
@Singleton
class InboxClears @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val geofenceRepository: GeofenceRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    /** The devices whose history the held clear removes. */
    private var phones: Set<String> = emptySet()
    private val _held = MutableStateFlow<Long?>(null)

    /** The moment the list was cleared, while that clear is not done yet; null when nothing is held. */
    val held: StateFlow<Long?> = _held.asStateFlow()

    /** Hides the history of [phoneIds] (every device of every child) now and removes it once the hold is over. */
    fun hold(phoneIds: Collection<String>) {
        // A second clear while one is held starts the wait again, for the devices of both.
        phones = phones + phoneIds
        _held.value = System.currentTimeMillis()
        job?.cancel()
        job = scope.launch {
            delay(HOLD_MS)
            val all = phones
            phones = emptySet()
            job = null
            all.forEach { BellLog.markCleared(appContext, it) }
            all.forEach { phone -> runCatching { geofenceRepository.clearEvents(phone) } }
            _held.value = null
        }
    }

    /** Takes back a held clear. False when the list was already removed. */
    fun undo(): Boolean {
        val waiting = job ?: return false
        waiting.cancel()
        job = null
        phones = emptySet()
        _held.value = null
        return true
    }

    companion object {
        /** As long as a note with Undo stays up, and a moment more so its last tap still counts. */
        const val HOLD_MS = AskAnswers.HOLD_MS
    }
}
