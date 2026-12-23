package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.shield.install.InstallNotices
import com.shahaabapps.shield.install.InstallScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * The install guard: tells sideloaded apps apart, stops Android's install screen
 * from updating a blocked app (covering the installer while it reads which app
 * it is), keeps a blocked app that was sideloaded closed, and reports an update
 * that got in anyway. It needs no file access.
 * Main thread, except [isSideloaded] and [prewarmBlockedApps].
 */
internal class InstallGuardController(
    private val service: AccessibilityService,
    private val inputs: EnforcementInputs,
    private val scope: CoroutineScope,
    private val mainHandler: Handler,
    private val launcher: BlockLauncher,
    private val contentEvents: ContentEvents,
    private val appLabelFor: (String) -> String,
    private val blockAttempts: () -> BlockAttemptRecorder,
) {
    private val packageManager get() = service.packageManager

    /** Cache of whether a package was sideloaded (not from Play Store). */
    private val sideloadedCache = ConcurrentHashMap<String, Boolean>()

    /** When each package was first installed (cleared when it is installed again). */
    private val installedAtCache = ConcurrentHashMap<String, Long>()

    private val state get() = service.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)

    /** The policy as last seen by [onPolicyChanged], to notice "only listed apps" being switched off. */
    @Volatile private var lastPolicy: InstallGuard? = null

    /** The last app in front that wasn't the installer: the one that opened it. */
    @Volatile private var installSource: String? = null

    @Volatile private var blockedAppsCache: Triple<InstallGuard, Long, Map<String, String>>? = null

    private var lastInstallerCheckAt = 0L

    /** The installer turned out not to be updating a blocked app: uncover it. */
    private val installerCoverRelease = Runnable { launcher.bridgeCover.hide() }
    private val installerRecheck = Runnable {
        lastInstallerCheckAt = SystemClock.uptimeMillis()
        guardSideloadUpdate(null, null)
    }

    /** An app came to the front: remember it as what opened the installer. */
    fun noteForeground(packageName: String, installer: Boolean) {
        if (!installer && packageName !in BlockDecider.TRANSIENT_PACKAGES) installSource = packageName
    }

    /**
     * A window came up. Returns true when it was the installer updating a blocked
     * app and the update was stopped (nothing else should run for this event).
     */
    fun onWindowState(packageName: String, installer: Boolean, className: String?, eventText: String?): Boolean {
        // The install screen names the app only once it has read the APK, after
        // it opens: watch its content while it's up, so the update is stopped
        // as soon as the name shows, before Update can be tapped.
        if (packageName !in BlockDecider.TRANSIENT_PACKAGES) contentEvents.want("installer", installer && inputs.installGuard.enabled)
        if (installer && guardsInstalledApps()) {
            // Cover the installer while it reads which app it is (rotating it used to
            // leave Update usable for about a second before the block); lifted
            // shortly if it isn't a blocked app.
            launcher.bridgeCover.show(dark = false)
            mainHandler.removeCallbacks(installerCoverRelease)
            mainHandler.postDelayed(installerCoverRelease, INSTALLER_COVER_MS)
        }
        return installer && guardSideloadUpdate(className, eventText)
    }

    /** The install guard is on and blocks at least one installed app (as last built). */
    private fun guardsInstalledApps(): Boolean =
        inputs.supervised && inputs.installGuard.enabled && blockedAppsCache?.third?.isNotEmpty() == true

    /** Install-screen content changed: check it now, then at most every [INSTALLER_CHECK_MS]. */
    fun onInstallerContent(className: String?) {
        val now = SystemClock.uptimeMillis()
        mainHandler.removeCallbacks(installerRecheck)
        if (now - lastInstallerCheckAt >= INSTALLER_CHECK_MS) {
            lastInstallerCheckAt = now
            guardSideloadUpdate(className, null)
        } else {
            // A trailing check, so the last change in a burst is never missed.
            mainHandler.postDelayed(installerRecheck, INSTALLER_CHECK_MS)
        }
    }

    /**
     * The parent's policy arrived or changed. Notes when "only listed apps may be
     * sideloaded" came on: apps sideloaded from then on stay closed, while the
     * ones already on the phone keep working.
     */
    fun onPolicyChanged() {
        val guard = inputs.installGuard
        val allowOnly = guard.enabled && guard.allowlist
        val was = lastPolicy?.let { it.enabled && it.allowlist } == true
        lastPolicy = guard
        when {
            allowOnly && state.getLong(KEY_ALLOW_ONLY_SINCE, 0L) == 0L ->
                state.edit().putLong(KEY_ALLOW_ONLY_SINCE, System.currentTimeMillis()).apply()
            // Only a change seen while running clears it: the empty policy Shield
            // starts with, before the parent's is read, must not.
            was && !allowOnly -> state.edit().remove(KEY_ALLOW_ONLY_SINCE).apply()
        }
        prewarmBlockedApps()
    }

    /**
     * Whether the install guard keeps [pkg] closed: a blocked app that didn't come
     * from the Play Store. With "only listed apps", just the ones installed since
     * that was switched on.
     */
    fun keepsClosed(pkg: String): Boolean {
        if (pkg == service.packageName) return false
        val guard = inputs.installGuard
        if (!guard.blocks(pkg)) return false
        return InstallGuardLaunch.keepsClosed(
            guard = guard,
            sideloaded = isSideloaded(pkg),
            installedAt = installedAt(pkg),
            allowOnlySince = state.getLong(KEY_ALLOW_ONLY_SINCE, 0L),
        )
    }

    private fun installedAt(pkg: String): Long = installedAtCache.getOrPut(pkg) {
        runCatching { packageManager.getPackageInfo(pkg, 0).firstInstallTime }.getOrDefault(0L)
    }

    /**
     * An app was (re)installed. Re-evaluate the install source so the install
     * guard's launch-time block reflects where this copy actually came from.
     */
    fun onPackageAdded(pkg: String, replacing: Boolean) {
        sideloadedCache.remove(pkg)
        installedAtCache.remove(pkg)
        if (!replacing) {
            // A blocked app was sideloaded: it stays closed. Tell the child (who can
            // ask) and the parent now, not only when it is first opened.
            if (inputs.supervised && keepsClosed(pkg)) {
                Diag.info("guard", "blocked app installed from outside the Play Store")
                val label = appLabelFor(pkg)
                InstallNotices.installedButClosed(service, label, pkg)
                blockAttempts().record(pkg, label, BlockAttemptReason.INSTALL_GUARD)
            }
            return
        }
        // An update the install guard should have stopped got in anyway: from a
        // computer (adb install, which no app can block) or another installer.
        // Tell the parent; it used to pass unnoticed.
        val guard = inputs.installGuard
        if (guard.enabled && guard.blocks(pkg) && isSideloaded(pkg)) {
            Diag.warn("guard", "blocked app updated from outside the Play Store")
            blockAttempts().record(pkg, appLabelFor(pkg), BlockAttemptReason.SIDELOAD_UPDATED)
        }
    }

    /**
     * True when [pkg] is a user-installed app that did NOT come from the Play
     * Store. System / pre-installed apps (launcher, dialer, settings…) are never
     * treated as sideloaded, so allowlist mode can't block them and brick the
     * device. A non-system app with a null/other installer (incl. adb) counts as
     * sideloaded.
     */
    fun isSideloaded(pkg: String): Boolean = sideloadedCache.getOrPut(pkg) {
        val appInfo = runCatching { packageManager.getApplicationInfo(pkg, 0) }.getOrNull()
        val systemFlags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        if (appInfo == null || (appInfo.flags and systemFlags) != 0) return@getOrPut false
        val installer = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                packageManager.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION") packageManager.getInstallerPackageName(pkg)
            }
        }.getOrNull()
        installer != "com.android.vending"
    }

    /**
     * Builds the blocked apps' names in the background whenever the policy
     * changes (and every few minutes), so the install screen check never waits
     * on reading every app's name.
     */
    fun prewarmBlockedApps() {
        scope.launch(Dispatchers.Default) { runCatching { blockedInstalledApps() } }
    }

    /**
     * Stops Android's install screen from updating an app the install guard
     * blocks, wherever the APK came from (the download quarantine only sees
     * Downloads). The child gets the block screen, which asks to allow it.
     */
    private fun guardSideloadUpdate(className: String?, text: String?): Boolean {
        if (!inputs.supervised || !inputs.installGuard.enabled) return false
        // The names built in the background; only a policy that just changed builds them here.
        val cached = blockedAppsCache
        val blocked = if (cached != null && cached.first == inputs.installGuard) {
            if (SystemClock.uptimeMillis() - cached.second >= BLOCKED_APPS_TTL_MS) prewarmBlockedApps()
            cached.third
        } else {
            blockedInstalledApps()
        }
        if (blocked.isEmpty()) return false
        // Only the install screen's own texts: the check also runs just after it
        // closes, when the window in front is the home screen or another app, and
        // an app name there (an icon's label) was taken for the one being updated.
        val root = runCatching { service.rootInActiveWindow }.getOrNull()
        val onInstaller = InstallScreen.isInstallerWindow(root?.packageName?.toString())
        val texts = (if (onInstaller) InstallScreen.texts(root) else emptyList()) + listOfNotNull(text)
        val pkg = InstallScreen.updateTarget(texts, className, blocked, installSource)
            ?: return false
        Diag.info("guard", "sideloaded update stopped at the installer window=${if (onInstaller) "installer" else "none"}")
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        // Keep the installer cover up until the block screen replaces it.
        mainHandler.removeCallbacks(installerCoverRelease)
        launcher.blockApp(pkg, appLabelFor(pkg), INSTALL_GUARD_REASON, BlockAttemptReason.INSTALL_GUARD)
        return true
    }

    /**
     * Installed apps (not system apps, not Shield) the install guard blocks, by
     * name. Rebuilt only when the policy changes, or every few minutes for new apps.
     */
    // The manifest's <queries> make every launchable app visible, which covers every
    // app the child can open; the broad QUERY_ALL_PACKAGES is deliberately not used.
    @SuppressLint("QueryPermissionsNeeded")
    private fun blockedInstalledApps(): Map<String, String> {
        val guard = inputs.installGuard
        val now = SystemClock.uptimeMillis()
        blockedAppsCache?.let { (forGuard, at, map) ->
            if (forGuard == guard && now - at < BLOCKED_APPS_TTL_MS) return map
        }
        val map = runCatching {
            packageManager.getInstalledApplications(0)
                .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
                .filter { it.packageName != service.packageName && guard.blocks(it.packageName) }
                .associate { it.loadLabel(packageManager).toString() to it.packageName }
                .filterKeys { it.isNotBlank() }
        }.getOrDefault(emptyMap())
        blockedAppsCache = Triple(guard, now, map)
        return map
    }

    private companion object {
        const val STATE_PREFS = "install_guard_state"
        const val KEY_ALLOW_ONLY_SINCE = "allowOnlySince"

        /** How long the installer stays covered while Shield reads which app it is. */
        const val INSTALLER_COVER_MS = 1_500L
        const val BLOCKED_APPS_TTL_MS = 5 * 60_000L
        const val INSTALLER_CHECK_MS = 150L
    }
}
