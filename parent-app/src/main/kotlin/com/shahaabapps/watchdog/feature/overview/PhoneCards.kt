package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget

/** Parent selects how aggressively the child samples location. */
@Composable
internal fun TrackingCard(
    mode: TrackingMode,
    onSelect: (TrackingMode) -> Unit,
) {
    val desc = when (mode) {
        TrackingMode.SAVER ->
            "Lowest battery use. The path is less precise, especially while travelling."
        TrackingMode.ADAPTIVE ->
            "Recommended. Precise while moving (follows the road), light on battery when still."
        TrackingMode.HIGH ->
            "Most precise everywhere. Uses the most battery."
    }
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(3.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                TrackSeg("Saver", mode == TrackingMode.SAVER, Modifier.weight(1f)) {
                    onSelect(TrackingMode.SAVER)
                }
                TrackSeg("Balanced", mode == TrackingMode.ADAPTIVE, Modifier.weight(1f)) {
                    onSelect(TrackingMode.ADAPTIVE)
                }
                TrackSeg("High", mode == TrackingMode.HIGH, Modifier.weight(1f)) {
                    onSelect(TrackingMode.HIGH)
                }
            }
            Text(desc, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
        }
    }
}

@Composable
private fun TrackSeg(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AppTheme.colors.accentFill else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Grey on grey read as disabled: unselected options are full-contrast text.
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) AppTheme.colors.onAccent else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** What permissions / special access the child has granted, for the parent. */
@Composable
internal fun PermissionsCard(
    perms: DevicePermissions,
    showStorage: Boolean,
    uninstallWanted: Boolean,
    childName: String,
    onRequest: (String) -> Unit,
) {
    val locationLabel = when {
        perms.locationAlways -> "Allowed all the time"
        perms.location -> "While in use only"
        else -> "Off"
    }
    // The walk-through points at the first "Request" (rows in display order).
    val firstMissing = listOf(
        "location" to perms.locationAlways,
        "admin" to (perms.adminActive || !uninstallWanted),
        "accessibility" to perms.accessibility,
        "usageAccess" to perms.usageAccess,
        "notifications" to perms.notifications,
        "battery" to perms.batteryUnrestricted,
        "fullScreenAlarm" to perms.fullScreenAlarm,
        "storage" to (perms.storageAccess || !showStorage),
    ).firstOrNull { !it.second }?.first
    CompositionLocalProvider(LocalFirstMissingPerm provides firstMissing, LocalPhoneName provides phoneOf(childName)) {
        CupertinoCard {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PermRow(Icons.Filled.LocationOn, "Location", perms.locationAlways, locationLabel, "location", onRequest)
                PermRow(
                    Icons.Filled.Lock,
                    "Uninstall protection",
                    ok = perms.adminActive || !uninstallWanted,
                    // Off by choice isn't "granted": a grey mark, not a green tick.
                    neutral = !perms.adminActive && !uninstallWanted,
                    detail = when {
                        perms.adminActive -> "On"
                        !uninstallWanted -> "Not in use: turned off in Protection — Okiddo Kids can be uninstalled"
                        else -> "Off — Okiddo Kids can be uninstalled"
                    },
                    permKey = "admin",
                    onRequest = onRequest,
                )
                PermRow(
                    Icons.Filled.Accessibility,
                    "Accessibility",
                    perms.accessibility,
                    if (perms.accessibility) "On" else "Off — blocking & screenshots won't work",
                    "accessibility",
                    onRequest,
                )
                PermRow(
                    Icons.Filled.Schedule,
                    "Usage access",
                    perms.usageAccess,
                    if (perms.usageAccess) "On" else "Off — screen time won't be tracked",
                    "usageAccess",
                    onRequest,
                )
                PermRow(
                    Icons.Filled.Notifications,
                    "Notifications",
                    perms.notifications,
                    if (perms.notifications) "On" else "Off",
                    "notifications",
                    onRequest,
                )
                PermRow(
                    Icons.Filled.BatteryStd,
                    "Unrestricted battery",
                    perms.batteryUnrestricted,
                    if (perms.batteryUnrestricted) "On" else "Off — Okiddo Kids may be stopped when the screen is off",
                    "battery",
                    onRequest,
                )
                PermRow(
                    Icons.Filled.Alarm,
                    "Full-screen alarm",
                    perms.fullScreenAlarm,
                    if (perms.fullScreenAlarm) "On" else "Off — Ring device won't show full-screen",
                    "fullScreenAlarm",
                    onRequest,
                )
                if (showStorage) {
                    PermRow(
                        Icons.Filled.Lock,
                        "Install control (file access)",
                        perms.storageAccess,
                        if (perms.storageAccess) "On" else "Off — app-install blocking won't work",
                        "storage",
                        onRequest,
                    )
                }
            }
        }
    }
}

