package com.shahaabapps.watchdog.feature.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureGuidesTest {

    @Test
    fun everyGuideHasSteps() {
        FeatureGuides.all.forEach { guide ->
            assertTrue("$guide has no steps", FeatureGuides.steps(guide).isNotEmpty())
        }
    }

    @Test
    fun everyStepIdResolves() {
        // A renamed or removed step would otherwise drop out of its guide silently.
        FeatureGuides.all.forEach { guide ->
            FeatureGuides.ids(guide).forEach { id ->
                assertTrue("$guide: no step '$id'", FeatureGuides.resolves(id))
            }
            assertEquals("$guide lost steps", FeatureGuides.ids(guide).size, FeatureGuides.steps(guide).size)
        }
    }

    @Test
    fun stepIdsAreUniqueWithinAGuide() {
        FeatureGuides.all.forEach { guide ->
            val ids = FeatureGuides.steps(guide).map { it.id }
            assertEquals("$guide repeats a step", ids.size, ids.toSet().size)
        }
    }

    @Test
    fun guideStartsOnTheScreenItWasOpenedFrom() {
        // Manage children's "?" mustn't lead back to the dashboard's child sheet first.
        val steps = FeatureGuides.steps(FeatureGuides.CHILDREN, from = "manage")
        assertEquals("manage", steps.first().screen)
        assertTrue(steps.size < FeatureGuides.steps(FeatureGuides.CHILDREN).size)
        // A screen the guide never visits gives the whole guide.
        assertEquals(FeatureGuides.steps(FeatureGuides.CHILDREN), FeatureGuides.steps(FeatureGuides.CHILDREN, from = "nowhere"))
    }

    @Test
    fun chaptersPointAtRealGuides() {
        AppGuideContent.chapters.forEach { chapter ->
            val guide = FeatureGuides.forChapter(chapter.id) ?: return@forEach
            assertTrue(
                "${chapter.id} -> $guide",
                guide == FeatureGuides.INSTALLS || guide in FeatureGuides.all,
            )
        }
    }
}
