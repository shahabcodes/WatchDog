package com.shahaabapps.shield.enforcement

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Finds and presses the system-drawn close control of a pop-up / PiP window
 * (never the app's own buttons), and lists the system view ids around a window
 * for diagnostics. Main thread only.
 */
internal class CloseControls {

    /**
     * PiP: SystemUI's PiP controls put "Dismiss" on the window's root. Pop-up:
     * the caption's close button, either drawn in the app's window (an android /
     * Samsung view id) or in a SystemUI / Samsung window over the same area.
     * [area] is the window's bounds grown by the caption slop. Returns what was
     * clicked (class / view id), or null.
     */
    fun close(window: AccessibilityWindowInfo, area: Rect, all: List<AccessibilityWindowInfo>): String? =
        closeInOwnWindow(window, area)
            ?: all.asSequence()
                .filter { it.id != window.id && overlapsArea(it, area) }
                .firstNotNullOfOrNull { w -> w.root?.let { root -> closeInOtherWindow(root, area) } }

    /** PiP "Dismiss" on the window's root, else the caption's close button drawn in the window. */
    private fun closeInOwnWindow(window: AccessibilityWindowInfo, area: Rect): String? {
        val root = window.root ?: return null
        try {
            if (root.actionList.any { it.id == AccessibilityNodeInfo.ACTION_DISMISS } &&
                root.performAction(AccessibilityNodeInfo.ACTION_DISMISS)
            ) {
                return "dismiss ${describe(root)}"
            }
            return findAndClick(root, area, inAppWindow = true)
        } finally {
            root.releaseCompat()
        }
    }

    /** A close control in a SystemUI / Samsung window drawn over the pop-up; releases [root]. */
    private fun closeInOtherWindow(root: AccessibilityNodeInfo, area: Rect): String? = try {
        findAndClick(root, area, inAppWindow = false)
    } finally {
        root.releaseCompat()
    }

    /**
     * System-drawn view ids around the window (never the app's own), to learn the
     * caption / close controls of phones we can't close yet. [area] as for [close].
     */
    fun systemIdsNear(area: Rect, all: List<AccessibilityWindowInfo>): String {
        val ids = LinkedHashSet<String>()
        all.asSequence()
            .filter { overlapsArea(it, area) }
            .forEach { w -> w.root?.let { root -> collectSystemIds(root, area, ids) } }
        return ids.joinToString(",")
    }

    /** Bounded BFS adding the system view ids inside [area] to [ids]; releases every node. */
    private fun collectSystemIds(root: AccessibilityNodeInfo, area: Rect, ids: MutableSet<String>) {
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var visited = 0
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (visited < MAX_NODES && ids.size < MAX_LOGGED_IDS) {
                visited++
                val id = node.viewIdResourceName.orEmpty()
                if (isSystemId(id) && Rect.intersects(Rect().also(node::getBoundsInScreen), area)) {
                    ids += id.substringAfter(":id/")
                }
                addChildren(node, queue)
            }
            node.releaseCompat()
        }
    }

    private fun addChildren(node: AccessibilityNodeInfo, queue: ArrayDeque<AccessibilityNodeInfo>) {
        for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
    }

    /** A window other than the keyboard or an accessibility overlay that overlaps [area]. */
    private fun overlapsArea(w: AccessibilityWindowInfo, area: Rect): Boolean =
        w.type != AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
            w.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY &&
            Rect.intersects(Rect().also(w::getBoundsInScreen), area)

    /** Bounded BFS for a close control; every node but [root] is released here. */
    private fun findAndClick(root: AccessibilityNodeInfo, area: Rect, inAppWindow: Boolean): String? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var result: String? = null
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (result == null && visited < MAX_NODES) {
                visited++
                if (isCloseControl(node, area, inAppWindow)) result = click(node)
                if (result == null) addChildren(node, queue)
            }
            if (node !== root) node.releaseCompat()
        }
        return result
    }

    private fun isCloseControl(node: AccessibilityNodeInfo, area: Rect, inAppWindow: Boolean): Boolean {
        if (!node.isVisibleToUser) return false
        val id = node.viewIdResourceName.orEmpty()
        val label = (node.contentDescription ?: node.text)?.toString()
        if (!looksLikeClose(label, id)) return false
        if (!isSystemOwned(id, inAppWindow) { node.packageName?.toString() }) return false
        val b = Rect().also(node::getBoundsInScreen)
        return Rect.intersects(b, area)
    }

    /** Clicks [node], or its nearest clickable ancestor (icons are often inside the button). */
    private fun click(node: AccessibilityNodeInfo): String? {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return describe(node)
        var parent = node.parent
        repeat(MAX_CLICK_ANCESTORS) {
            val p = parent ?: return null
            if (p.isClickable && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return describe(p).also { p.releaseCompat() }
            }
            parent = p.parent
            p.releaseCompat()
        }
        parent?.releaseCompat()
        return null
    }

    private fun describe(node: AccessibilityNodeInfo): String =
        "${node.className?.toString().orEmpty().substringAfterLast('.')}/${node.viewIdResourceName ?: "-"}"

    companion object {
        private const val MAX_LOGGED_IDS = 12
        private const val MAX_NODES = 300

        /** How far up from a close icon to look for its clickable button. */
        private const val MAX_CLICK_ANCESTORS = 3

        private val CLOSE_LABELS = setOf("close", "close app", "close window", "dismiss")
        /** View ids of system-drawn captions / controls (AOSP decor caption, SystemUI, Samsung). */
        private val SYSTEM_ID_PREFIXES = listOf(
            "android:id/", "com.android.internal:id/", "com.android.systemui:id/", "com.samsung.android.",
        )

        /** Whether a node labelled [label] (content description, else text) with view [id] reads as "close". */
        fun looksLikeClose(label: String?, id: String): Boolean =
            label?.trim()?.lowercase().orEmpty() in CLOSE_LABELS ||
                id.substringAfter(":id/").contains("close", ignoreCase = true)

        fun isSystemId(id: String): Boolean = SYSTEM_ID_PREFIXES.any { id.startsWith(it) }

        /**
         * Inside the app's own window only the system-drawn caption counts, never
         * the app's own "Close" buttons (those could do anything). Elsewhere a node
         * of a system package counts too; [pkg] is read only then.
         */
        fun isSystemOwned(id: String, inAppWindow: Boolean, pkg: () -> String?): Boolean =
            isSystemId(id) || (!inAppWindow && isSystemPackage(pkg()))

        fun isSystemPackage(pkg: String?): Boolean = pkg != null && (
            pkg == "android" || pkg == "com.android.systemui" || pkg.startsWith("com.samsung.android.")
            )
    }
}

@Suppress("DEPRECATION")
internal fun AccessibilityNodeInfo.releaseCompat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) runCatching { recycle() }
}

@Suppress("DEPRECATION")
internal fun AccessibilityWindowInfo.releaseCompat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) runCatching { recycle() }
}
