package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import com.shahaabapps.core.common.Diag

/**
 * When uninstall protection is on, bounce the user out of Shield's uninstall
 * dialog (and, while device admin is active, the "deactivate device admin"
 * screen) — unless a parent has unlocked a removal window with the PIN. The
 * uninstall bounce doesn't depend on device admin: after a PIN unlock that
 * didn't end in an uninstall, admin stays off until it is turned on again
 * (ProtectionReminder asks), and the uninstall dialog must stay guarded.
 */
internal class UninstallGuard(
    private val service: AccessibilityService,
    /** Shield's own launcher label — used to scope the uninstall guard to this app. */
    private val ownAppLabel: () -> String,
) {
    fun onWindowState(packageName: String, className: String?, text: String?) {
        if (!ProtectionLocalStore.isBlocked(service)) return
        if (ProtectionLocalStore.isUnlocked(service)) return
        // Android's "Activate device admin app?" page has an "Uninstall app" button
        // too; while Shield isn't an admin yet it's the step protection needs.
        if (!DeviceAdmin.isActive(service) && className?.contains("DeviceAdminAdd") == true) return
        if (ProtectionLocalStore.isUninstallScreen(packageName, className, text, ownAppLabel()) ||
            (DeviceAdmin.isActive(service) && ProtectionLocalStore.isAdminRemovalScreen(packageName, className, text))
        ) {
            Diag.warn(
                "guard",
                "uninstall/admin-removal screen bounced pkg=$packageName class=${className.orEmpty().substringAfterLast('.')}",
            )
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
    }
}
