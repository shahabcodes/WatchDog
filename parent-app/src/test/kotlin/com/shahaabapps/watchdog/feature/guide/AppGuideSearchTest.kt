package com.shahaabapps.watchdog.feature.guide

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppGuideSearchTest {

    private val map = GuideChapter(
        id = "map",
        title = "Map",
        icon = Icons.Filled.Lock,
        tagline = "See where they are",
        whereToFind = "Home → Map",
        steps = listOf(
            GuideStep("Open the map", "Tap \"Map\" at the bottom."),
            GuideStep("Draw a place", "Tap Add and drag the pins."),
        ),
        tip = "Places glow when your child is inside.",
    )
    private val focus = GuideChapter(
        id = "focus",
        title = "Focus",
        icon = Icons.Filled.Lock,
        tagline = "Quiet hours",
        whereToFind = "Rules → Focus",
        steps = listOf(GuideStep("Set bedtime", "Pick a start and an end.")),
    )
    private val chapters = listOf(map, focus)

    @Test
    fun blankQueryFindsNothing() {
        assertEquals(emptyList<Pair<GuideChapter, String>>(), searchGuide("", chapters))
        assertEquals(emptyList<Pair<GuideChapter, String>>(), searchGuide("   ", chapters))
    }

    @Test
    fun subtitleIsTheFirstMatchingStep() {
        assertEquals(listOf(map to "Step 2 · Draw a place"), searchGuide("drag", chapters))
        assertEquals(listOf(map to "Step 1 · Open the map"), searchGuide("MAP place", chapters))
    }

    @Test
    fun subtitleFallsBackToTheTagline() {
        assertEquals(listOf(map to "See where they are"), searchGuide("glow", chapters))
        assertEquals(listOf(focus to "Quiet hours"), searchGuide("rules", chapters))
    }

    @Test
    fun everyWordMustMatch() {
        assertEquals(emptyList<Pair<GuideChapter, String>>(), searchGuide("map bedtime", chapters))
        assertEquals(listOf(focus to "Step 1 · Set bedtime"), searchGuide("bedtime  start", chapters))
    }

    @Test
    fun everyRealChapterIsFoundByItsTitle() {
        AppGuideContent.chapters.forEach { chapter ->
            assertTrue(chapter.id, searchGuide(chapter.title).any { it.first.id == chapter.id })
        }
    }

    @Test
    fun quotedLabelsAreFlagged() {
        assertEquals(
            listOf("Tap " to false, "Save" to true, " now" to false),
            quotedLabelParts("Tap \"Save\" now"),
        )
        assertEquals(listOf("No labels" to false), quotedLabelParts("No labels"))
    }

    @Test
    fun whereToFindSplitsOnArrows() {
        assertEquals(listOf("Home", "Settings", "Map style"), whereToFindParts("Home → Settings →  Map style "))
        assertEquals(emptyList<String>(), whereToFindParts(""))
    }
}
