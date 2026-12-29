package com.shahaabapps.shield

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.enforcement.DeviceAdmin

/** Maps a requested permission to the exact settings screen that grants it. */
object PermissionNavigator {

    const val EXTRA_PERMISSION = "permission"

    // "battery" asks to be exempt from battery optimisation on purpose: parental-control
    // enforcement and location must keep running in Doze, an accepted use case.
    @SuppressLint("BatteryLife")
    fun intentFor(context: Context, permission: String): Intent {
        val pkg = context.packageName
        return when (permission) {
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "admin" -> DeviceAdmin.addIntent(context)
            "usageAccess" -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            "notifications" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
            "battery" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg"))
            "fullScreenAlarm" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg"))
            } else {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
            }
            "storage" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$pkg"))
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
            }
            // location (incl. "Allow all the time") and any fallback → app details,
            // where the user can set Location permission / all-the-time.
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun label(permission: String): String = when (permission) {
        "location" -> str(R.string.kc_location_allow_all_the_time)
        "accessibility" -> str(R.string.kc_accessibility_for_okiddo_kids)
        "admin" -> str(R.string.kc_uninstall_protection_for_okiddo_kids)
        "usageAccess" -> str(R.string.kc_usage_access_for_okiddo_kids)
        "notifications" -> str(R.string.kc_notifications_for_okiddo_kids)
        "battery" -> str(R.string.kc_unrestricted_battery_for_okiddo_kids)
        "fullScreenAlarm" -> str(R.string.kc_full_screen_alarm_for_okiddo_kids)
        "storage" -> str(R.string.k_file_access_for_okiddo_kids_to)
        else -> str(R.string.k_the_requested_permission)
    }
}
