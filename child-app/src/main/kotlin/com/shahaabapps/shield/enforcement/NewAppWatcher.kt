package com.shahaabapps.shield.enforcement

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.model.PendingApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Detects newly installed apps so they can be held for the parent's review
 * (when enabled), and tells the install guard about (re)installs.
 */
internal class NewAppWatcher(
    private val context: Context,
    private val inputs: EnforcementInputs,
    private val scope: CoroutineScope,
    private val authRepository: AuthRepository,
    private val pendingAppsRepository: PendingAppsRepository,
    private val installGuard: () -> InstallGuardController,
    private val newAppsBlocked: () -> Boolean,
    private val enforce: (String) -> Unit,
) {
    private val packageAddedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
            val pkg = intent.data?.schemeSpecificPart ?: return
            if (pkg == this@NewAppWatcher.context.packageName) return
            val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
            installGuard().onPackageAdded(pkg, replacing)
            if (replacing) return
            if (!ProtectionLocalStore.isBlockNewApps(this@NewAppWatcher.context)) return
            handleNewApp(pkg)
        }
    }

    fun register() {
        runCatching {
            context.registerReceiver(
                packageAddedReceiver,
                IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") },
            )
        }
    }

    fun unregister() {
        runCatching { context.unregisterReceiver(packageAddedReceiver) }
    }

    private fun handleNewApp(pkg: String) {
        val childId = authRepository.currentUserIdOrNull() ?: return
        val pm = context.packageManager
        // Only user-facing (launchable) apps.
        pm.getLaunchIntentForPackage(pkg) ?: return
        val label = runCatching {
            pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
        }.getOrDefault(pkg)
        scope.launch {
            // Supervised via the pending list (see pendingPackages) until a parent
            // reviews it; app rules are parent-only, so the parent's choice writes
            // the lasting rule.
            inputs.pendingPackages = inputs.pendingPackages + pkg
            pendingAppsRepository.add(childId, PendingApp(pkg, label, System.currentTimeMillis()))
            // Blocked mode: if the new app is already in front, block it now.
            if (newAppsBlocked() && inputs.lastForegroundPackage == pkg) enforce(pkg)
        }
    }
}
