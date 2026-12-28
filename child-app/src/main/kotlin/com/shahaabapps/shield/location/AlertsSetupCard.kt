package com.shahaabapps.shield.location

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.SetupActionButton
import com.shahaabapps.shield.ui.SetupRow

/**
 * Surfaces the alerting permissions Shield needs so the parent can reach the
 * child: showing notifications and launching the full-screen ring alarm.
 * Notifications are requested automatically the first time this appears.
 */
@Composable
fun AlertsSetupCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var notificationsGranted by remember { mutableStateOf(RingPermissions.hasNotifications(context)) }
    var fullScreenGranted by remember { mutableStateOf(RingPermissions.canUseFullScreen(context)) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { notificationsGranted = RingPermissions.hasNotifications(context) }

    // Ask for notifications automatically the first time setup is shown.
    LaunchedEffect(Unit) {
        if (RingPermissions.notificationsRequestable() && !notificationsGranted) {
            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LifecycleResumeEffect(Unit) {
        notificationsGranted = RingPermissions.hasNotifications(context)
        fullScreenGranted = RingPermissions.canUseFullScreen(context)
        onPauseOrDispose { }
    }

    // Notifications are the essential alert permission. The full-screen alarm is
    // a nice-to-have (Android can reset it on sideloaded updates), so once
    // notifications are on, the card shows "Ready" with full-screen as optional.
    if (notificationsGranted) {
        CupertinoCard(modifier = modifier) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(str(R.string.k_alerts), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                StatusChip(text = str(R.string.k_ready), color = AppTheme.colors.success)
                if (RingPermissions.fullScreenRequestable() && !fullScreenGranted) {
                    PermissionRow(
                        title = str(R.string.k_full_screen_ring_alarm_optional),
                        granted = false,
                        onEnable = { context.startActivity(RingPermissions.fullScreenSettingsIntent(context)) },
                    )
                }
            }
        }
        return
    }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(str(R.string.k_enable_alerts), style = MaterialTheme.typography.titleMedium)
            Text(
                str(R.string.k_so_your_family_can_reach_you_show),
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.secondaryLabel,
            )
            if (RingPermissions.notificationsRequestable()) {
                PermissionRow(
                    title = str(R.string.k_notifications),
                    granted = notificationsGranted,
                    onEnable = {
                        notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    },
                )
            }
            if (RingPermissions.fullScreenRequestable()) {
                PermissionRow(
                    title = str(R.string.k_full_screen_ring_alarm_optional),
                    granted = fullScreenGranted,
                    onEnable = {
                        context.startActivity(RingPermissions.fullScreenSettingsIntent(context))
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onEnable: () -> Unit) {
    SetupRow(
        title = title,
        trailing = {
            if (granted) {
                StatusChip(text = str(R.string.k_granted), color = AppTheme.colors.success)
            } else {
                SetupActionButton(str(R.string.k_turn_on), onClick = onEnable)
            }
        },
        leadingIcon = if (granted) Icons.Filled.CheckCircle else null,
    )
}
