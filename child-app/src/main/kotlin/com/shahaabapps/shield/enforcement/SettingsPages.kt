package com.shahaabapps.shield.enforcement

/**
 * The pure side of [SettingsGuard]: given what was read off a Settings window
 * (package, page class, title, scanned text), decides whether it is a page the
 * child is kept off. No Android calls, so every rule can be tested on the JVM.
 */
internal object SettingsPages {
    /** A page whose first texts include exactly "Shield" is titled with it. */
    const val TITLE_TEXTS = 3

    /** Shield's switch page while loading had 12 nodes; lists of apps have far more. */
    const val SMALL_PAGE_NODES = 30

    const val SETTINGS_PACKAGE = "com.android.settings"

    /** Page titles of the locked Accessibility section, lower case, in English. */
    val SECTION_TITLES_EN = setOf(
        "accessibility", "installed apps", "installed services", "downloaded apps",
        "downloaded services", "accessibility shortcuts",
    )

    /** Settings' own string names for those titles (AOSP and Samsung). */
    val SETTINGS_TITLE_RES = listOf(
        "accessibility_settings", "accessibility_settings_title", "accessibility_title",
        "accessibility_installed_service_title", "accessibility_services_title",
        "accessibility_installed_apps", "accessibility_downloaded_services",
    )

    /** A page's name for the log: short package and short class, never page text. */
    fun pageName(pkg: String, className: String?): String =
        "${pkg.substringAfterLast('.')}/${className.orEmpty().substringAfterLast('.')}"

    /**
     * A title (already trimmed, lower case) that is Shield's own name or one of the
     * locked section's titles.
     */
    fun isLockedTitle(title: String, label: String, sectionTitles: Set<String>): Boolean =
        (label.isNotBlank() && title == label.lowercase()) || title in sectionTitles

    /**
     * A Settings window titled "Shield" (one of Shield's own pages) or
     * "Accessibility" / "Installed apps" (the locked section).
     */
    fun isLockedWindowTitle(pkg: String, title: String?, label: String, sectionTitles: Set<String>): Boolean {
        val normalized = title?.trim()?.lowercase()
        return ProtectionLocalStore.isSettingsPackage(pkg) && normalized != null &&
            isLockedTitle(normalized, label, sectionTitles)
    }

    /**
     * The device admin page offering to turn admin ON (the step uninstall protection
     * asks for), not one offering deactivation. Let through only while Shield isn't
     * an admin yet; that check stays with the caller.
     */
    fun isAdminActivation(text: String): Boolean =
        (
            text.contains("activate device admin app", ignoreCase = true) ||
                text.contains("activate this device admin app", ignoreCase = true)
            ) &&
            !text.contains("deactivate", ignoreCase = true)

    /**
     * Whether a scanned Settings page is one of Shield's or in the locked
     * Accessibility section. [descriptionHint] is the start of Shield's
     * accessibility description, or blank if unknown.
     */
    fun isProtected(
        pkg: String,
        className: String?,
        scan: PageScan,
        label: String,
        sectionTitles: Set<String>,
        descriptionHint: String,
    ): Boolean {
        val text = scan.text
        return ProtectionLocalStore.isProtectedSettingsScreen(className, text, label) ||
            // The whole Accessibility section is locked: Samsung's accessibility
            // app, any page titled "Accessibility" / "Installed apps", or an
            // Accessibility page class.
            ProtectionLocalStore.isAccessibilityPackage(pkg) ||
            scan.firstTexts.any { it in sectionTitles } ||
            (className != null && className.contains("Accessibility", ignoreCase = true)) ||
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
    }

    /**
     * A page the window event alone shows is in the locked section, or Shield's own:
     * its name for the log, or null.
     */
    fun instantPage(
        pkg: String,
        className: String?,
        eventText: String?,
        label: String,
        sectionTitles: Set<String>,
    ): String? {
        val short = pkg.substringAfterLast('.')
        if (ProtectionLocalStore.isAccessibilityPackage(pkg)) return "$short/app"
        if (className != null && className.contains("Accessibility", ignoreCase = true)) {
            return "$short/${className.substringAfterLast('.')}"
        }
        val text = eventText?.trim()?.lowercase() ?: return null
        if (isLockedTitle(text, label, sectionTitles)) return "$short/eventTitle"
        return null
    }
}
