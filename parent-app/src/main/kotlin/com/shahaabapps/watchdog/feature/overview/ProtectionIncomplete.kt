package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/** Protections that are off on the child's phone, worst first. */
internal fun missingProtections(
    perms: DevicePermissions,
    uninstallWanted: Boolean,
): List<String> = buildList {
    if (uninstallWanted && !perms.adminActive) add("Uninstall protection is off, so Shield can be removed.")
    if (!perms.accessibility) add("App blocking (accessibility) is off.")
    if (!perms.usageAccess) add("Screen-time tracking (usage access) is off.")
    if (!perms.clockOk) add("The date or time was changed by hand.")
    if (!perms.gpsGenuine) add("A fake-location app is being used.")
    if (!perms.adbOff) add("USB debugging is on, so a computer can switch Shield's protections off.")
}

@Composable
internal fun ProtectionIncompleteCard(childName: String, missing: List<String>, onRequestAdmin: (() -> Unit)?) {
    var requested by remember { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AppTheme.colors.destructive.copy(alpha = 0.12f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Error, contentDescription = null, tint = AppTheme.colors.destructive)
            Text(
                "Protection incomplete",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.destructive,
                modifier = Modifier.padding(start = Spacing.sm),
            )
        }
        missing.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        Text(
            "To fix: open Shield on ${phoneOf(childName)} → Protection setup.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        if (onRequestAdmin != null) {
            Text(
                if (requested) "Asked ${phoneOf(childName)} to turn on uninstall protection" else "Ask ${phoneOf(childName)} to turn it on",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (requested) AppTheme.colors.secondaryLabel else AppTheme.colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !requested) { requested = true; onRequestAdmin() }
                    .padding(vertical = 4.dp),
            )
        }
    }
}
