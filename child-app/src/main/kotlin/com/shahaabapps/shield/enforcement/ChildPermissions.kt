package com.shahaabapps.shield.enforcement

import android.Manifest
import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shahaabapps.core.firebase.e2ee.E2eeManager
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.shield.location.MockLocationGuard
import java.time.ZoneId

/** Reads the device's current special-access grants into a [DevicePermissions]. */
object ChildPermissions {

    fun snapshot(context: Context): DevicePermissions {
        val fine = isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        val background = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isGranted(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            fine || coarse // pre-Android 10 had no separate background grant
        }
        val battery = runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
                .isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
        val notifications = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(false)

        return DevicePermissions(
            location = fine || coarse,
            locationAlways = background,
            accessibility = EnforcementPermissions.isAccessibilityEnabled(context),
            usageAccess = EnforcementPermissions.hasUsageAccess(context),
            adminActive = runCatching { DeviceAdmin.isActive(context) }.getOrDefault(false),
            clockOk = !TrustedClock.clockLooksChanged(),
            gpsGenuine = MockLocationGuard.gpsGenuine(context),
            parentKeysOk = context.getSharedPreferences(
                E2eeManager.PARENT_PINS_PREFS,
                Context.MODE_PRIVATE,
            ).all.keys.none { it.startsWith(E2eeManager.PENDING_PREFIX) },
            adbOff = runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 0
            }.getOrDefault(true),
            phoneZone = ZoneId.systemDefault().id,
            homeZone = ChildZone.zone().id,
            notifications = notifications,
            batteryUnrestricted = battery,
            fullScreenAlarm = fullScreenAlarm(context),
            storageAccess = storageAccess(context),
            powerSaveMode = powerSaveMode(context),
            locationServicesOff = locationServicesOff(context),
            backgroundRestricted = backgroundRestricted(context),
            reportedAtMillis = System.currentTimeMillis(),
            appVersion = AppIdentity.versionCode(context),
            appVersionName = AppIdentity.versionName(context),
            signer = AppIdentity.signer(context),
            restrictionChange = AppIdentity.restrictionChange(context),
        )
    }

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Full-screen intent is manifest-granted below Android 14; user-toggleable on 14+. */
    private fun fullScreenAlarm(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .canUseFullScreenIntent()
            }.getOrDefault(false)
        } else {
            true
        }

    private fun storageAccess(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            isGranted(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    // Device state that stops background location even when permissions are fine.

    private fun powerSaveMode(context: Context): Boolean = runCatching {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
    }.getOrDefault(false)

    private fun locationServicesOff(context: Context): Boolean = runCatching {
        !(context.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isLocationEnabled
    }.getOrDefault(false)

    private fun backgroundRestricted(context: Context): Boolean = runCatching {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isBackgroundRestricted
    }.getOrDefault(false)
}
