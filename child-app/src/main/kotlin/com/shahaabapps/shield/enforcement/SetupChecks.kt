package com.shahaabapps.shield.enforcement

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.location.MockLocationGuard
import com.shahaabapps.shield.location.RingPermissions
import com.shahaabapps.shield.ui.SetupActionButton
import com.shahaabapps.shield.ui.SetupRow

/**
 * The same health checks Watch Dog's "Protection incomplete" card reads (see
 * [ChildPermissions]), counted here so Shield's Home and Protection setup agree
 * with what the parent is told.
 */
object SetupChecks {

    /**
     * Whether the parent wants uninstall protection. The live setting starts out
     * "off" until it loads, so the copy cached on this phone counts too: without it
     * Home's step count jumped from 3 to 4 a second after opening.
     */
    fun uninstallWanted(context: Context, live: Boolean): Boolean = live || ProtectionLocalStore.isBlocked(context)

    /** Protection setup steps still open on this phone. */
    fun pendingSteps(context: Context, uninstallWanted: Boolean): Int {
        val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return listOf(
            EnforcementPermissions.hasUsageAccess(context),
            EnforcementPermissions.isAccessibilityEnabled(context),
            fine,
            hasBackgroundLocation(context),
            ignoresBatteryOptimizations(context),
            RingPermissions.hasNotifications(context),
            !uninstallWanted || adminActive(context),
        ).count { !it } + phoneProblems(context).size
    }

    /** The Protection setup cards that still need a grown-up, so Me can list them first. */
    fun openAreas(context: Context, uninstallWanted: Boolean): Set<SetupArea> = buildSet {
        if (uninstallWanted && !adminActive(context)) add(SetupArea.UNINSTALL)
        if (phoneProblems(context).isNotEmpty()) add(SetupArea.PHONE)
        if (!EnforcementPermissions.hasUsageAccess(context) || !EnforcementPermissions.isAccessibilityEnabled(context)) {
            add(SetupArea.BLOCKING)
        }
        val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine || !hasBackgroundLocation(context)) add(SetupArea.LOCATION)
        if (!RingPermissions.hasNotifications(context)) add(SetupArea.ALERTS)
        if (!ignoresBatteryOptimizations(context)) add(SetupArea.BATTERY)
    }

    private fun hasBackgroundLocation(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun ignoresBatteryOptimizations(context: Context): Boolean = runCatching {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName)
    }.getOrDefault(true)

    private fun adminActive(context: Context): Boolean = runCatching { DeviceAdmin.isActive(context) }.getOrDefault(false)

    /** Phone settings that weaken Shield even when every permission is granted. */
    fun phoneProblems(context: Context): List<PhoneProblem> = buildList {
        if (usbDebuggingOn(context)) add(PhoneProblem.USB_DEBUGGING)
        if (TrustedClock.clockLooksChanged()) add(PhoneProblem.CLOCK_CHANGED)
        if (!MockLocationGuard.gpsGenuine(context)) add(PhoneProblem.FAKE_GPS)
    }

    private fun usbDebuggingOn(context: Context): Boolean = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) != 0
    }.getOrDefault(false)
}

/** The Protection setup cards on Me, most important first (uninstall protection leads, as Watch Dog flags it in red). */
enum class SetupArea { UNINSTALL, PHONE, BLOCKING, LOCATION, ALERTS, BATTERY, INSTALLS }

enum class PhoneProblem(val title: String, val subtitle: String, val action: String?, val intent: String?) {
    USB_DEBUGGING(
        "USB debugging is on. Turn it off",
        "A computer could switch Shield off. Developer options → USB debugging",
        "Open",
        Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
    ),
    CLOCK_CHANGED(
        "The date or time was set by hand",
        "Turn on automatic date and time",
        "Open",
        Settings.ACTION_DATE_SETTINGS,
    ),
    FAKE_GPS(
        "A fake-location app is being used",
        "Uninstall it so your family sees where you really are",
        null,
        null,
    ),
}

/** Lists [SetupChecks.phoneProblems]; shows nothing when the phone is fine. */
@Composable
fun PhoneChecksCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var problems by remember { mutableStateOf(SetupChecks.phoneProblems(context)) }
    LifecycleResumeEffect(Unit) {
        problems = SetupChecks.phoneProblems(context)
        onPauseOrDispose { }
    }
    if (problems.isEmpty()) return
    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Phone settings to fix", style = MaterialTheme.typography.titleMedium)
            Text(
                "Your parent sees these too.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.secondaryLabel,
            )
            problems.forEach { p ->
                SetupRow(
                    title = p.title,
                    subtitle = p.subtitle,
                    trailing = if (p.action != null && p.intent != null) {
                        {
                            SetupActionButton(p.action, onClick = {
                                runCatching {
                                    context.startActivity(Intent(p.intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                }
                            })
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
