package com.shahaabapps.core.firebase.usage

import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * The child's "today": Shield files screen time under the date in the child's
 * home time zone, so the parent must read the same day. It used to use the
 * parent phone's own date, fixed when the screen opened, which read the wrong
 * day across time zones and after midnight.
 */
class ChildDay @Inject constructor(
    private val zones: ChildTimeZoneRepository,
) {
    fun today(childId: String): Flow<LocalDate> =
        combine(zones.observe(childId).onStart { emit(null) }, minuteTicks()) { zoneId, _ ->
            val zone = zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
            LocalDate.now(zone)
        }.distinctUntilChanged()

    private fun minuteTicks(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(60_000)
        }
    }
}

/**
 * What counts as screen time, the same on every screen: minutes in apps on the
 * child's app list. The home screen, the lock screen and system pop-ups are left
 * out (the week chart counted them and showed more than today's total).
 */
fun screenTimeMinutes(usage: Map<String, Int>, knownPackages: Set<String>): Int =
    if (knownPackages.isEmpty()) 0 else usage.filterKeys { it in knownPackages }.values.sum()
