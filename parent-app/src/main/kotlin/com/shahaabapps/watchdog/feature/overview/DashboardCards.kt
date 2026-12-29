package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.PendingApp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.text.amPm
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R

/**
 * One-time prompt to finish securing an existing link: re-scan the child's QR so
 * the parent pins its key out-of-band. Shown until the child's key is verified.
 */
@Composable
internal fun VerifyConnectionBanner(
    childName: String,
    onVerify: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = AppTheme.colors.accent.copy(alpha = 0.12f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(Spacing.md),
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = AppTheme.colors.accent,
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                Text(
                    str(R.string.p_verify_x, phoneOf(childName)),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    str(R.string.p_scan_the_code_in_okiddo_kids),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            Button(
                onClick = onVerify,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppTheme.colors.accentFill,
                    contentColor = AppTheme.colors.onAccent,
                ),
            ) { Text(str(R.string.p_verify)) }
        }
    }
}

/** Navy banner showing the next scheduled focus window (bedtime / school). */
@Composable
internal fun BedtimeBanner(focus: FocusSettings?) {
    if (focus == null) return
    val window = when {
        focus.bedtime.enabled -> str(R.string.p_bedtime) to focus.bedtime
        focus.school.enabled -> str(R.string.p_school) to focus.school
        else -> null
    } ?: return
    fun clock(minute: Int): String {
        val h = (minute / 60) % 24
        val m = minute % 60
        val ampm = amPm(h)
        val h12 = when { h == 0 -> 12; h > 12 -> h - 12; else -> h }
        return "%d:%02d %s".format(h12, m, ampm)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .tourTarget("home.bedtime")
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF1C2140))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(Icons.Filled.Bedtime, contentDescription = null, tint = Color(0xFFC9CFF5))
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(
                "${window.first} at ${clock(window.second.startMinute)}",
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                str(R.string.p_apps_pause_until_x, clock(window.second.endMinute)),
                color = Color(0xFFC9CFF5),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun PendingAppsCard(
    apps: List<PendingApp>,
    /** New apps are held blocked (not supervised) until reviewed. */
    newAppsBlocked: Boolean,
    onKeepSupervised: (String) -> Unit,
    onAllow: (String) -> Unit,
    onBlock: (String) -> Unit,
) {
    CupertinoCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            apps.forEach { app ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppTheme.colors.warn.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Apps, contentDescription = null, tint = AppTheme.colors.warn)
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(app.label.ifBlank { app.packageName }, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (newAppsBlocked) {
                                    str(R.string.p_just_installed_closed_until_you)
                                } else {
                                    str(R.string.p_just_installed_with_screenshots)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                    }
                    CupertinoPrimaryButton(text = str(R.string.p_keep_screenshots_on), onClick = { onKeepSupervised(app.packageName) })
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        CupertinoTextButton(text = str(
                            R.string.p_allow,
                        ), onClick = { onAllow(app.packageName) }, modifier = Modifier.weight(1f))
                        CupertinoTextButton(
                            text = str(R.string.p_block),
                            onClick = { onBlock(app.packageName) },
                            destructive = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The Prevent uninstall row. [adminActive] is the child phone's real device-admin
 * state (null while unknown): the setting can be on here while the phone hasn't
 * switched it on yet, and the row must say so rather than claim "On".
 */
@Composable
internal fun ProtectionCard(
    blocked: Boolean?,
    adminActive: Boolean?,
    childName: String,
    onClick: () -> Unit,
) {
    val waiting = blocked == true && adminActive == false
    val subtitle = when {
        blocked == null -> str(R.string.p_checking)
        waiting -> str(R.string.p_waiting_for_x_to_switch_it_on, phoneOf(childName))
        blocked == true -> str(R.string.p_a_pin_is_needed_to_remove_okiddo)
        else -> str(R.string.p_tap_to_protect_okiddo_kids)
    }
    val (chipText, chipColor) = when {
        blocked == null -> "…" to AppTheme.colors.secondaryLabel
        waiting -> str(R.string.p_not_active_yet) to AppTheme.colors.warn
        blocked -> str(R.string.p_on) to AppTheme.colors.success
        else -> str(R.string.p_off) to AppTheme.colors.secondaryLabel
    }
    CupertinoCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background((if (waiting) AppTheme.colors.warn else AppTheme.colors.accent).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (blocked == true && !waiting) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = null,
                    tint = if (waiting) AppTheme.colors.warn else AppTheme.colors.accent,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                Text(str(R.string.p_prevent_uninstall), style = MaterialTheme.typography.bodyLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            StatusChip(text = chipText, color = chipColor)
        }
    }
}