/** How many of the permissions listed on the Phone screen are missing. */
internal fun missingPermissionCount(
    perms: DevicePermissions,
    showStorage: Boolean,
    uninstallWanted: Boolean,
): Int = listOf(
    perms.locationAlways,
    perms.adminActive || !uninstallWanted,
    perms.accessibility,
    perms.usageAccess,
    perms.notifications,
    perms.batteryUnrestricted,
    perms.fullScreenAlarm,
    perms.storageAccess || !showStorage,
).count { !it }

/** The permission key whose "Request" the walk-through spotlights (the first missing one). */
private val LocalFirstMissingPerm = staticCompositionLocalOf<String?> { null }

/** "Leo's phone", for the note under a sent request. */
private val LocalPhoneName = staticCompositionLocalOf { "the phone" }

@Composable
private fun PermRow(
    icon: ImageVector,
    title: String,
    ok: Boolean,
    detail: String,
    permKey: String,
    onRequest: (String) -> Unit,
    /** Not in use by choice: neither a problem nor "granted". */
    neutral: Boolean = false,
) {
    var requested by remember(permKey, ok) { mutableStateOf(false) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
            }
            if (!ok) {
                RequestButton(
                    title = title,
                    requested = requested,
                    spotlight = LocalFirstMissingPerm.current == permKey,
                    onClick = { requested = true; onRequest(permKey) },
                )
            }
            Icon(
                when {
                    neutral -> Icons.Filled.RemoveCircleOutline
                    ok -> Icons.Filled.CheckCircle
                    else -> Icons.Filled.Error
                },
                contentDescription = when {
                    neutral -> "Not in use"
                    ok -> "Granted"
                    else -> "Not granted"
                },
                tint = when {
                    neutral -> AppTheme.colors.secondaryLabel
                    ok -> AppTheme.colors.success
                    else -> AppTheme.colors.warn
                },
                modifier = Modifier.size(22.dp),
            )
        }
        if (requested) {
            // What happens next: "Requested" alone left the parent wondering.
            Text(
                "Sent. ${LocalPhoneName.current.replaceFirstChar { it.uppercase() }} will get a notification to allow it.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(start = 20.dp + Spacing.md, top = 2.dp),
            )
        }
    }
}

/**
 * A real 48dp target that names what it asks for ("Request location"), with a
 * gap on both sides so neighbouring buttons never touch.
 */
@Composable
private fun RequestButton(title: String, requested: Boolean, spotlight: Boolean, onClick: () -> Unit) {
    Text(
        if (requested) "Requested" else "Request",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = if (requested) AppTheme.colors.secondaryLabel else AppTheme.colors.accent,
        modifier = Modifier
            .padding(horizontal = Spacing.sm)
            .then(if (spotlight) Modifier.tourTarget("home.permRequest") else Modifier)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !requested, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (requested) "$title requested" else "Request ${title.lowercase()}" }
            .heightIn(min = 48.dp)
            .wrapContentHeight()
            .padding(horizontal = 8.dp),
    )
}
