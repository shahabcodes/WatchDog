package com.shahaabapps.watchdog.feature.alerts

import android.content.Context
import com.shahaabapps.core.firebase.child.KidDirectory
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
 * history is empty at once ([held]), and [undo] brings it back untouched. It outlives
 * the page, so leaving the Inbox still clears the list.
 */
@Singleton
class InboxClears @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val geofenceRepository: GeofenceRepository,
    private val kids: KidDirectory,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = HashMap<String, Job>()
    private val _held = MutableStateFlow<Map<String, Long>>(emptyMap())

    /** The children whose list was cleared a moment ago and not removed yet, each with the moment it was cleared. */
    val held: StateFlow<Map<String, Long>> = _held.asStateFlow()

    /** Hides [childId]'s history now and removes it (on every phone of theirs) once the hold is over. */
    fun hold(childId: String) {
        _held.value = _held.value + (childId to System.currentTimeMillis())
        jobs[childId]?.cancel()
        jobs[childId] = scope.launch {
            delay(HOLD_MS)
            jobs.remove(childId)
            BellLog.markCleared(appContext, childId)
            runCatching { kids.phonesOf(childId).forEach { geofenceRepository.clearEvents(it) } }
            _held.value = _held.value - childId
        }
    }

    /** Takes back a held clear. False when the list was already removed. */
    fun undo(childId: String): Boolean {
        val job = jobs.remove(childId) ?: return false
        job.cancel()
        _held.value = _held.value - childId
        return true
    }

    companion object {
        /** As long as a note with Undo stays up, and a moment more so its last tap still counts. */
        const val HOLD_MS = AskAnswers.HOLD_MS
    }
}
