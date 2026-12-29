package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.LocationStatus
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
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
    skipPermissionRows: Boolean = false,
): LocationHealth {
    // The exact, factual cause (from the child's own pipeline report), if we have one.
    val exact: String? = status?.let { s -> serviceCause(s, now) ?: fixCause(s, locationTimestampMillis, now) }

    // Secondary heuristic hints from the reported device state (what to fix).
    val hints = buildList {
        if (!online && status == null) {
            add(str(R.string.p_device_looks_offline_last_seen_x, healthAgo(lastSeenMillis, now)))
        }
        perms?.let { addAll(permissionHints(it, skipPermissionRows)) }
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
        str(R.string.p_okiddo_kids_doesnt_have_location)
    s.state == "stopped_app_removed" ->
        str(R.string.p_okiddo_kids_location_service_was, healthAgo(s.updatedAtMillis, now))
    s.state == "stopped" ->
        str(R.string.p_okiddo_kids_location_service, healthAgo(s.updatedAtMillis, now))
    now - s.updatedAtMillis > SERVICE_STALE_MS ->
        str(R.string.p_okiddo_kids_location_service_2, healthAgo(s.updatedAtMillis, now))
    else -> null
}

/** The service runs: what its last fix did (rejected, unsent, stale or fine). */
private fun fixCause(s: LocationStatus, locationTimestampMillis: Long, now: Long): String? = when {
    s.lastOutcome == "rejected_mock" ->
        str(R.string.p_okiddo_kids_is_ignoring_fake)
    s.lastOutcome == "write_failed" ->
        str(R.string.p_okiddo_kids_has_a_location_fix_but)
    s.lastOutcome == "rejected_low_accuracy" && (now - s.lastPublishMillis) > FIX_STALE_MS ->
        str(R.string.p_okiddo_kids_is_getting_locations, s.lastAccuracyMeters.toInt())
    s.lastFixMillis > 0 && (now - s.lastFixMillis) > FIX_STALE_MS ->
        staleFixCause(s.lastFixMillis, locationTimestampMillis, now)
    s.lastPublishMillis > 0 && (now - s.lastPublishMillis) <= FIX_STALE_MS ->
        str(R.string.p_location_is_updating_normally_last, healthAgo(s.lastPublishMillis, now))
    else -> null
}

/**
 * The last precise reading is old. The map (and the dashboard hero) may show a
 * newer, rougher network location: say both, so "15 min ago" up top and this
 * card don't read as a contradiction.
 */
private fun staleFixCause(lastFixMillis: Long, locationTimestampMillis: Long, now: Long): String {
    val precise = str(R.string.p_okiddo_kids_is_running_but_the, healthAgo(lastFixMillis, now))
    val newerOnMap = locationTimestampMillis > lastFixMillis + MINUTE_MS
    return if (newerOnMap) {
        str(R.string.p_x_the_map_shows_a_rougher_network, precise, healthAgo(locationTimestampMillis, now))
    } else {
        str(R.string.p_x_location_gps_may_be_off_or_the, precise)
    }
}

/** Without a report from the service: the phone is online but its last fix is old. */
private fun staleFixHint(online: Boolean, locationTimestampMillis: Long, now: Long): String? {
    val fixAge = if (locationTimestampMillis > 0) now - locationTimestampMillis else -1L
    return if (online && fixAge > FIX_STALE_MS) {
        str(R.string.p_the_phone_is_online_but_location, healthAgo(locationTimestampMillis, now))
    } else {
        null
    }
}

/**
 * Device settings that stop background location, as fix hints. [skipPermissionRows]
 * leaves out the two the Phone screen's Permissions card already lists with a
 * Request button.
 */
private fun permissionHints(p: DevicePermissions, skipPermissionRows: Boolean): List<String> = buildList {
    if (p.locationServicesOff) add(str(R.string.p_location_gps_is_turned_off_on_the))
    if (!p.locationAlways && !skipPermissionRows) add(LOCATION_ALWAYS_HINT)
    if (p.powerSaveMode) add(str(R.string.p_battery_saver_is_on_so_it_can))
    if (!p.batteryUnrestricted && !skipPermissionRows) add(BATTERY_HINT)
    if (p.backgroundRestricted) add(str(R.string.p_background_activity_is_restricted))
}

private const val LOCATION_ALWAYS_HINT = "Location isn't allowed “all the time”, so it can't update in the background."
private const val BATTERY_HINT = "Okiddo Kids may be stopped when the screen is off (battery limits are on for it)."

/**
 * Why the child's location may be stale. On the dashboard ([onOpenDetails] set)
 * it's a short summary leading to the Phone screen; there ([permissionsShownBelow])
 * problems that have their own Permissions row with a Request button aren't
 * repeated, so each problem shows once.
 */
@Suppress("LongParameterList")
@Composable
internal fun LocationHealthCard(
    online: Boolean,
    lastSeenMillis: Long,
    locationTimestampMillis: Long,
    perms: DevicePermissions?,
    status: LocationStatus?,
    permissionsShownBelow: Boolean = false,
    onOpenDetails: (() -> Unit)? = null,
) {
    val (healthy, exact, hints) = locationHealth(
        online, lastSeenMillis, locationTimestampMillis, perms, status, skipPermissionRows = permissionsShownBelow,
    )
    val permissionRowsMissing = permissionsShownBelow && perms != null && (!perms.locationAlways || !perms.batteryUnrestricted)

    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (onOpenDetails != null) {
                LocationHealthSummary(healthy, exact, hints, onOpenDetails)
                return@Column
            }
            when {
                healthy -> HealthRow(ok = true, text = exact ?: str(R.string.p_location_is_updating_normally))
                exact != null -> HealthRow(ok = false, text = exact)
                hints.isEmpty() && status == null -> HealthRow(ok = true, text = str(R.string.p_waiting_for_the_device_to_report))
                hints.isEmpty() -> HealthRow(ok = true, text = str(R.string.p_location_is_updating_normally))
                else -> {} // only hints below
            }
            if (!healthy) hints.forEach { HealthRow(ok = false, text = it) }
            if (permissionRowsMissing) {
                HealthRow(ok = false, text = str(R.string.p_some_settings_can_stop_location))
            }
            if (!healthy && (exact != null || hints.isNotEmpty())) {
                Text(
                    str(R.string.p_fix_on_the_childs_phone_open),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/**
 * The same diagnosis inside the Phone page's Location card: a tick and one line
 * when all is well, each problem on a line of its own when it is not. Problems
 * that have their own row with a Request button further down aren't repeated.
 */
@Composable
internal fun LocationHealthNotes(
    online: Boolean,
    lastSeenMillis: Long,
    locationTimestampMillis: Long,
    perms: DevicePermissions?,
    status: LocationStatus?,
) {
    val (healthy, exact, hints) = locationHealth(
        online, lastSeenMillis, locationTimestampMillis, perms, status, skipPermissionRows = perms != null,
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        when {
            healthy -> PhoneNote(ok = true, text = exact ?: str(R.string.p_location_is_updating_normally))
            exact != null -> PhoneNote(ok = false, text = exact)
            hints.isEmpty() && status == null -> PhoneNote(ok = true, text = str(R.string.p_waiting_for_the_device_to_report))
            hints.isEmpty() -> PhoneNote(ok = true, text = str(R.string.p_location_is_updating_normally))
            else -> {} // only hints below
        }
        if (!healthy) hints.forEach { PhoneNote(ok = false, text = it) }
        if (perms != null && (!perms.locationAlways || !perms.batteryUnrestricted)) {
            PhoneNote(ok = false, text = str(R.string.p_some_settings_can_stop_location))
        }
        if (!healthy && (exact != null || hints.isNotEmpty())) {
            Text(
                str(R.string.p_fix_on_the_childs_phone_open),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

/** Dashboard version: the main problem in one line; the rest, with fixes, on the Phone screen. */
@Composable
private fun LocationHealthSummary(healthy: Boolean, exact: String?, hints: List<String>, onOpenDetails: () -> Unit) {
    val problems = if (healthy) emptyList() else listOfNotNull(exact) + hints
    problems.firstOrNull()?.let { HealthRow(ok = false, text = it) }
    if (problems.size > 1) {
        Text(
            if (problems.size == 2) str(R.string.p_and_1_more_problem) else str(R.string.p_and_x_more_problems, problems.size - 1),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(start = 20.dp + Spacing.md),
        )
    }
    Text(
        str(R.string.p_see_what_to_fix),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = AppTheme.colors.accent,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onOpenDetails)
            .heightIn(min = 48.dp)
            .wrapContentHeight()
            .padding(horizontal = 4.dp),
    )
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

/**
 * "50 min ago" / "3 hr ago" / "2 days ago" for the health card. Written out: a
 * bare "50m" read as 50 metres on a card about location.
 */
internal fun healthAgo(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return str(R.string.p_a_while_ago)
    val diff = now - millis
    val mins = diff / MINUTE_MS
    return when {
        mins < 1 -> str(R.string.pa_just_now)
        mins < MINUTES_PER_HOUR -> str(R.string.p_x_min_ago, mins)
        mins < MINUTES_PER_DAY -> str(R.string.p_x_hr_ago, mins / MINUTES_PER_HOUR)
        mins < 2 * MINUTES_PER_DAY -> str(R.string.p_t_1_day_ago)
        else -> str(R.string.p_x_days_ago, mins / MINUTES_PER_DAY)
    }
}
