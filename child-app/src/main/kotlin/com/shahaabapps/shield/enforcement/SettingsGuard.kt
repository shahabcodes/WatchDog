package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.shahaabapps.core.common.Diag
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
        val instant = instantPage(packageName, className, eventText)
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
        val secs = (SystemClock.uptimeMillis() - visitStartAt) / 1000.0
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
            for (w in windows) {
                if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val root = w.root ?: continue
                val pkg = root.packageName?.toString()
                // A Settings window titled "Shield" (one of Shield's own pages) or
                // "Accessibility" / "Installed apps" (the locked section).
                val title = w.title?.toString()?.trim()?.lowercase()
                if (pkg != null && ProtectionLocalStore.isSettingsPackage(pkg) && title != null &&
                    ((label.isNotBlank() && title == label.lowercase()) || title in sectionTitles)
                ) {
                    root.release()
                    return Found(true, "${pkg.substringAfterLast('.')}/title")
                }
                roots.add(root)
            }
            for (root in roots) {
                val pkg = root.packageName?.toString() ?: continue
                if (!ProtectionLocalStore.isSettingsPackage(pkg)) continue
                settingsShowing = true
                val cls = root.className?.toString()
                val page = "${pkg.substringAfterLast('.')}/${cls.orEmpty().substringAfterLast('.')}"
                if (visitPages.size < MAX_VISIT_PAGES) visitPages += page
                val scan = scan(root, label)
                val text = scan.text
                // Turning device admin ON for Shield is the step uninstall protection
                // asks for: let it through while Shield isn't an admin yet (once it
                // is, this page offers deactivation and stays locked).
                if ((text.contains("activate device admin app", ignoreCase = true) ||
                        text.contains("activate this device admin app", ignoreCase = true)) &&
                    !text.contains("deactivate", ignoreCase = true) &&
                    !DeviceAdmin.isActive(service)
                ) {
                    continue
                }
                // The grant page for a permission the parent requested (opened by
                // Shield moments ago) may stay open until it's granted.
                if (GrantPass.allows(service, text)) continue
                val named = label.isNotBlank() && text.contains(label, ignoreCase = true)
                val protected = ProtectionLocalStore.isProtectedSettingsScreen(cls, text, label) ||
                    // The whole Accessibility section is locked: Samsung's accessibility
                    // app, any page titled "Accessibility" / "Installed apps", or an
                    // Accessibility page class.
                    ProtectionLocalStore.isAccessibilityPackage(pkg) ||
                    scan.firstTexts.any { it in sectionTitles } ||
                    (cls != null && cls.contains("Accessibility", ignoreCase = true)) ||
                    // Shield's own switch page: its title is just "Shield", then the
                    // switch and Shield's description, none of the words above.
                    (descriptionHint.isNotBlank() && text.contains(descriptionHint, ignoreCase = true)) ||
                    // A row titled exactly "Shield" with a switch on the page (its
                    // accessibility, notification or permission switch).
                    (scan.exactLabel && scan.hasSwitch) ||
                    // A page titled "Shield" (its name among the first few texts, or
                    // on a small page): Shield's switch page while it is still loading,
                    // before its switch and description appear.
                    (scan.labelIndex in 0 until TITLE_TEXTS) ||
                    (scan.exactLabel && scan.nodes <= SMALL_PAGE_NODES)
                if (protected) return Found(true, page)
                // Shield's name on a page left open: log it once per visit, so a
                // missed switch page can be traced (no page text is logged).
                if (named && uncoveredLogged.add(page)) {
                    Diag.info(
                        "guard",
                        "settings page shows Shield but not covered ($page) exactRow=${scan.exactLabel} " +
                            "switch=${scan.hasSwitch} labelAt=${scan.labelIndex} nodes=${scan.nodes}",
                    )
                }
            }
            return Found(settingsShowing, null)
        } finally {
            roots.forEach { it.release() }
            windows.forEach { it.release() }
        }
    }

    private fun showCover(via: String, page: String) {
        val now = SystemClock.uptimeMillis()
        if (cover == null) {
            val view = buildView()
            runCatching { windowManager.addView(view, params()) }
                .onFailure { Diag.warn("guard", "settings cover failed ($page)", it) }
                .onSuccess {
                    cover = view
                    coveredAt = now
                }
            attempts++
            Diag.info("guard", "settings page covered #$attempts ($page) via=$via")
        }
        // Home takes the page away; repeat it while the page is still on screen.
        if (now - lastHomeAt >= HOME_REPEAT_MS) {
            lastHomeAt = now
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
    }

    private fun removeCover(why: String) {
        val view = cover ?: return
        cover = null
        runCatching { windowManager.removeView(view) }
        val secs = (SystemClock.uptimeMillis() - coveredAt) / 1000.0
        Diag.info("guard", "settings cover #$attempts removed after ${"%.1f".format(secs)}s ($why)")
    }

    /** Content-change events only while Settings is open: they're frequent everywhere else. */
    private fun setContentEvents(on: Boolean) {
        if (on == contentEvents) return
        contentSwitch.want("settings", on)
        contentEvents = on
    }

    private class PageScan(
        val text: String,
        val exactLabel: Boolean,
        val hasSwitch: Boolean,
        val nodes: Int,
        /** Position of the first text reading exactly the label among the page's texts, or -1. */
        val labelIndex: Int,
        /** The page's first few texts (trimmed, lower case): its title is among them. */
        val firstTexts: List<String>,
    )

    /**
     * Visible text of a window (bounded), whether a node reads exactly [label], and
     * whether the page has a switch / checkbox.
     */
    private fun scan(root: AccessibilityNodeInfo, label: String): PageScan {
        val sb = StringBuilder()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var exact = false
        var switch = false
        var texts = 0
        var labelIndex = -1
        val firstTexts = ArrayList<String>(TITLE_TEXTS)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (visited < MAX_NODES) {
                visited++
                node.text?.let {
                    sb.append(it).append('\n')
                    if (label.isNotBlank() && it.toString().trim().equals(label, ignoreCase = true)) {
                        if (!exact) labelIndex = texts
                        exact = true
                    }
                    if (it.isNotBlank()) {
                        if (texts < TITLE_TEXTS) firstTexts += it.toString().trim().lowercase()
                        texts++
                    }
                }
                node.contentDescription?.let { sb.append(it).append('\n') }
                if (!switch && (node.isCheckable || node.className?.toString()?.contains("Switch", ignoreCase = true) == true)) {
                    switch = true
                }
                for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
            }
            if (node !== root) node.release()
        }
        return PageScan(sb.toString(), exact, switch, visited, labelIndex, firstTexts)
    }

    /**
     * Page titles of the locked Accessibility section, lower case: English, plus the
     * phone's own wording read from the Settings app (so other languages match).
     */
    private val sectionTitles: Set<String> by lazy {
        val titles = HashSet(SECTION_TITLES_EN)
        runCatching {
            val res = service.packageManager.getResourcesForApplication(SETTINGS_PACKAGE)
            for (name in SETTINGS_TITLE_RES) {
                @Suppress("DiscouragedApi")
                val id = res.getIdentifier(name, "string", SETTINGS_PACKAGE)
                if (id == 0) continue
                runCatching { res.getString(id).trim().lowercase() }.getOrNull()
                    ?.takeIf { it.isNotBlank() && it.length <= 40 }
                    ?.let(titles::add)
            }
        }
        titles
    }

    /** A page the window event alone shows is in the locked section, or Shield's own. */
    private fun instantPage(pkg: String, className: String?, eventText: String?): String? {
        val short = pkg.substringAfterLast('.')
        if (ProtectionLocalStore.isAccessibilityPackage(pkg)) return "$short/app"
        if (className != null && className.contains("Accessibility", ignoreCase = true)) {
            return "$short/${className.substringAfterLast('.')}"
        }
        val text = eventText?.trim()?.lowercase() ?: return null
        val label = ownLabel().lowercase()
        if ((label.isNotBlank() && text == label) || text in sectionTitles) return "$short/eventTitle"
        return null
    }

    /** The start of Shield's accessibility description, shown on its switch page. */
    private val descriptionHint: String by lazy {
        runCatching { service.getString(R.string.accessibility_description) }
            .getOrDefault("").take(DESCRIPTION_HINT_CHARS)
    }

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Not focusable (keys and system gestures still work); touches on it are
        // swallowed, so nothing on the page underneath can be tapped.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    /** Same look as the block page. */
    private fun buildView(): View {
        val navy = 0xFF00133F.toInt()
        val gold = 0xFFF5B83D.toInt()
        val label = ownLabel().ifBlank { "Shield" }
        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(navy)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            isClickable = true
        }
        root.addView(
            TextView(service).apply {
                text = "$label settings are locked"
                setTextColor(0xFFFFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            },
        )
        root.addView(
            TextView(service).apply {
                text = "Ask a parent to unlock them."
                setTextColor(0xFFC7D3F0.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            },
        )
        root.addView(
            TextView(service).apply {
                text = "Go to Home screen"
                setTextColor(navy)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(12), dp(20), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(gold)
                }
                setOnClickListener { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(20) },
        )
        return root
    }

    private fun dp(v: Int): Int = (v * service.resources.displayMetrics.density).toInt()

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
        private const val MAX_NODES = 400
        /** A page whose first texts include exactly "Shield" is titled with it. */
        private const val TITLE_TEXTS = 3
        /** Shield's switch page while loading had 12 nodes; lists of apps have far more. */
        private const val SMALL_PAGE_NODES = 30
        private const val HOLD_MS = 1_500L
        private const val SETTINGS_PACKAGE = "com.android.settings"
        private val SECTION_TITLES_EN = setOf(
            "accessibility", "installed apps", "installed services", "downloaded apps",
            "downloaded services", "accessibility shortcuts",
        )
        /** Settings' own string names for those titles (AOSP and Samsung). */
        private val SETTINGS_TITLE_RES = listOf(
            "accessibility_settings", "accessibility_settings_title", "accessibility_title",
            "accessibility_installed_service_title", "accessibility_services_title",
            "accessibility_installed_apps", "accessibility_downloaded_services",
        )

        @Suppress("DEPRECATION")
        private fun AccessibilityNodeInfo.release() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) runCatching { recycle() }
        }

        @Suppress("DEPRECATION")
        private fun AccessibilityWindowInfo.release() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) runCatching { recycle() }
        }
    }
}
