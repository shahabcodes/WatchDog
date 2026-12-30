package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.OwnRingStops
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.withTimeoutOrNull

/** How the Ring sheet follows a ring it started, and stops it. */
internal class RingFollow(
    /** True once the child stopped the ring on the devices that were rung (all of the children's, or only those given). */
    val answered: (keys: Set<String>, only: Set<String>) -> Flow<Boolean>,
    /** Stops the ring on those devices; hears whether every one took it. */
    val stop: (keys: Set<String>, only: Set<String>, onDone: (Boolean) -> Unit) -> Unit,
)

/**
 * What has been seen of a ring since the sheet began to follow it: whether it [rang], and whether
 * it is [over]. A ring that was never seen on is not over: what is read first can be the ring
 * before this one, which ended long ago.
 */
internal data class RingHeard(val rang: Boolean = false, val over: Boolean = false) {
    /** The same, after the ring is read as [on] or off. Ringing again starts it over. */
    fun next(on: Boolean): RingHeard = RingHeard(rang = rang || on, over = rang && !on)
}

/** True once the ring on [phones] was seen going and has ended on all of them. A read that failed says nothing. */
internal fun ringOver(repository: DeviceRepository, phones: List<String>): Flow<Boolean> {
    if (phones.isEmpty()) return flowOf(false)
    val going = combine(
        phones.map { phone -> repository.observeRing(phone).mapNotNull { it?.active }.onStart { emit(false) } },
    ) { all -> all.any { it } }
    return going.runningFold(RingHeard()) { heard, on -> heard.next(on) }.map { it.over }.distinctUntilChanged()
}

/**
 * Stops the ring on [phones], and notes it so that this phone is not told "they stopped the ring"
 * about its own stop. False when a device did not take it in time.
 */
internal suspend fun stopRings(repository: DeviceRepository, phones: List<String>): Boolean {
    val results = phones.map { phone ->
        OwnRingStops.memory.stopped(System.currentTimeMillis())
        withTimeoutOrNull(STOP_WAIT_MS) { repository.clearRing(phone) }
    }
    return phones.isNotEmpty() && results.all { it is AppResult.Success }
}

/** What is said once it was stopped from here: "Stopped ringing Leo's phone", "Stopped ringing Leo's tablet", "Stopped ringing Leo". */
internal fun stoppedLabel(who: String, device: String?, merged: Boolean = false): String = when {
    device != null -> str(R.string.qd_stopped_ringing_x_x, who, device)
    merged -> str(R.string.qd_stopped_ringing_x, who)
    else -> str(R.string.qd_stopped_ringing_x_phone, who)
}

/** How long one device's stop may take before it is said not to have gone through. */
private const val STOP_WAIT_MS = 8_000L
