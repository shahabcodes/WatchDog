package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.shield.install.InstallScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * The install guard's accessibility side: tells sideloaded apps apart, stops
 * Android's install screen from updating a blocked app (covering the installer
 * while it reads which app it is), and reports an update that got in anyway.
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
     * An app was (re)installed. Re-evaluate the install source so the install
     * guard's launch-time block reflects where this copy actually came from.
     */
    fun onPackageAdded(pkg: String, replacing: Boolean) {
        sideloadedCache.remove(pkg)
        if (!replacing) return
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
        val texts = InstallScreen.texts(runCatching { service.rootInActiveWindow }.getOrNull()) +
            listOfNotNull(text)
        val pkg = InstallScreen.updateTarget(texts, className, blocked, installSource)
            ?: return false
        Diag.info("guard", "sideloaded update stopped at the installer")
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
        /** How long the installer stays covered while Shield reads which app it is. */
        const val INSTALLER_COVER_MS = 1_500L
        const val BLOCKED_APPS_TTL_MS = 5 * 60_000L
        const val INSTALLER_CHECK_MS = 150L
    }
}
