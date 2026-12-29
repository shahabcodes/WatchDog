package com.shahaabapps.shield.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.GrantPass
import com.shahaabapps.shield.enforcement.SetupAction
import com.shahaabapps.shield.enforcement.SetupItem
import com.shahaabapps.shield.enforcement.SetupWhy

/**
 * Asks the user to exempt Shield from battery optimization and points them at the
 * OEM autostart screen, so the OS won't kill the location/enforcement services in
 * the background. This is the single biggest reliability win on aggressive OEMs
 * (Xiaomi, Oppo, Vivo, Samsung, Huawei). Returned as rows of the setup list.
 */
@Composable
fun rememberBatterySetupItems(): List<SetupItem> {
    val context = LocalContext.current
    var exempt by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }

    LifecycleResumeEffect(Unit) {
        exempt = isIgnoringBatteryOptimizations(context)
        onPauseOrDispose { }
    }

    return listOf(
        SetupItem(
            title = str(R.string.k_run_in_the_background),
            reason = str(R.string.kq_reason_background),
            on = exempt,
            action = if (exempt) null else SetupAction(str(R.string.k_turn_on)) { requestBatteryExemption(context) },
            why = SetupWhy(str(R.string.k_keep_okiddo_kids_running), str(R.string.k_let_okiddo_kids_run_in_the)),
        ),
        // Autostart lives in OEM settings with no standard API: always offer the
        // shortcut so parents can enable it manually. Nothing can check it, so it
        // has no on or off and is not a counted step (its title says it's optional).
        SetupItem(
            title = str(R.string.k_start_when_the_phone_turns_on),
            reason = str(R.string.k_some_phones_need_this_turned_on_in),
            on = null,
            action = SetupAction(str(R.string.k_open)) { openAppSettings(context) },
            counted = false,
        ),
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
