package com.shahaabapps.core.firebase.usage

import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import java.time.Clock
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
        combine(zones.observe(childId).onStart { emit(null) }, tickerFlow(TICK_MS)) { zoneId, _ ->
            childDate(zoneId)
        }.distinctUntilChanged()

    internal companion object {
        private const val TICK_MS = 60_000L

        /**
         * The date now in [zoneId] (an IANA id); the phone's own zone when it is
         * unset or not a zone Java knows.
         */
        fun childDate(zoneId: String?, clock: Clock = Clock.systemDefaultZone()): LocalDate {
            val zone = zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: clock.zone
            return LocalDate.now(clock.withZone(zone))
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
