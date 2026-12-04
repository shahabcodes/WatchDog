package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.LocationStatus
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS

// The service refreshes its diagnostic every ~2 min while alive; if it hasn't
// in a while, the location service itself has stopped running.
private const val SERVICE_STALE_MS = 8 * MINUTE_MS
private const val FIX_STALE_MS = 30 * MINUTE_MS

/** Why location might be stale: the exact cause, fix hints, and whether all is well. */
internal data class LocationHealth(val healthy: Boolean, val exact: String?, val hints: List<String>) {
    /** Something the parent should act on (shown on the dashboard only then). */
    val needsAttention: Boolean get() = !healthy && (exact != null || hints.isNotEmpty())
}

/**
 * Diagnoses why the child's location might not be updating, from the signals the
 * child reports (online/last-seen, last fix age, and the device-state flags in
 * [com.shahaabapps.core.model.DevicePermissions]). Lists concrete problems with a
 * fix hint, or a green "all good" when nothing is wrong.
 */
internal fun locationHealth(
    online: Boolean,
    lastSeenMillis: Long,
    locationTimestampMillis: Long,
    perms: DevicePermissions?,
    status: LocationStatus?,
    now: Long = System.currentTimeMillis(),
): LocationHealth {
    // The exact, factual cause (from the child's own pipeline report), if we have one.
    val exact: String? = status?.let { s -> serviceCause(s, now) ?: fixCause(s, now) }

    // Secondary heuristic hints from the reported device state (what to fix).
    val hints = buildList {
        if (!online && status == null) {
            add("Device looks offline — last seen ${healthAgo(lastSeenMillis, now)}. It may be off or without internet.")
        }
        perms?.let { addAll(permissionHints(it)) }
        // Fallback when there's no exact report yet (e.g. child on an older build).
        if (status == null) staleFixHint(online, locationTimestampMillis, now)?.let(::add)
    }

    val healthy = exact?.startsWith("Location is updating normally") == true ||
        (exact == null && status == null && hints.isEmpty() && online)
    return LocationHealth(healthy, exact, hints)
}

/** The location service isn't running, or can't: why, from its own report. */
private fun serviceCause(s: LocationStatus, now: Long): String? = when {
    s.state == "no_permission" ->
        "Shield doesn't have location permission on the device, so it can't get a fix."
    s.state == "stopped_app_removed" ->
        "Shield's location service was stopped ${healthAgo(s.updatedAtMillis, now)} because the app was swiped away from recent " +
            "apps."
    s.state == "stopped" ->
        "Shield's location service stopped ${healthAgo(s.updatedAtMillis, now)}."
    now - s.updatedAtMillis > SERVICE_STALE_MS ->
        "Shield's location service stopped running ${healthAgo(s.updatedAtMillis, now)} — it was likely closed or killed by the " +
            "system (battery optimization / task-killer)."
    else -> null
}

/** The service runs: what its last fix did (rejected, unsent, stale or fine). */
private fun fixCause(s: LocationStatus, now: Long): String? = when {
    s.lastOutcome == "rejected_mock" ->
        "Shield is ignoring fake locations: a mock-GPS app on the phone is feeding made-up positions."
    s.lastOutcome == "write_failed" ->
        "Shield has a location fix but can't send it to you — a network or write error. Check the child's internet."
    s.lastOutcome == "rejected_low_accuracy" && (now - s.lastPublishMillis) > FIX_STALE_MS ->
        "Shield is getting GPS fixes but they're too inaccurate to trust (last ≈${s.lastAccuracyMeters.toInt()} m) — usually " +
            "weak signal indoors or power-saving GPS."
    s.lastFixMillis > 0 && (now - s.lastFixMillis) > FIX_STALE_MS ->
        "Shield is running, but the phone's last GPS fix was ${healthAgo(s.lastFixMillis, now)}. Location (GPS) may be off, or " +
            "the signal blocked."
    s.lastPublishMillis > 0 && (now - s.lastPublishMillis) <= FIX_STALE_MS ->
        "Location is updating normally — last sent ${healthAgo(s.lastPublishMillis, now)}."
    else -> null
}

/** Without a report from the service: the phone is online but its last fix is old. */
private fun staleFixHint(online: Boolean, locationTimestampMillis: Long, now: Long): String? {
    val fixAge = if (locationTimestampMillis > 0) now - locationTimestampMillis else -1L
    return if (online && fixAge > FIX_STALE_MS) {
        "The phone is online, but location last updated ${healthAgo(locationTimestampMillis, now)}."
    } else {
        null
    }
}

/** Device settings that stop background location, as fix hints. */
private fun permissionHints(p: DevicePermissions): List<String> = buildList {
    if (p.locationServicesOff) add("Location (GPS) is turned off on the device.")
    if (!p.locationAlways) add("Location permission isn't “Allow all the time” — background updates won't work.")
    if (p.powerSaveMode) add("Battery saver is on — it can pause background location.")
    if (!p.batteryUnrestricted) add("Battery optimization isn't disabled for Shield — the system may stop it.")
    if (p.backgroundRestricted) add("Background activity is restricted for Shield.")
}

@Composable
internal fun LocationHealthCard(
    online: Boolean,
    lastSeenMillis: Long,
    locationTimestampMillis: Long,
    perms: DevicePermissions?,
    status: LocationStatus?,
) {
    val (healthy, exact, hints) = locationHealth(online, lastSeenMillis, locationTimestampMillis, perms, status)

    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            when {
                healthy -> HealthRow(ok = true, text = exact ?: "Location is updating normally.")
                exact != null -> HealthRow(ok = false, text = exact)
                hints.isEmpty() && status == null -> HealthRow(ok = true, text = "Waiting for the device to report its status…")
                hints.isEmpty() -> HealthRow(ok = true, text = "Location is updating normally.")
                else -> {} // only hints below
            }
            if (!healthy) {
                hints.forEach { HealthRow(ok = false, text = it) }
                if (exact != null || hints.isNotEmpty()) {
                    Text(
                        "Fix on the child's phone: open Shield, allow location “all the time”, turn off battery saver, and set Shield to " +
                            "unrestricted battery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthRow(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
            contentDescription = null,
            tint = if (ok) AppTheme.colors.success else AppTheme.colors.warn,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(start = Spacing.md),
        )
    }
}

/** Short "Xm/Xh/Xd ago" label for the health card. */
internal fun healthAgo(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return "a while ago"
    val diff = now - millis
    val mins = diff / MINUTE_MS
    return when {
        mins < 1 -> "just now"
        mins < MINUTES_PER_HOUR -> "${mins}m ago"
        mins < MINUTES_PER_DAY -> "${mins / MINUTES_PER_HOUR}h ago"
        else -> "${mins / MINUTES_PER_DAY}d ago"
    }
}
