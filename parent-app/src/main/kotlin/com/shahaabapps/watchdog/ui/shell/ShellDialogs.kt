package com.shahaabapps.watchdog.ui.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.theme.AppTheme

/** Asks for notification permission on first launch (Android 13+). */
@Composable
internal fun RequestNotificationPermission(notifContext: Context) {
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            notifContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Shown while signing out removes this phone from the account. */
@Composable
internal fun SigningOutDialog() {
    AppDialog(
        onDismiss = { },
        title = "Signing out…",
        dismissText = null,
        dismissOnOutsideTouch = false,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppLoader(size = 22.dp)
            Text("  Removing this phone from your account.")
        }
    }
}

/** After signing in with a 2FA backup code, 2FA is off: offers to set it up again. */
@Composable
internal fun MfaOffNotice(onDismiss: () -> Unit, onSetUp: () -> Unit) {
    AppDialog(
        onDismiss = onDismiss,
        title = "Two-factor is off",
        icon = Icons.Filled.Security,
        confirmText = "Set up now",
        onConfirm = onSetUp,
        dismissText = "Later",
    ) {
        Text(
            "You signed in with a backup code, so two-factor authentication was turned off. " +
                "Set it up again with your new authenticator to keep your account protected.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
    }
}
