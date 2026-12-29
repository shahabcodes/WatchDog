package com.shahaabapps.shield.location

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.SetupAction
import com.shahaabapps.shield.enforcement.SetupItem
import com.shahaabapps.shield.enforcement.SetupWhy

/**
 * The alerting permissions Shield needs so the parent can reach the child, as
 * rows of the setup list: showing notifications and launching the full-screen
 * ring alarm. Notifications are requested automatically the first time this appears.
 */
@Composable
fun rememberAlertsSetupItems(): List<SetupItem> {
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

    return buildList {
        // Notifications are the essential alert permission.
        add(
            SetupItem(
                title = str(R.string.k_notifications),
                reason = str(R.string.kq_reason_notifications),
                on = notificationsGranted,
                // Only Android 13+ has something to ask for; below it this is always on.
                action = if (!notificationsGranted && RingPermissions.notificationsRequestable()) {
                    SetupAction(str(R.string.k_turn_on)) {
                        notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    null
                },
                why = SetupWhy(str(R.string.k_enable_alerts), str(R.string.k_so_your_family_can_reach_you_show)),
            ),
        )
        // The full-screen alarm is a nice-to-have (Android can reset it on
        // sideloaded updates), so it is listed but never counted as a step.
        if (RingPermissions.fullScreenRequestable()) {
            add(
                SetupItem(
                    title = str(R.string.k_full_screen_ring_alarm_optional),
                    reason = str(R.string.kq_reason_full_screen),
                    on = fullScreenGranted,
                    action = if (fullScreenGranted) {
                        null
                    } else {
                        SetupAction(str(R.string.k_turn_on)) {
                            context.startActivity(RingPermissions.fullScreenSettingsIntent(context))
                        }
                    },
                    counted = false,
                ),
            )
        }
    }
}
