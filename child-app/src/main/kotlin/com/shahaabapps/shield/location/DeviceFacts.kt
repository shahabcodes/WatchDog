package com.shahaabapps.shield.location

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.DevicePermissions

/**
 * Three facts about this device that the parent is shown and nothing else uses:
 * whether Android will start Okiddo Kids after a restart, whether it is a
 * phone or a tablet, and when it was last in use. Read only; nothing here changes a setting or a restriction.
 */
object DeviceFacts {

    /** [permissions] with the facts filled in, for the report to the parent. */
    fun fill(context: Context, permissions: DevicePermissions): DevicePermissions = permissions.copy(
        startsOnBoot = startsOnBoot(context),
        deviceKind = deviceKind(context),
        lastUsedMillis = LastUsed.read(context),
    )

    /**
     * Whether Android will deliver "the phone has started" to [BootReceiver]. Null when it cannot be read.
     * A phone maker's own "autostart" switch is not readable by an app, so true means Android allows it.
     */
    fun startsOnBoot(context: Context): Boolean? = runCatching {
        val packages = context.packageManager
        val receiver = ComponentName(context, BootReceiver::class.java)
        bootStart(
            setting = packages.getComponentEnabledSetting(receiver),
            permissionGranted = context.checkSelfPermission(Manifest.permission.RECEIVE_BOOT_COMPLETED) ==
                PackageManager.PERMISSION_GRANTED,
            declaredEnabled = {
                runCatching { packages.getReceiverInfo(receiver, PackageManager.MATCH_DISABLED_COMPONENTS).enabled }.getOrNull()
            },
        )
    }.getOrNull()

    /** A phone or a tablet, from the screen's smallest width; null when Android does not give one. */
    fun deviceKind(context: Context): DeviceKind? = runCatching {
        DeviceKind.ofSmallestWidthDp(context.resources.configuration.smallestScreenWidthDp)
    }.getOrNull()

    /**
     * The answer for a boot receiver whose package-manager [setting] is one of
     * `PackageManager.COMPONENT_ENABLED_STATE_*`. Left as the app shipped it, the answer is
     * what the manifest says ([declaredEnabled]); null when that cannot be read either.
     */
    internal fun bootStart(setting: Int, permissionGranted: Boolean, declaredEnabled: () -> Boolean?): Boolean? =
        when (setting) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> permissionGranted
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED,
            -> false
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> declaredEnabled()?.let { it && permissionGranted }
            else -> null
        }
}
