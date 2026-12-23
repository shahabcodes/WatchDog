package com.shahaabapps.shield.install

import android.view.accessibility.AccessibilityNodeInfo
import com.shahaabapps.shield.enforcement.ProtectionLocalStore

/**
 * Reads Android's install screen, so the install guard can stop an update to a
 * blocked app wherever its APK came from (Downloads, a file manager folder,
 * a chat app, Bluetooth).
 *
 * An app that is already installed shows on the install screen by its name, so
 * a node whose text is exactly a blocked app's name marks an update to it.
 */
object InstallScreen {

    /** Android's (or the phone maker's) package installer. */
    fun isInstaller(packageName: String): Boolean =
        packageName in ProtectionLocalStore.INSTALLER_PACKAGES ||
            packageName.contains("packageinstaller", ignoreCase = true)

    /** Whether the window in front, by its app, is the install screen (so its texts describe the install). */
    fun isInstallerWindow(windowPackage: String?): Boolean = windowPackage != null && isInstaller(windowPackage)

    /**
     * The blocked app this install screen is updating, or null.
     *
     * @param texts the screen's texts.
     * @param blocked installed apps the guard blocks: name to package.
     * @param source the app that opened the installer (its name can show in the
     *   "unknown source" prompt, which isn't an update to it).
     */
    fun updateTarget(
        texts: List<String>,
        className: String?,
        blocked: Map<String, String>,
        source: String?,
    ): String? {
        // The same screens uninstall apps; never stop an uninstall.
        if (className?.contains("Uninstall", ignoreCase = true) == true) return null
        if (texts.any { it.contains("uninstall", ignoreCase = true) }) return null
        val byName = blocked.mapKeys { it.key.trim().lowercase() }
        return texts.asSequence()
            .mapNotNull { byName[it.trim().lowercase()] }
            .firstOrNull { it != source }
    }

    /** The texts on [root]'s window (breadth-first, bounded). */
    fun texts(root: AccessibilityNodeInfo?, limit: Int = 80): List<String> {
        root ?: return emptyList()
        val out = ArrayList<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var seen = 0
        while (queue.isNotEmpty() && seen < limit) {
            val node = queue.removeFirst()
            seen++
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(out::add)
            for (i in 0 until node.childCount) runCatching { node.getChild(i) }.getOrNull()?.let(queue::add)
        }
        return out
    }
}
