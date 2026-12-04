package com.shahaabapps.shield.location

import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.model.LocationStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The location-pipeline diagnostic reported to the parent (plaintext). */
internal class LocationStatusRecorder(
    private val scope: CoroutineScope,
    private val deviceRepository: DeviceRepository,
) {
    @Volatile var state = "stopped"
    @Volatile var outcome = ""
    @Volatile var outcomeMillis = 0L
    @Volatile var lastFixMillis = 0L
    @Volatile var lastPublishMillis = 0L
    @Volatile var lastAccuracy = 0f
    @Volatile private var lastStatusWriteMillis = 0L

    fun snapshot() = LocationStatus(
        state = state,
        lastOutcome = outcome,
        lastOutcomeMillis = outcomeMillis,
        lastFixMillis = lastFixMillis,
        lastPublishMillis = lastPublishMillis,
        lastAccuracyMeters = lastAccuracy,
        updatedAtMillis = System.currentTimeMillis(),
    )

    /** Publish the location diagnostic (throttled unless [force]). */
    fun record(childId: String, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastStatusWriteMillis < STATUS_WRITE_MIN_MS) return
        lastStatusWriteMillis = now
        val snap = snapshot()
        scope.launch { runCatching { deviceRepository.updateLocationStatus(childId, snap) } }
    }

    private companion object {
        // Min gap between location-diagnostic writes (state changes force a write).
        const val STATUS_WRITE_MIN_MS = 60_000L
    }
}
