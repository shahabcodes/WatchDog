package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/** One protection that's off on the child's phone, and what fixes it. */
internal enum class ProtectionGap(val text: String, val requestKey: String? = null) {
    UNINSTALL("Uninstall protection is off, so Okiddo Kids can be removed.", "admin"),
    ACCESSIBILITY("App blocking (accessibility) is off.", "accessibility"),
    USAGE_ACCESS("Screen-time tracking (usage access) is off.", "usageAccess"),
    CLOCK("The date or time was changed by hand."),
    FAKE_GPS("A fake-location app is being used."),
    USB_DEBUGGING("USB debugging is on, so a computer can switch Okiddo Kids' protections off."),
}

/** Protections that are off on the child's phone, worst first. */
internal fun protectionGaps(
    perms: DevicePermissions,
    uninstallWanted: Boolean,
): List<ProtectionGap> = buildList {
    if (uninstallWanted && !perms.adminActive) add(ProtectionGap.UNINSTALL)
    if (!perms.accessibility) add(ProtectionGap.ACCESSIBILITY)
    if (!perms.usageAccess) add(ProtectionGap.USAGE_ACCESS)
    if (!perms.clockOk) add(ProtectionGap.CLOCK)
    if (!perms.gpsGenuine) add(ProtectionGap.FAKE_GPS)
    if (!perms.adbOff) add(ProtectionGap.USB_DEBUGGING)
}

/** The same list as text. */
internal fun missingProtections(
    perms: DevicePermissions,
    uninstallWanted: Boolean,
): List<String> = protectionGaps(perms, uninstallWanted).map { it.text }

/** What the link under [gap] says (null: the fix is explained, not requested). */
private fun askLabel(gap: ProtectionGap, phone: String): String? = when (gap) {
    ProtectionGap.UNINSTALL -> "Ask $phone to turn on uninstall protection"
    ProtectionGap.ACCESSIBILITY -> "Ask $phone to turn on app blocking"
    ProtectionGap.USAGE_ACCESS -> "Ask $phone to turn on screen-time tracking"
    else -> null
}

/** How to fix a gap that can't be requested from here. */
private fun howToFix(gap: ProtectionGap): String? = when (gap) {
    ProtectionGap.CLOCK -> "On their phone: Settings → System → Date & time, and turn on “Set time automatically”."
    ProtectionGap.FAKE_GPS -> "On their phone: uninstall the fake-location app, and turn off “Select mock location app” in " +
        "Settings → Developer options."
    ProtectionGap.USB_DEBUGGING -> "On their phone: Settings → System → Developer options, and turn off “USB debugging” " +
        "(or turn Developer options off altogether)."
    else -> null
}

/** The red edge down the left of the card in dark mode. */
private val RED_EDGE = 4.dp

/**
 * Each missing protection with its own fix under it: an "Ask … to turn on …"
 * link where the phone can be asked from here, steps where it can't. (One
 * "Ask … to turn it on" under the whole list left the parent guessing which.)
 */
@Composable
internal fun ProtectionIncompleteCard(childName: String, gaps: List<ProtectionGap>, onRequest: (String) -> Unit) {
    val dark = AppTheme.colors.dark
    val red = AppTheme.colors.destructive
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            // Light: a red tint. Dark: an ordinary card with a red edge (a red
            // tint on near-black turned muddy brown).
            .background(if (dark) AppTheme.colors.card else red.copy(alpha = 0.12f))
            .drawBehind { if (dark) drawRect(red, size = Size(RED_EDGE.toPx(), size.height)) }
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
        gaps.forEach { gap -> GapItem(gap, phoneOf(childName), onRequest) }
        Text(
            "Most fixes are in Okiddo Kids on ${phoneOf(childName)} → Me → Protection setup.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
    }
}

@Composable
private fun GapItem(gap: ProtectionGap, phone: String, onRequest: (String) -> Unit) {
    Column {
        Text("• ${gap.text}", style = MaterialTheme.typography.bodyMedium)
        val ask = askLabel(gap, phone)
        val key = gap.requestKey
        if (ask != null && key != null) {
            var requested by rememberSaveable(gap) { mutableStateOf(false) }
            GapLink(
                text = if (requested) "Asked. $phone will get a notification to allow it." else ask,
                enabled = !requested,
                onClick = { requested = true; onRequest(key) },
            )
        }
        howToFix(gap)?.let { steps ->
            var open by remember(gap) { mutableStateOf(false) }
            if (open) {
                Text(
                    steps,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(start = 12.dp, top = 2.dp),
                )
            } else {
                GapLink(text = "Show how to fix this", enabled = true, onClick = { open = true })
            }
        }
    }
}

@Composable
private fun GapLink(text: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (enabled) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
        modifier = Modifier
            .padding(start = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .wrapContentHeight()
            .padding(horizontal = 8.dp),
    )
}
