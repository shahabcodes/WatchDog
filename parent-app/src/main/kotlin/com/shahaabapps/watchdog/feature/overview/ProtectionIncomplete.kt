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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** One protection that's off on the child's phone, and what fixes it. */
internal enum class ProtectionGap(val text: String, val requestKey: String? = null) {
    UNINSTALL(str(R.string.p_uninstall_protection_is_off_so), "admin"),
    ACCESSIBILITY(str(R.string.p_app_blocking_accessibility_is_off), "accessibility"),
    USAGE_ACCESS(str(R.string.p_screen_time_tracking_usage_access), "usageAccess"),
    CLOCK(str(R.string.p_the_date_or_time_was_changed_by)),
    FAKE_GPS(str(R.string.p_a_fake_location_app_is_being_used)),
    USB_DEBUGGING(str(R.string.p_usb_debugging_is_on_so_a_computer)),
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
    ProtectionGap.UNINSTALL -> str(R.string.p_ask_x_to_turn_on_uninstall, phone)
    ProtectionGap.ACCESSIBILITY -> str(R.string.p_ask_x_to_turn_on_app_blocking, phone)
    ProtectionGap.USAGE_ACCESS -> str(R.string.p_ask_x_to_turn_on_screen_time, phone)
    else -> null
}

/** How to fix a gap that can't be requested from here. */
internal fun howToFix(gap: ProtectionGap): String? = when (gap) {
    ProtectionGap.CLOCK -> str(R.string.p_on_their_phone_settings_system)
    ProtectionGap.FAKE_GPS -> str(R.string.p_on_their_phone_uninstall_the_fake)
    ProtectionGap.USB_DEBUGGING -> str(R.string.p_on_their_phone_settings_system_2)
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
                str(R.string.p_protection_incomplete),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.destructive,
                modifier = Modifier.padding(start = Spacing.sm),
            )
        }
        gaps.forEach { gap -> GapItem(gap, phoneOf(childName), onRequest) }
        Text(
            str(R.string.p_most_fixes_are_in_okiddo_kids_on_x, phoneOf(childName)),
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
                text = if (requested) str(R.string.p_asked_x_will_get_a_notification_to, phone) else ask,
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
                GapLink(text = str(R.string.p_show_how_to_fix_this), enabled = true, onClick = { open = true })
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
