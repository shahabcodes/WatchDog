package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.BlockAttemptReason
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/**
 * Finds apps open in a pop-up (Samsung "pop-up view" / freeform), split screen or
 * picture-in-picture. Those are extra windows that are often not focused, so the
 * window-state events and rootInActiveWindow miss them, and a full-screen
 * BlockActivity would open UNDER a floating pop-up. A blocked one is covered in
 * place with an accessibility overlay, then closed via its caption / PiP controls
 * when one can be found; otherwise the cover stays until the window goes away or
 * the app is allowed. Main thread only.
 *
 * Window modes come from [WindowClassifier], the cover from [CoverViews] and the
 * close controls from [CloseControls].
 */
internal class WindowGuard(
    private val service: AccessibilityService,
    /** What to cover [pkg]'s window (a floating player when [pip]) with, or null when it may be used there. */
    private val coverFor: (pkg: String, pip: Boolean) -> Cover?,
    /** Shield, the launcher, keyboards and system UI are never covered. */
    private val neverCover: (pkg: String) -> Boolean,
    onAsk: (Cover) -> Unit,
    /** "Open … full screen" was tapped on a cover that [Cover.offersFullScreen]. */
    onOpenFullScreen: (Cover) -> Unit,
    /** A new cover went up: the child tried to use a blocked app in this window. */
    private val onCovered: (Cover) -> Unit,
) {
    enum class Mode(val diag: String) { FULLSCREEN("large window"), SPLIT("split"), POPUP("popup"), PIP("pip"), PINNED("pinned app") }

    /** The block shown over one window. [ask] is null where no "Ask…" is offered. */
    data class Cover(
        val pkg: String,
        val title: String,
        val message: String,
        /** For diagnostics only (never the app's name). */
        val reason: String,
        /** The app's name and why it's blocked, for the parent's (sealed) alert only. */
        val label: String,
        val kind: BlockAttemptReason,
        val dark: Boolean,
        val askLabel: String?,
        val ask: TimeRequest?,
        /**
         * Set only where the app itself is open and just this small window is not allowed
         * ([windowRuleCover]). Null on the cover of an app that a rule closes.
         */
        val windowRule: WindowRule? = null,
    ) {
        /**
         * Whether the cover has "Open … full screen" and "Go to home screen". Decided from what the
         * cover is, never from its words: only a small-window cover, which has nothing to ask for.
         */
        val offersFullScreen: Boolean
            get() = windowRule != null && kind == BlockAttemptReason.MULTI_WINDOW && ask == null && askLabel == null
    }

    private class AppWindow(val window: AccessibilityWindowInfo, val pkg: String, val bounds: Rect, val mode: Mode)

    private class Shown(
        val view: View,
        val params: WindowManager.LayoutParams,
        val cover: Cover,
        val mode: Mode,
        var closeAttempts: Int = 0,
        var lastCloseAt: Long = 0L,
        /** No close control was found, so Home was pressed (once per window). */
        var homeAt: Long = 0L,
        var homeChecked: Boolean = false,
    )

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val views = CoverViews(service, onAsk, onOpenFullScreen) {
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }
    private val closeControls = CloseControls()
    private val shown = HashMap<Int, Shown>()
    /** Per-package decisions, briefly cached: a check can query usage stats. */
    private val decisions = HashMap<Pair<String, Boolean>, Pair<Cover?, Long>>()

    /** Packages currently in a pop-up / split / PiP window (covered here, not by BlockActivity). */
    @Volatile var partialPackages: Set<String> = emptySet()
        private set

    /** Drops cached decisions (rules, grants or settings changed). */
    fun invalidate() = decisions.clear()

    fun scan() {
        val windows = runCatching { service.windows }.getOrNull() ?: return
        try {
            val appWindows = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            // A pinned app ("Pin this app" in Recents): Android won't open the block
            // page or go Home until it's unpinned, so the app is covered instead.
            if (isPinned()) {
                coverPinned(appWindows)
                return
            }
            // One app window is the normal full-screen case: skip the rest (battery).
            if (appWindows.size <= 1) {
                partialPackages = emptySet()
                removeAll()
                return
            }
            val display = displaySize()
            if (display.x <= 0 || display.y <= 0) return
            val apps = classify(appWindows, windows, display)
            // With several app windows on screen, every blocked one is covered,
            // whatever its size: a large pop-up can be almost as big as the screen
            // (and then looked "full screen"), and the full-screen block page would
            // open underneath it. Covering a truly full-screen app is harmless.
            partialPackages = apps.map { it.pkg }.toSet()

            coverBlocked(apps) { app, cover ->
                show(app, cover)
                maybeClose(app, windows)
            }
        } finally {
            windows.forEach { it.releaseCompat() }
        }
    }

    private fun isPinned(): Boolean = runCatching {
        service.getSystemService(ActivityManager::class.java).lockTaskModeState ==
            ActivityManager.LOCK_TASK_MODE_PINNED
    }.getOrDefault(false)

    /** Covers the pinned app (the only app window) while it's blocked, with how to unpin it. */
    private fun coverPinned(appWindows: List<AccessibilityWindowInfo>) {
        val pinned = appWindows.mapNotNull { w -> packageOf(w)?.let { AppWindow(w, it, Rect().also(w::getBoundsInScreen), Mode.PINNED) } }
        partialPackages = pinned.map { it.pkg }.toSet()
        // A pinned app cannot be started again or left for Home, so its cover has neither button.
        coverBlocked(pinned) { app, cover ->
            show(app, cover.copy(message = cover.message + "\n\n" + str(R.string.kw_unpin_hint), windowRule = null))
        }
    }

    /** Calls [onBlocked] for each of [apps] that must be covered now, and drops every other cover. */
    private fun coverBlocked(apps: List<AppWindow>, onBlocked: (AppWindow, Cover) -> Unit) {
        val keep = HashSet<Int>()
        for (app in apps) {
            val cover = (if (neverCover(app.pkg)) null else decide(app.pkg, app.mode == Mode.PIP)) ?: continue
            keep += app.window.id
            onBlocked(app, cover)
        }
        shown.keys.filter { it !in keep }.forEach(::remove)
    }

    /** Removes every cover (service going away / no longer supervised). */
    fun clear() {
        removeAll()
        decisions.clear()
        partialPackages = emptySet()
    }

    /** The app windows with their package and mode (see [WindowClassifier]). */
    private fun classify(
        appWindows: List<AccessibilityWindowInfo>,
        all: List<AccessibilityWindowInfo>,
        display: Point,
    ): List<AppWindow> {
        val raw = appWindows.mapNotNull { w ->
            val pkg = packageOf(w) ?: return@mapNotNull null
            Triple(w, pkg, Rect().also(w::getBoundsInScreen))
        }
        val modes = WindowClassifier.classify(
            windows = raw.map { (w, _, r) -> WindowClassifier.Shape(r.width(), r.height(), w.isInPictureInPictureMode) },
            dividerShowing = all.any { it.type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER },
            displayWidth = display.x,
            displayHeight = display.y,
        )
        return raw.mapIndexed { i, (w, pkg, r) -> AppWindow(w, pkg, r, modes[i]) }
    }

    private fun decide(pkg: String, pip: Boolean): Cover? {
        val now = SystemClock.uptimeMillis()
        val key = pkg to pip
        decisions[key]?.let { (cover, at) -> if (now - at < DECISION_TTL_MS) return cover }
        val cover = runCatching { coverFor(pkg, pip) }.getOrNull()
        decisions[key] = cover to now
        return cover
    }

    private fun show(app: AppWindow, cover: Cover) {
        val existing = shown[app.window.id]
        if (existing != null && existing.cover == cover) {
            // Same block: follow the window if it was moved or resized.
            val p = existing.params
            if (!p.matches(app.bounds)) {
                p.x = app.bounds.left; p.y = app.bounds.top
                p.width = app.bounds.width(); p.height = app.bounds.height()
                runCatching { windowManager.updateViewLayout(existing.view, p) }
            }
            return
        }
        if (existing != null) remove(app.window.id)
        val view = views.buildView(cover, app.bounds)
        val params = views.paramsFor(app.bounds)
        runCatching { windowManager.addView(view, params) }
            .onFailure { Diag.warn("enforce", "cover failed in ${app.mode.diag}", it); return }
        shown[app.window.id] = Shown(view, params, cover, app.mode)
        // The app itself is not named: which apps a child uses is end-to-end encrypted.
        Diag.info("enforce", "blocked in ${app.mode.diag} reason=${cover.reason}")
        onCovered(cover)
    }

    private fun WindowManager.LayoutParams.matches(bounds: Rect): Boolean =
        x == bounds.left && y == bounds.top && width == bounds.width() && height == bounds.height()

    private fun remove(windowId: Int) {
        val s = shown.remove(windowId) ?: return
        runCatching { windowManager.removeView(s.view) }
    }

    private fun removeAll() = shown.keys.toList().forEach(::remove)

    /**
     * Tries to close the window a few times (controls may appear late). When no close
     * control turns up, presses Home once: that leaves split screen and puts pop-ups
     * away, so the child isn't left staring at the cover. If the window is still on
     * screen after that, the cover stays.
     */
    private fun maybeClose(app: AppWindow, all: List<AccessibilityWindowInfo>) {
        val s = shown[app.window.id] ?: return
        val now = SystemClock.uptimeMillis()
        if (s.homeAt > 0L) {
            if (!s.homeChecked && now - s.homeAt >= HOME_SETTLE_MS) {
                s.homeChecked = true
                Diag.info("enforce", "${app.mode.diag} still on screen after Home, keeping cover")
            }
            return
        }
        if (now - s.lastCloseAt < CLOSE_RETRY_MS) return
        if (s.closeAttempts < MAX_CLOSE_ATTEMPTS) {
            s.closeAttempts++
            s.lastCloseAt = now
            val clicked = runCatching { closeControls.close(app.window, captionArea(app.bounds), all) }.getOrNull()
            if (clicked != null) Diag.info("enforce", "${app.mode.diag} closed via $clicked")
            return
        }
        // Out of close attempts. PiP has its own Dismiss and a pinned app can't go
        // Home, so those keep the cover.
        if (app.mode == Mode.PIP || app.mode == Mode.PINNED) {
            if (s.closeAttempts == MAX_CLOSE_ATTEMPTS) {
                s.closeAttempts++
                Diag.info("enforce", "${app.mode.diag} close button not found, keeping cover")
            }
            return
        }
        s.homeAt = now
        val ids = runCatching { closeControls.systemIdsNear(captionArea(app.bounds), all) }.getOrDefault("")
        val went = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        Diag.info("enforce", "${app.mode.diag} close button not found, pressed Home=$went near=[$ids]")
    }

    /** The window's bounds grown by the caption slop, where its close controls may sit. */
    private fun captionArea(bounds: Rect): Rect {
        val slop = views.dp(CAPTION_SLOP_DP)
        return Rect(bounds).apply { inset(-slop, -slop) }
    }

    private fun packageOf(w: AccessibilityWindowInfo): String? {
        val root = w.root ?: return null
        return try {
            root.packageName?.toString()
        } finally {
            root.releaseCompat()
        }
    }

    @Suppress("DEPRECATION")
    private fun displaySize(): Point = Point().also { p ->
        runCatching {
            service.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)?.getRealSize(p)
        }
    }

    private companion object {
        const val DECISION_TTL_MS = 3_000L
        const val MAX_CLOSE_ATTEMPTS = 2
        /** How far around a window its system caption / close controls may sit. */
        const val CAPTION_SLOP_DP = 48
        const val CLOSE_RETRY_MS = 4_000L
        /** After pressing Home, how long before a window still showing is logged. */
        const val HOME_SETTLE_MS = 3_000L
    }
}
