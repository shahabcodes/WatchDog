package com.shahaabapps.shield.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.shahaabapps.shield.enforcement.GrantPass
import com.shahaabapps.shield.ui.SetupActionButton
import com.shahaabapps.shield.ui.SetupRow

/**
 * Asks the user to exempt Shield from battery optimization and points them at the
 * OEM autostart screen, so the OS won't kill the location/enforcement services in
 * the background. This is the single biggest reliability win on aggressive OEMs
 * (Xiaomi, Oppo, Vivo, Samsung, Huawei).
 */
@Composable
fun BatterySetupCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var exempt by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }

    LifecycleResumeEffect(Unit) {
        exempt = isIgnoringBatteryOptimizations(context)
        onPauseOrDispose { }
    }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (exempt) {
                Text(str(R.string.k_background), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                StatusChip(text = str(R.string.k_always_running), color = AppTheme.colors.success)
            } else {
                Text(str(R.string.k_keep_okiddo_kids_running), style = MaterialTheme.typography.titleMedium)
                Text(
                    str(R.string.k_let_okiddo_kids_run_in_the),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
                ActionRow(
                    title = str(R.string.k_run_in_the_background),
                    granted = false,
                    onEnable = { requestBatteryExemption(context) },
                )
            }
            // Autostart lives in OEM settings with no standard API — always offer
            // the shortcut so parents can enable it manually.
            SetupRow(
                // Not a counted step (no API can check it), so say it's optional.
                title = str(R.string.k_start_when_the_phone_turns_on),
                subtitle = str(R.string.k_some_phones_need_this_turned_on_in),
                trailing = { SetupActionButton(str(R.string.k_open), onClick = { openAppSettings(context) }) },
            )
        }
    }
}

@Composable
private fun ActionRow(title: String, granted: Boolean, onEnable: () -> Unit) {
    SetupRow(
        title = title,
        trailing = {
            if (granted) {
                StatusChip(text = str(R.string.k_on), color = AppTheme.colors.success)
            } else {
                SetupActionButton(str(R.string.k_allow), onClick = onEnable)
            }
        },
    )
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

@SuppressLint("BatteryLife")
private fun requestBatteryExemption(context: Context) {
    GrantPass.open(context, "battery")
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }.onFailure { openAppSettings(context) }
}

private fun openAppSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }
}
