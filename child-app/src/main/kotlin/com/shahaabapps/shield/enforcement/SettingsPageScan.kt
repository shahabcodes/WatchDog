package com.shahaabapps.shield.enforcement

import android.view.accessibility.AccessibilityNodeInfo

/** What [scanSettingsPage] read off one Settings window. */
internal class PageScan(
    val text: String,
    val exactLabel: Boolean,
    val hasSwitch: Boolean,
    val nodes: Int,
    /** Position of the first text reading exactly the label among the page's texts, or -1. */
    val labelIndex: Int,
    /** The page's first few texts (trimmed, lower case): its title is among them. */
    val firstTexts: List<String>,
)

private const val MAX_NODES = 400

/**
 * Visible text of a window (bounded), whether a node reads exactly [label], and
 * whether the page has a switch / checkbox. Releases every node but [root].
 */
internal fun scanSettingsPage(root: AccessibilityNodeInfo, label: String): PageScan {
    val sb = StringBuilder()
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var visited = 0
    var exact = false
    var switch = false
    var texts = 0
    var labelIndex = -1
    val firstTexts = ArrayList<String>(SettingsPages.TITLE_TEXTS)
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
                    if (texts < SettingsPages.TITLE_TEXTS) firstTexts += it.toString().trim().lowercase()
                    texts++
                }
            }
            node.contentDescription?.let { sb.append(it).append('\n') }
            if (!switch && (node.isCheckable || node.className?.toString()?.contains("Switch", ignoreCase = true) == true)) {
                switch = true
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        if (node !== root) node.releaseCompat()
    }
    return PageScan(sb.toString(), exact, switch, visited, labelIndex, firstTexts)
}
