package com.shahaabapps.watchdog.feature.settings

/**
 * The release notes were written when the two apps were called Watch Dog and
 * Shield. They are kept as written; what is shown says the names the apps have
 * now. Whole names only, as they were written (capitalised): "shielded" and
 * "a shield" are left alone, and a line already saying "Okiddo Kids" is unchanged.
 */
internal fun withCurrentAppNames(line: String): String =
    line
        .replace(OLD_CHILD_APP_OWNING, "$CHILD_APP_NAME'")
        .replace(OLD_CHILD_APP, CHILD_APP_NAME)
        .replace(OLD_PARENT_APP, PARENT_APP_NAME)

private const val PARENT_APP_NAME = "Okiddo"
private const val CHILD_APP_NAME = "Okiddo Kids"

/** "Watch Dog", also split over a line or written with several spaces. */
private val OLD_PARENT_APP = Regex("""\bWatch\s+Dog\b""")
private val OLD_CHILD_APP = Regex("""\bShield\b""")

/** "Shield's" becomes "Okiddo Kids'", not "Okiddo Kids's". */
private val OLD_CHILD_APP_OWNING = Regex("""\bShield's(?!\w)""")
