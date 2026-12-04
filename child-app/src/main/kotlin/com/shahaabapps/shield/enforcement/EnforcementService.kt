package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.blockattempt.BlockAttemptRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.screenshot.ScreenshotRepository
import com.shahaabapps.core.firebase.tracking.ChildTimeZoneRepository
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.firebase.watch.WatchShotRepository
import com.shahaabapps.shield.install.InstallScreen
import com.shahaabapps.shield.location.GeofenceSyncService
import com.shahaabapps.shield.location.LocationFlushWorker
import com.shahaabapps.shield.location.LocationSyncWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Watches foreground app changes and blocks apps that violate their rule
 * (hard block, daily limit reached, or outside allowed hours). Apps in a pop-up,
 * split screen or picture-in-picture are covered in place by [WindowGuard].
 *
 * The service owns the lifecycle and the event order; the work is done by its
 * collaborators: [BlockDecider], [BlockLauncher], [InstallGuardController],
 * [RemoteScreenshots], [UsageReporter], [RecheckLoop], [UninstallGuard] and
 * [NewAppWatcher].
 */
@AndroidEntryPoint
class EnforcementService : AccessibilityService() {

    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var childRepository: ChildRepository
    @Inject lateinit var usageTracker: UsageTracker
    @Inject lateinit var usageRepository: UsageRepository
    @Inject lateinit var pendingAppsRepository: PendingAppsRepository
    @Inject lateinit var timeZoneRepository: ChildTimeZoneRepository
    @Inject lateinit var screenshotRepository: ScreenshotRepository
    @Inject lateinit var requestRepository: RequestRepository
    /** The parent's rules with this phone's own restrictions on top. */
    @Inject lateinit var phoneLocks: PhoneLocks
    @Inject lateinit var blockAttemptRepository: BlockAttemptRepository
    @Inject lateinit var watchShotRepository: WatchShotRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val inputs = EnforcementInputs()

    private val grabber = ScreenGrabber(this, mainHandler)
    private val decider: BlockDecider by lazy { BlockDecider(this, inputs, usageTracker) { installGuard.isSideloaded(it) } }
    private val launcher: BlockLauncher by lazy { BlockLauncher(this) { blockAttempts } }
    private val installGuard: InstallGuardController by lazy {
        InstallGuardController(
            service = this,
            inputs = inputs,
            scope = serviceScope,
            mainHandler = mainHandler,
            launcher = launcher,
            contentEvents = contentEvents,
            appLabelFor = { decider.appLabelFor(it) },
            blockAttempts = { blockAttempts },
        )
    }
    private val remoteScreenshots by lazy {
        RemoteScreenshots(this, serviceScope, screenshotRepository, authRepository::currentUserIdOrNull, grabber)
    }
    private val usageReporter by lazy { UsageReporter(serviceScope, authRepository, usageTracker, usageRepository) }
    private val recheckLoop by lazy {
        RecheckLoop(
            scope = serviceScope,
            frontPackage = {
                runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
                    ?: inputs.lastForegroundPackage
            },
            onRecheck = { front ->
                runCatching {
                    scanWindows()
                    settingsGuard.recheck()
                    enforce(front)
                }
                usageReporter.sendIfChanged()
            },
        )
    }
    private val uninstallGuard by lazy { UninstallGuard(this) { ownAppLabel } }
    private val newAppWatcher by lazy {
        NewAppWatcher(
            context = this,
            inputs = inputs,
            scope = serviceScope,
            authRepository = authRepository,
            pendingAppsRepository = pendingAppsRepository,
            installGuard = { installGuard },
            newAppsBlocked = decider::newAppsBlocked,
            enforce = ::enforce,
        )
    }

    private var lastWindowScanAt = 0L
    private var windowScanPosted = false
    private val windowScanRunnable = Runnable {
        windowScanPosted = false
        scanWindows()
    }

    private val windowGuard by lazy {
        WindowGuard(
            service = this,
            coverFor = decider::coverFor,
            neverCover = ::neverCover,
            onAsk = ::askFromCover,
            onCovered = { cover -> blockAttempts.record(cover.pkg, cover.label, cover.kind) },
        )
    }

    /** Keeps the child off Shield's own Settings pages while they're locked. */
    private val contentEvents by lazy { ContentEvents(this) }
    private val settingsGuard by lazy { SettingsGuard(this, contentEvents) { ownAppLabel } }

