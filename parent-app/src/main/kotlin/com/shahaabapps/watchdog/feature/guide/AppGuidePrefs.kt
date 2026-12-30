package com.shahaabapps.watchdog.feature.guide

import android.content.Context

/**
 * Local, per-phone memory for the App guide: whether it has been shown once
 * ([seen], so it only opens by itself the first time) and which chapters the
 * parent has opened (ticked on the index).
 */
class AppGuidePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("app_guide", Context.MODE_PRIVATE)

    val seen: Boolean get() = prefs.getBoolean(KEY_SEEN, false)

    fun markSeen() {
        if (!seen) prefs.edit().putBoolean(KEY_SEEN, true).apply()
    }

    /** The on-screen walk-through (coach marks) auto-starts once, until finished or skipped. */
    val walkthroughSeen: Boolean get() = prefs.getBoolean(KEY_WALKTHROUGH, false)

    fun markWalkthroughSeen() {
        if (!walkthroughSeen) prefs.edit().putBoolean(KEY_WALKTHROUGH, true).apply()
    }

    /** A screen's own live guide (e.g. App installs) starts by itself once. */
    fun featureTourSeen(id: String): Boolean = prefs.getBoolean("$KEY_FEATURE_TOUR$id", false)

    fun markFeatureTourSeen(id: String) {
        if (!featureTourSeen(id)) prefs.edit().putBoolean("$KEY_FEATURE_TOUR$id", true).apply()
    }

    /** "Show me how" on a page with hour bars plays by itself the first time that page is seen: whether [page] has had it. */
    fun hoursDemoSeen(page: String): Boolean = prefs.getBoolean("$KEY_HOURS_DEMO$page", false)

    fun markHoursDemoSeen(page: String) {
        if (!hoursDemoSeen(page)) prefs.edit().putBoolean("$KEY_HOURS_DEMO$page", true).apply()
    }

    fun openedChapters(): Set<String> = prefs.getStringSet(KEY_OPENED, null)?.toSet() ?: emptySet()

    fun markOpened(chapterId: String) {
        val opened = openedChapters()
        if (chapterId !in opened) prefs.edit().putStringSet(KEY_OPENED, opened + chapterId).apply()
    }

    private companion object {
        const val KEY_SEEN = "seen_v1"
        const val KEY_OPENED = "opened_chapters"
        const val KEY_WALKTHROUGH = "walkthrough_seen_v1"
        const val KEY_FEATURE_TOUR = "feature_tour_"
        const val KEY_HOURS_DEMO = "hours_demo_"
    }
}
