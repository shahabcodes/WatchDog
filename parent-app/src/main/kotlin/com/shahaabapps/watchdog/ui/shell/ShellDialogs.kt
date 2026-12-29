package com.shahaabapps.watchdog.ui.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R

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
        title = str(R.string.p_signing_out),
        dismissText = null,
        dismissOnOutsideTouch = false,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppLoader(size = 22.dp)
            Text(str(R.string.p_removing_this_phone_from_your))
        }
    }
}

/** After signing in with a 2FA backup code, 2FA is off: offers to set it up again. */
@Composable
internal fun MfaOffNotice(onDismiss: () -> Unit, onSetUp: () -> Unit) {
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_two_factor_is_off),
        icon = Icons.Filled.Security,
        confirmText = str(R.string.p_set_up_now),
        onConfirm = onSetUp,
        dismissText = str(R.string.p_later),
    ) {
        Text(
            str(R.string.p_you_signed_in_with_a_backup_code),
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
    }
}

/**
 * A question asked in a sheet: what will happen, the button that does it (red when
 * [danger]) and a soft one, [keepText], that leaves things as they are. Closing the
 * sheet any other way is the same as [keepText].
 */
@Composable
internal fun ConfirmSheet(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    keepText: String = str(R.string.px_keep),
    danger: Boolean = true,
) {
    OkSheet(title, onDismiss) {
        Text(message, style = OkType.body, color = AppTheme.colors.secondaryLabel)
        Spacer(Modifier.height(16.dp))
        if (danger) OkDangerButton(confirmText, onConfirm) else CupertinoPrimaryButton(confirmText, onConfirm)
        Spacer(Modifier.height(16.dp))
        OkSoftButton(keepText, onDismiss)
    }
}

/** Something to be told, in a sheet: what happened, and one soft button that closes it. */
@Composable
internal fun NoticeSheet(title: String, message: String, onDismiss: () -> Unit, closeText: String = str(R.string.p_close)) {
    OkSheet(title, onDismiss) {
        Text(message, style = OkType.body, color = AppTheme.colors.secondaryLabel)
        Spacer(Modifier.height(16.dp))
        OkSoftButton(closeText, onDismiss)
    }
}