    /** "Supervised" apps: random screenshots while one is in use (API 30+). */
    private val watchCapturer by lazy {
        WatchCapturer(
            context = this,
            scope = serviceScope,
            repository = watchShotRepository,
            childId = authRepository::currentUserIdOrNull,
            front = { inputs.lastForegroundPackage },
            isShowing = { pkg ->
                val root = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
                (root == null || root == pkg) && inputs.supervised && decider.decide(pkg) == null
            },
            intervalFor = { pkg ->
                val rule = inputs.rulesByPackage[pkg]
                when {
                    !inputs.supervised -> 0
                    rule != null && rule.watched -> rule.watchEverySeconds
                    // A new app awaiting review is supervised until the parent decides
                    // (unless the parent chose to block new apps instead).
                    rule == null && pkg in inputs.pendingPackages && !decider.newAppsBlocked() -> NEW_APP_WATCH_SECONDS
                    else -> 0
                }
            },
            labelFor = decider::appLabelFor,
            grab = { onResult -> grabber.grab(WATCH_MAX_WIDTH, WATCH_QUALITY, onResult = onResult) },
        )
    }

    private val feeds by lazy {
        EnforcementFeeds(
            context = this,
            scope = serviceScope,
            inputs = inputs,
            phoneLocks = phoneLocks,
            childRepository = childRepository,
            pendingAppsRepository = pendingAppsRepository,
            requestRepository = requestRepository,
            timeZoneRepository = timeZoneRepository,
            onBlockInputsChanged = ::onBlockInputsChanged,
            onInstallGuardChanged = { installGuard.prewarmBlockedApps() },
        )
    }

    /** Tells the parents (throttled, sealed) when the child tries a blocked app. */
    private val blockAttempts by lazy {
        BlockAttemptRecorder(this, blockAttemptRepository, authRepository::currentUserIdOrNull, serviceScope)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Diag.info("service", "enforcement (accessibility) connected")
        // Watchdog: the accessibility service is the component the OS keeps alive
        // most reliably, so use it to keep location flowing — (re)schedule the
        // backstop workers and best-effort restart the (OEM-killable) location
        // foreground service.
        runCatching { LocationSyncWorker.schedule(this) }
        runCatching { LocationFlushWorker.schedulePeriodic(this) }
        runCatching { GeofenceSyncService.start(this) }
        inputs.multiWindowBlock = ProtectionLocalStore.multiWindowBlock(this)
        val childId = authRepository.currentUserIdOrNull() ?: return
        feeds.startRuleFeeds(childId)
        // Parent screenshot requests — captured silently via the accessibility
        // screenshot API (no MediaProjection, no on-screen indicator). API 30+.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) remoteScreenshots.start(childId)
        inputs.focusExempt = FocusExempt.compute(this)
        recheckLoop.start()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) watchCapturer.start()
        serviceScope.launch { runCatching { TrustedClock.syncIfStale() } }
        feeds.startSettingsFeeds(childId)

