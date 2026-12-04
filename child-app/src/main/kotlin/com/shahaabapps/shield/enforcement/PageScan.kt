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
    val reader = PageReader(label)
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var visited = 0
    while (queue.isNotEmpty()) {
        val node = queue.removeFirst()
        if (visited < MAX_NODES) {
            visited++
            reader.read(node)
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        if (node !== root) node.releaseCompat()
    }
    return reader.result(visited)
}

/** Collects what [scanSettingsPage] reads, one node at a time, in page order. */
private class PageReader(private val label: String) {
    private val sb = StringBuilder()
    private var exact = false
    private var switch = false
    private var texts = 0
    private var labelIndex = -1
    private val firstTexts = ArrayList<String>(SettingsPages.TITLE_TEXTS)

    fun read(node: AccessibilityNodeInfo) {
        node.text?.let(::readText)
        node.contentDescription?.let { sb.append(it).append('\n') }
        if (!switch && (node.isCheckable || node.className?.toString()?.contains("Switch", ignoreCase = true) == true)) {
            switch = true
        }
    }

    private fun readText(text: CharSequence) {
        sb.append(text).append('\n')
        if (label.isNotBlank() && text.toString().trim().equals(label, ignoreCase = true)) {
            if (!exact) labelIndex = texts
            exact = true
        }
        if (text.isNotBlank()) {
            if (texts < SettingsPages.TITLE_TEXTS) firstTexts += text.toString().trim().lowercase()
            texts++
        }
    }

    fun result(nodes: Int) = PageScan(sb.toString(), exact, switch, nodes, labelIndex, firstTexts)
}
