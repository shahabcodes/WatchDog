package com.shahaabapps.watchdog.feature.guide

import androidx.compose.ui.graphics.vector.ImageVector

/** One numbered step inside a guide chapter. Text in "double quotes" is an on-screen label. */
data class GuideStep(val title: String, val body: String)

/**
 * One chapter of the in-app guide. [whereToFind] is a "→"-separated path shown as
 * pills; `{child}` anywhere in the text is replaced with the selected child's name.
 */
data class GuideChapter(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val tagline: String,
    val whereToFind: String,
    val steps: List<GuideStep>,
    val tip: String? = null,
)

/** A titled group of chapters on the guide's index. */
data class GuideSection(val label: String, val chapterIds: List<String>)

/** Everything the App guide says, in reading order. Copy matches the shipping UI labels. */
object AppGuideContent {

    val chapters: List<GuideChapter> = (startChapters + rulesChapters).map(GuideWords::of)

    /** The index's groups, in display order. Every chapter appears exactly once. */
    val sections: List<GuideSection> = listOf(
        GuideSection("Getting started", listOf("welcome", "account", "add_child", "child_phone")),
        GuideSection(
            "Every day",
            listOf("home", "quick_actions", "phone_health", "screen_capture", "map_places", "today_history", "activity"),
        ),
        GuideSection("Rules", listOf("app_rules", "requests", "focus_modes", "protection", "app_installs")),
        GuideSection("Family & account", listOf("alerts", "manage_children", "settings", "security", "diagnostics")),
        GuideSection("Your child's side", listOf("child_view")),
        GuideSection("Help", listOf("troubleshooting")),
    ).map { it.copy(label = GuideWords.of(it.label)) }

    private val byId: Map<String, GuideChapter> = chapters.associateBy { it.id }

    fun chapter(id: String): GuideChapter? = byId[id]

    fun indexOf(id: String): Int = chapters.indexOfFirst { it.id == id }

    /** The section a chapter belongs to, e.g. "Every day" for "home". */
    fun sectionOf(id: String): GuideSection? = sections.firstOrNull { id in it.chapterIds }

    /** Replaces `{child}` with the child's name, or "your child" when none is selected. */
    fun personalise(text: String, childName: String?): String =
        text.replace("{child}", childName?.trim()?.ifBlank { null } ?: GuideWords.of("your child"))
}
