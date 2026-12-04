package com.shahaabapps.watchdog.feature.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppGuideContentTest {

    @Test fun chaptersReadInSectionOrder() {
        assertEquals(AppGuideContent.sections.flatMap { it.chapterIds }, AppGuideContent.chapters.map { it.id })
    }

    @Test fun chapterIdsAreUnique() {
        val ids = AppGuideContent.chapters.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun splitFilesJoinAtRules() {
        assertEquals("welcome", startChapters.first().id)
        assertEquals("activity", startChapters.last().id)
        assertEquals("app_rules", rulesChapters.first().id)
        assertEquals("troubleshooting", rulesChapters.last().id)
        assertEquals(23, AppGuideContent.chapters.size)
    }

    @Test fun lookupsByIdAndSection() {
        assertEquals("Settings", AppGuideContent.chapter("settings")?.title)
        assertNull(AppGuideContent.chapter("nope"))
        assertEquals(AppGuideContent.chapters.size - 1, AppGuideContent.indexOf("troubleshooting"))
        assertEquals(-1, AppGuideContent.indexOf("nope"))
        assertEquals("Every day", AppGuideContent.sectionOf("home")?.label)
    }

    @Test fun personaliseUsesTheNameOrYourChild() {
        assertEquals("Leo left", AppGuideContent.personalise("{child} left", " Leo "))
        assertEquals("your child left", AppGuideContent.personalise("{child} left", "  "))
        assertEquals("your child left", AppGuideContent.personalise("{child} left", null))
    }
}
