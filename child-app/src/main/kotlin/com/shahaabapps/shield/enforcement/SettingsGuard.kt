package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.shahaabapps.core.common.Diag
import com.shahaabapps.shield.MILLIS_PER_SECOND
import com.shahaabapps.shield.R

/**
 * While the parent's "Lock Shield's settings" is on (and no PIN unlock window is
 * open), keeps the child off the Settings pages that switch Shield off without
 * uninstalling it: its accessibility toggle and "Stop Shield?" confirm, Usage
 * Access, and its App info page.
 *
 * Pressing Home alone wasn't enough: the page stays open behind, comes straight
 * back from Recents, and was only re-checked when a new page opened or every 20 s,
 * so the switch could be flipped in between. Now, while Settings is on screen:
 * - Shield also listens for on-screen changes there (only then, for battery), and
 *   re-checks every [FAST_CHECK_MS], so the page is caught as Shield's name appears;
 * - a found page is covered at once with a full-screen overlay that takes every
 *   tap, then Home is pressed. The cover stays until the page is gone.
 * Main thread only.
 */
internal class SettingsGuard(
    private val service: AccessibilityService,
    private val contentSwitch: ContentEvents,
    private val ownLabel: () -> String,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val windowManager = service.getSystemService(WindowManager::class.java)

    private var cover: View? = null
    private var coveredAt = 0L
    private var lastHomeAt = 0L
    /** Numbers each covered attempt, so repeated log lines aren't dropped as repeats. */
    private var attempts = 0
    private var lastCheckAt = 0L
    private var contentEvents = false
    private var fastLoop = false
    /** A cover put up from the event alone stays this long even if the page can't be read yet. */
    private var holdUntil = 0L

    /** One stretch of Settings on screen, logged when it ends (what was seen, what caught it). */
    private var visit = 0
    private var inVisit = false
    private var visitStartAt = 0L
    private var visitContentEvents = 0
    private var visitCovered = false
    private val visitPages = LinkedHashSet<String>()
    private val uncoveredLogged = HashSet<String>()

    /** Right after a page opens its text is often still loading: look again shortly. */
    private val settleCheck = Runnable { check("settle") }

    /** A change that came in during the throttle gap is looked at as soon as the gap ends. */
    private val trailingContentCheck = Runnable { check("content") }

    private val fastRunnable = object : Runnable {
        override fun run() {
            val settingsShowing = check("loop")
            if (settingsShowing || cover != null) {
                handler.postDelayed(this, FAST_CHECK_MS)
            } else {
                fastLoop = false
                setContentEvents(false)
            }
        }
    }

    /**
     * A window opened or changed (any app). [className] and [eventText] (often the
     * page title) come with the event, so an Accessibility page can be covered
     * before its contents can be read, which on Samsung takes a few seconds.
     */
    fun onWindowState(packageName: String, className: String? = null, eventText: String? = null) {
        if (!ProtectionLocalStore.isSettingsPackage(packageName)) {
            // Left Settings (Home, another app): drop the cover once no page shows.
            if (cover != null || fastLoop) check("left")
            return
        }
        if (!active()) return
        setContentEvents(true)
        startFastLoop()
        val instant = SettingsPages.instantPage(packageName, className, eventText, ownLabel(), sectionTitles)
        if (instant != null) {
            holdUntil = SystemClock.uptimeMillis() + HOLD_MS
            showCover("event", instant)
        }
        check("open")
        handler.removeCallbacks(settleCheck)
        for (delay in SETTLE_CHECKS_MS) handler.postDelayed(settleCheck, delay)
    }

    /** Something on screen changed (only delivered while Settings is open). */
    fun onContentChanged(packageName: String) {
        if (!ProtectionLocalStore.isSettingsPackage(packageName)) return
        visitContentEvents++
        val now = SystemClock.uptimeMillis()
        val wait = CONTENT_CHECK_MIN_MS - (now - lastCheckAt)
        handler.removeCallbacks(trailingContentCheck)
        if (wait > 0) {
            handler.postDelayed(trailingContentCheck, wait)
            return
        }
        check("content")
    }

    /** The slow 20-second re-check, for anything the events missed. */
    fun recheck() {
        if (check("recheck")) startFastLoop()
    }

    /** Service going away. */
    fun clear() {
        handler.removeCallbacksAndMessages(null)
        fastLoop = false
        removeCover("service stopped")
        endVisit()
        setContentEvents(false)
    }

    private fun active(): Boolean =
        ProtectionLocalStore.isLockSettings(service) && !ProtectionLocalStore.isUnlocked(service)

    private fun startFastLoop() {
        if (fastLoop) return
        fastLoop = true
        handler.postDelayed(fastRunnable, FAST_CHECK_MS)
    }

    /**
     * Covers a protected page if one shows, removes the cover if none does.
     * Returns whether any Settings window is on screen (keeps the fast loop going).
     */
    private fun check(via: String): Boolean {
        lastCheckAt = SystemClock.uptimeMillis()
        if (!active()) {
            removeCover("unlocked")
            endVisit()
            return false
        }
        val found = runCatching { findProtectedPage() }.getOrNull() ?: Found(false, null)
        if (found.settingsShowing && !inVisit) {
            inVisit = true
            visit++
            visitStartAt = lastCheckAt
            visitContentEvents = 0
            visitCovered = false
            visitPages.clear()
            uncoveredLogged.clear()
        }
        if (found.page != null) {
            visitCovered = true
            showCover(via, found.page)
        } else if (!found.settingsShowing || lastCheckAt >= holdUntil) {
            removeCover("page gone")
        }
        if (!found.settingsShowing) endVisit()
        return found.settingsShowing
    }

    /**
     * Logs what a Settings visit showed (packages and page classes, never page text),
     * how many on-screen-change events came in, and whether a page was covered, so a
     * missed page can be traced.
     */
    private fun endVisit() {
        if (!inVisit) return
        inVisit = false
        val secs = secondsSince(visitStartAt)
        Diag.info(
            "guard",
            "settings visit #$visit ${"%.1f".format(secs)}s covered=$visitCovered " +
                "contentEvents=$visitContentEvents pages=[${visitPages.joinToString(",")}]",
        )
    }

    private class Found(val settingsShowing: Boolean, val page: String?)

    /**
     * Looks at every app window (full screen, split, pop-up) and the active window
     * (the "Stop Shield?" dialog) for a Settings page of Shield's. [Found.page] is
     * the page's class, for the log.
     */
    private fun findProtectedPage(): Found {
        val label = ownLabel()
        var settingsShowing = false
        val roots = ArrayList<AccessibilityNodeInfo>()
        runCatching { service.rootInActiveWindow }.getOrNull()?.let(roots::add)
        val windows = runCatching { service.windows }.getOrNull().orEmpty()
        try {
            lockedWindowTitle(windows, label, roots)?.let { return it }
            for (root in roots) {
                val pkg = root.packageName?.toString()
                if (pkg == null || !ProtectionLocalStore.isSettingsPackage(pkg)) continue
                settingsShowing = true
                protectedPageIn(root, pkg, label)?.let { page -> return Found(true, page) }
            }
            return Found(settingsShowing, null)
        } finally {
            roots.forEach { it.releaseCompat() }
            windows.forEach { it.releaseCompat() }
        }
    }

    /**
     * A Settings window titled "Shield" (one of Shield's own pages) or
     * "Accessibility" / "Installed apps" (the locked section), found from the app
     * windows' titles alone. The other app windows' roots are added to [roots].
     */
    private fun lockedWindowTitle(
        windows: List<AccessibilityWindowInfo>,
        label: String,
        roots: MutableList<AccessibilityNodeInfo>,
    ): Found? {
        for (w in windows) {
            val root = w.takeIf { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }?.root ?: continue
            val pkg = root.packageName?.toString()
            if (pkg != null && SettingsPages.isLockedWindowTitle(pkg, w.title?.toString(), label, sectionTitles)) {
                root.releaseCompat()
                return Found(true, "${pkg.substringAfterLast('.')}/title")
            }
            roots.add(root)
        }
        return null
    }

    /** The page's class (for the log) when the Settings page under [root] must be covered, else null. */
    private fun protectedPageIn(root: AccessibilityNodeInfo, pkg: String, label: String): String? {
        val cls = root.className?.toString()
        val page = SettingsPages.pageName(pkg, cls)
        if (visitPages.size < MAX_VISIT_PAGES) visitPages += page
        val scan = scanSettingsPage(root, label)
        val text = scan.text
        // Turning device admin ON for Shield is the step uninstall protection
        // asks for: let it through while Shield isn't an admin yet (once it
        // is, this page offers deactivation and stays locked).
        if (SettingsPages.isAdminActivation(text) && !DeviceAdmin.isActive(service)) return null
        // The grant page for a permission the parent requested (opened by
        // Shield moments ago) may stay open until it's granted.
        if (GrantPass.allows(service, text)) return null
        if (SettingsPages.isProtected(pkg, cls, scan, label, sectionTitles, descriptionHint)) return page
        // Shield's name on a page left open: log it once per visit, so a
        // missed switch page can be traced (no page text is logged).
        val named = label.isNotBlank() && text.contains(label, ignoreCase = true)
        if (named && uncoveredLogged.add(page)) {
            Diag.info(
                "guard",
                "settings page shows Okiddo Kids but not covered ($page) exactRow=${scan.exactLabel} " +
                    "switch=${scan.hasSwitch} labelAt=${scan.labelIndex} nodes=${scan.nodes}",
            )
        }
        return null
    }

    private fun showCover(via: String, page: String) {
        val now = SystemClock.uptimeMillis()
        val newCover = cover == null
        if (newCover) {
            val view = SettingsCover.buildView(service, ownLabel())
            runCatching { windowManager.addView(view, SettingsCover.params()) }
                .onFailure { Diag.warn("guard", "settings cover failed ($page)", it) }
                .onSuccess {
                    cover = view
                    coveredAt = now
                }
            attempts++
            Diag.info("guard", "settings page covered #$attempts ($page) via=$via")
        }
        // Home takes the page away; repeat it while the page is still on screen. A new
        // cover is a new visit: press at once, even if the last visit's Home was just now.
        if (newCover || now - lastHomeAt >= HOME_REPEAT_MS) {
            lastHomeAt = now
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
    }

    private fun removeCover(why: String) {
        val view = cover ?: return
        cover = null
        runCatching { windowManager.removeView(view) }
        val secs = secondsSince(coveredAt)
        Diag.info("guard", "settings cover #$attempts removed after ${"%.1f".format(secs)}s ($why)")
    }

    private fun secondsSince(uptimeMillis: Long): Double =
        (SystemClock.uptimeMillis() - uptimeMillis) / MILLIS_PER_SECOND.toDouble()

    /** Content-change events only while Settings is open: they're frequent everywhere else. */
    private fun setContentEvents(on: Boolean) {
        if (on == contentEvents) return
        contentSwitch.want("settings", on)
        contentEvents = on
    }

    /**
     * Page titles of the locked Accessibility section, lower case: English, plus the
     * phone's own wording read from the Settings app (so other languages match).
     */
    private val sectionTitles: Set<String> by lazy {
        val titles = HashSet(SettingsPages.SECTION_TITLES_EN)
        runCatching {
            val res = service.packageManager.getResourcesForApplication(SettingsPages.SETTINGS_PACKAGE)
            for (name in SettingsPages.SETTINGS_TITLE_RES) {
                @Suppress("DiscouragedApi")
                val id = res.getIdentifier(name, "string", SettingsPages.SETTINGS_PACKAGE)
                if (id == 0) continue
                runCatching { res.getString(id).trim().lowercase() }.getOrNull()
                    ?.takeIf { it.isNotBlank() && it.length <= 40 }
                    ?.let(titles::add)
            }
        }
        titles
    }

    /** The start of Shield's accessibility description, shown on its switch page. */
    private val descriptionHint: String by lazy {
        runCatching { service.getString(R.string.accessibility_description) }
            .getOrDefault("").take(DESCRIPTION_HINT_CHARS)
    }

    companion object {
        /** Re-check interval while Settings is on screen or the cover is up. */
        private const val FAST_CHECK_MS = 250L
        /** Extra looks after a page opens, while its content loads. */
        private val SETTLE_CHECKS_MS = longArrayOf(60L, 150L, 300L)
        private const val MAX_VISIT_PAGES = 6
        private const val DESCRIPTION_HINT_CHARS = 40
        /** On-screen changes come in bursts: check at most this often. */
        private const val CONTENT_CHECK_MIN_MS = 150L
        /** Press Home again this often while the page is still showing. */
        private const val HOME_REPEAT_MS = 2_000L
        private const val HOLD_MS = 1_500L
    }
}
