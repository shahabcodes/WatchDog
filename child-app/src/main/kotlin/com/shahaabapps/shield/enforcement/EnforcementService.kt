package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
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
import com.shahaabapps.core.model.PictureCheck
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
    private val decider: BlockDecider by lazy { BlockDecider(this, inputs, usageTracker) { installGuard.keepsClosed(it) } }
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
            frontPackage = ::frontPackage,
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

    private val windowScans = WindowScanThrottle(mainHandler, WINDOW_SCAN_MIN_MS, ::scanAndRecheckFront)

    /** The app in front: the active window's, else the last one seen opening. */
    private fun frontPackage(): String? =
        runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull() ?: inputs.lastForegroundPackage

    /**
     * Scans the windows, then checks the app in front again if it has just left a
     * pop-up / split. An app opening over the closing launcher briefly shares the
     * screen with it, so it looks partial and is skipped by [enforce]; without this
     * it would stay open until the next [RecheckLoop] round.
     */
    private fun scanAndRecheckFront() {
        val wasPartial = windowGuard.partialPackages
        runCatching { windowGuard.scan() }
            .onFailure { Diag.warn("enforce", "window scan failed", it) }
        val front = frontPackage() ?: return
        if (front in wasPartial && front !in windowGuard.partialPackages) enforce(front)
    }

    private val windowGuard by lazy {
        WindowGuard(
            service = this,
            coverFor = decider::coverFor,
            neverCover = ::neverCover,
            onAsk = ::askFromCover,
            onOpenFullScreen = ::openFullScreenFromCover,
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
            isShowing = ::watchedAppShowing,
            intervalFor = ::watchSecondsFor,
            labelFor = decider::appLabelFor,
            grab = { onResult -> grabber.grab(WATCH_MAX_WIDTH, WATCH_QUALITY, onResult = onResult) },
        )
    }

    /** Whether [pkg] is really the app on screen right now, and open. */
    private fun watchedAppShowing(pkg: String): Boolean {
        val root = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        return (root == null || root == pkg) && inputs.supervised && decider.decide(pkg) == null
    }

    /** Seconds between screenshots of [pkg]; 0 when none are taken of it. */
    private fun watchSecondsFor(pkg: String): Int = watchIntervalSeconds(
        supervised = inputs.supervised,
        rule = inputs.rulesByPackage[pkg],
        pending = pkg in inputs.pendingPackages,
        newAppsBlocked = decider::newAppsBlocked,
        newAppSeconds = NEW_APP_WATCH_SECONDS,
    )

    /** Over an app while "Check pictures" takes its second look at a suspicious screen. */
    private val pictureCover by lazy { BridgeCover(this, PICTURE_COVER_MS) }

    /** "Check pictures" apps: the screen is checked on this phone while one is in use (API 30+). */
    private val pictureChecker by lazy {
        PictureChecker(
            context = this,
            scope = serviceScope,
            // The active window's app, so checking resumes by itself after the service restarts.
            front = ::frontPackage,
            wants = { pkg ->
                val rule = inputs.rulesByPackage[pkg]?.takeIf { inputs.supervised && decider.decide(pkg) == null }
                val wants = PictureChecker.Wants(pictures = rule?.checkPictures == true, hidden = rule?.closeWhenHidden == true)
                wants.takeIf { it.pictures || it.hidden }
            },
            grab = { onError, onResult -> grabber.grabBitmap(PICTURE_MAX_WIDTH, onError, onResult) },
            classifier = PictureClassifier(this),
            limits = { pkg -> PictureDebug.limits(this, inputs.rulesByPackage[pkg]?.pictureLevel ?: 0) },
            cover = { show -> mainHandler.post { if (show) pictureCover.show(dark = true) else pictureCover.hide() } },
            onHit = ::onExplicitPicture,
            onHidden = ::onHiddenScreen,
        )
    }

    /** Closes [pkg] (block screen) and keeps it closed for the rule's time; the parents get an alert. */
    private fun onExplicitPicture(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        val minutes = PictureCheck.hold(inputs.rulesByPackage[pkg]?.pictureHoldMinutes ?: PictureCheck.DEFAULT_HOLD)
        PictureHolds.hold(pkg, now + minutes * MS_PER_MINUTE, now)
        windowGuard.invalidate()
        windowScans.request()
        enforce(pkg)
    }

    /** Closes [pkg], which keeps hiding its screen (a private tab); the parents get an alert. */
    private fun onHiddenScreen(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        // Long enough for the block screen to show; then the app may open again, on another tab.
        PictureHolds.hold(pkg, now + HIDDEN_HOLD_MS, now, hidden = true)
        windowGuard.invalidate()
        windowScans.request()
        enforce(pkg)
    }

    private val feeds by lazy {
        EnforcementFeeds(
            context = this,
            scope = serviceScope,
            inputs = inputs,
            phoneLocks = phoneLocks,
            repositories = EnforcementFeeds.Repositories(
                child = childRepository,
                pendingApps = pendingAppsRepository,
                requests = requestRepository,
                timeZone = timeZoneRepository,
            ),
            onBlockInputsChanged = ::onBlockInputsChanged,
            onInstallGuardChanged = { installGuard.onPolicyChanged() },
            ruleChanges = RuleChangeNotifier(this, serviceScope, phoneLocks, decider::appLabelFor),
        )
    }

    /** Tells the parents (throttled, sealed) when the child tries a blocked app. */
    private val blockAttempts by lazy {
        BlockAttemptRecorder(this, blockAttemptRepository, authRepository::currentUserIdOrNull, serviceScope)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        // Closed screens ask this for "Still open for you".
        StillOpen.source = { decider.stillOpen(it) }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) pictureChecker.start()
        serviceScope.launch { runCatching { TrustedClock.syncIfStale() } }
        feeds.startSettingsFeeds(childId)

        newAppWatcher.register()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        when (event?.eventType) {
            // A pop-up / split / PiP window appeared, moved or closed.
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> windowScans.request()
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowStateChanged(event)
            // Only subscribed while Settings or the install screen is open.
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> onWindowContentChanged(event)
            else -> Unit
        }
    }

    private fun onWindowContentChanged(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (InstallScreen.isInstaller(pkg)) {
            installGuard.onInstallerContent(event.className?.toString())
        } else {
            settingsGuard.onContentChanged(pkg)
        }
    }

    private fun onWindowStateChanged(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString()
        // Shield's own window (the block screen) is up: the bridge cover can go.
        if (packageName == this.packageName && launcher.bridgeCover.showing) launcher.bridgeCover.hide()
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
        if (isPermissionDialog(packageName)) appBehindPermissionDialog()?.let { enforce(it) }
        enforce(packageName)
    }

    private fun scanWindows() = windowScans.scanNow()

    /** Rules, grants, focus or settings changed: re-decide covered windows now. */
    private fun onBlockInputsChanged() {
        mainHandler.post {
            windowGuard.invalidate()
            windowScans.request()
            // A rule changed for the app in use: apply it now, not at the next recheck.
            frontPackage()?.let(::enforce)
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
        val ruleUpdatedAt = inputs.rulesByPackage[packageName]?.updatedAtMillis ?: 0L
        launcher.blockApp(packageName, decision.label, decision.reason, decision.kind, ruleUpdatedAt)
    }

    private fun neverCover(pkg: String): Boolean =
        pkg == packageName || pkg in BlockDecider.TRANSIENT_PACKAGES || pkg == "android" || pkg == homePackage

    private val homePackage: String? by lazy { homeScreenPackage() }

    /** "Ask…" tapped on a cover: the same request BlockActivity sends. */
    private fun askFromCover(cover: WindowGuard.Cover) {
        val request = cover.ask ?: return
        val childId = authRepository.currentUserIdOrNull() ?: return
        serviceScope.launch { runCatching { requestRepository.create(childId, request) } }
    }

    /**
     * "Open … full screen" tapped on a small-window cover: the app's normal start, where every rule
     * applies as always. Only a cover whose app is open has the button; if a rule has closed the
     * app since, nothing is started and the windows are decided again.
     */
    private fun openFullScreenFromCover(cover: WindowGuard.Cover) {
        if (!cover.offersFullScreen || decider.decide(cover.pkg) != null) {
            onBlockInputsChanged()
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(cover.pkg) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(launch) }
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
        pictureCover.hide()
        recheckLoop.stop()
        runCatching { watchCapturer.stop() }
        runCatching { pictureChecker.stop() }
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { windowGuard.clear() }
        runCatching { settingsGuard.clear() }
        super.onDestroy()
        if (instance === this) {
            instance = null
            StillOpen.source = null
        }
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

        /** Wide enough for the model's 384 px squares; small enough to copy quickly. */
        private const val PICTURE_MAX_WIDTH = 540

        /** The longest the "Check pictures" cover stays up by itself: a slow phone's second look. */
        private const val PICTURE_COVER_MS = 5_000L

        /** How long an app stays closed after "Check pictures" closed it. */
        private const val MS_PER_MINUTE = 60_000L
        private const val HIDDEN_HOLD_MS = 5_000L
        private const val WATCH_QUALITY = 60

        /** A new app awaiting review: one screenshot a minute. */
        private const val NEW_APP_WATCH_SECONDS = 60

        /** Window changes are scanned at most this often (~3 a second). */
        private const val WINDOW_SCAN_MIN_MS = 333L
    }
}