        newAppWatcher.register()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        when (event?.eventType) {
            // A pop-up / split / PiP window appeared, moved or closed.
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> { requestWindowScan(); return }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> Unit
            // Only subscribed while Settings is open (SettingsGuard).
            // Only subscribed while Settings or the install screen is open.
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                val pkg = event.packageName?.toString() ?: return
                if (InstallScreen.isInstaller(pkg)) {
                    installGuard.onInstallerContent(event.className?.toString())
                } else {
                    settingsGuard.onContentChanged(pkg)
                }
                return
            }
            else -> return
        }
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString()
        // Shield's own window (the block screen) is up: the bridge cover can go.
        if (packageName == this@EnforcementService.packageName && launcher.bridgeCover.showing) launcher.bridgeCover.hide()
        if (packageName !in BlockDecider.TRANSIENT_PACKAGES) inputs.lastForegroundPackage = packageName
        val installer = InstallScreen.isInstaller(packageName)
        installGuard.noteForeground(packageName, installer)

        // Uninstall protection runs independently of app-limit enforcement.
        val eventText = event.text.joinToString(" ").ifBlank { null }
        uninstallGuard.onWindowState(packageName, className, eventText)
        if (installGuard.onWindowState(packageName, installer, className, eventText)) return
        settingsGuard.onWindowState(packageName, className, eventText)

        // Refresh which apps sit in a pop-up / split / PiP first, so an app opened
        // straight into one is covered in place, not blocked full-screen beneath it.
        scanWindows()
        // Android's permission dialog is its own app, drawn over the app that
        // asked: judge the app underneath, or a blocked app's dialog stays up.
        if (isPermissionDialog(packageName)) appBehindDialog()?.let { enforce(it) }
        enforce(packageName)
    }

    private fun isPermissionDialog(pkg: String): Boolean = pkg.contains("permissioncontroller", ignoreCase = true)

    /** The app window under a permission dialog, if one shows. */
    private fun appBehindDialog(): String? = runCatching {
        windows.asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { w -> w.root?.let { r -> r.packageName?.toString().also { r.recycle() } } }
            .firstOrNull { it != packageName && !isPermissionDialog(it) && it !in BlockDecider.TRANSIENT_PACKAGES }
    }.getOrNull()

    /** Scans app windows at most every [WINDOW_SCAN_MIN_MS]; a burst ends with one trailing scan. */
    private fun requestWindowScan() {
        if (windowScanPosted) return
        val wait = lastWindowScanAt + WINDOW_SCAN_MIN_MS - SystemClock.uptimeMillis()
        if (wait <= 0) {
            scanWindows()
        } else {
            windowScanPosted = true
            mainHandler.postDelayed(windowScanRunnable, wait)
        }
    }

    private fun scanWindows() {
        lastWindowScanAt = SystemClock.uptimeMillis()
        runCatching { windowGuard.scan() }
            .onFailure { Diag.warn("enforce", "window scan failed", it) }
    }

    /** Rules, grants, focus or settings changed: re-decide covered windows now. */
    private fun onBlockInputsChanged() {
        mainHandler.post {
            windowGuard.invalidate()
            requestWindowScan()
        }
    }

    /**
     * Applies focus windows, install guard, new-app review and app rules to the app
     * in front. Runs on each window change AND every [RecheckLoop.RECHECK_MS] while
     * an app stays open, so a limit or bedtime that starts mid-use still applies.
     */
    private fun enforce(packageName: String) {
        // In a pop-up / split / PiP window the app is covered in place (WindowGuard);
        // a full-screen BlockActivity would open underneath a floating pop-up.
        if (packageName in windowGuard.partialPackages) return
        val decision = decider.decide(packageName) ?: return
        launcher.blockApp(packageName, decision.label, decision.reason, decision.kind)
    }

    private fun neverCover(pkg: String): Boolean =
        pkg == packageName || pkg in BlockDecider.TRANSIENT_PACKAGES || pkg == "android" || pkg == homePackage

    private val homePackage: String? by lazy {
        runCatching {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }.getOrNull()
    }

    /** "Ask…" tapped on a cover: the same request BlockActivity sends. */
    private fun askFromCover(cover: WindowGuard.Cover) {
        val request = cover.ask ?: return
        val childId = authRepository.currentUserIdOrNull() ?: return
        serviceScope.launch { runCatching { requestRepository.create(childId, request) } }
    }

    /**
     * Triggered by a parent screenshot request — from an FCM data push (instant, even
     * when dozing) or the Firestore listener (fallback). See [RemoteScreenshots.onRequest].
     * Safe to call from any thread.
     */
    fun onRemoteCaptureCommand(nonce: Long) {
        remoteScreenshots.onRequest(nonce)
    }

    /** Shield's own launcher label — used to scope the uninstall guard to this app. */
    private val ownAppLabel: String by lazy {
        runCatching { applicationInfo.loadLabel(packageManager).toString() }.getOrDefault("")
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        // Info: Android restarts the service within seconds (seen in diagnostics);
        // someone switching it off is logged as a warning by the permission check.
        Diag.info("service", "enforcement (accessibility) destroyed")
        launcher.bridgeCover.hide()
        recheckLoop.stop()
        runCatching { watchCapturer.stop() }
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { windowGuard.clear() }
        runCatching { settingsGuard.clear() }
        super.onDestroy()
        if (instance === this) instance = null
        newAppWatcher.unregister()
        runCatching { grabber.shutdown() }
        serviceScope.cancel()
    }

    companion object {
        /** The running accessibility service, so the FCM push can trigger a capture. */
        @Volatile
        var instance: EnforcementService? = null
            private set

        // Watched-app shots are smaller than on-demand ones (sent often): about 50 KB each.
        private const val WATCH_MAX_WIDTH = 720
        private const val WATCH_QUALITY = 60

        /** A new app awaiting review: one screenshot a minute. */
        private const val NEW_APP_WATCH_SECONDS = 60

        /** Window changes are scanned at most this often (~3 a second). */
        private const val WINDOW_SCAN_MIN_MS = 333L
    }
}
