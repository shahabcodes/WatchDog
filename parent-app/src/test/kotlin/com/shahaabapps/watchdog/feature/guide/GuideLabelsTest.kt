package com.shahaabapps.watchdog.feature.guide

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Text in "double quotes" in the guides is an on-screen label. Each one must still
 * appear somewhere in the apps' own source (outside the guide), so renaming a
 * button can't leave the guides pointing at a control that no longer exists.
 */
class GuideLabelsTest {

    // Quoted words that aren't labels in the source: examples, values the apps
    // build at runtime, and Android's own settings.
    private val notInSource = setOf(
        "Draining about N%/hr",
        "At <place>",
        "Updated 3 min ago",
        "1×",
        "2×",
        "4×",
        "Bedtime at 9:00 PM",
        "New removal PIN (15–20 digits)",
        "Ask {child}'s phone to turn it on",
        "tried 4 times",
        "Okiddo Kids settings are locked. Ask a parent to unlock them.",
    )

    private val sourceTypes = setOf("kt", "xml", "js")

    private fun guideTexts(): List<String> =
        AppGuideContent.chapters.flatMap { c ->
            listOfNotNull(c.title, c.tagline, c.whereToFind, c.tip) + c.steps.flatMap { listOf(it.title, it.body) }
        } + Walkthrough.steps.flatMap { listOf(it.title, it.text) } +
            FeatureGuides.all.flatMap { g -> FeatureGuides.steps(g).flatMap { listOf(it.title, it.text) } }

    private fun appSource(): String {
        // Unit tests run in the module directory; the repo root is one up.
        val root = File("..").canonicalFile
        // functions/ writes the push notifications the guides quote.
        return listOf("parent-app/src/main", "child-app/src/main", "core/ui/src/main", "functions")
            .map { File(root, it) }
            .flatMap { dir ->
                dir.walkTopDown().onEnter { it.name != "node_modules" && it.name != "test" }
                    .filter { it.isFile && it.extension in sourceTypes }
            }
            .filterNot { it.invariantSeparatorsPath.contains("/feature/guide/") }
            .joinToString("\n") { it.readText() }
            .replace("\\\"", "\"")
            // strings.xml writes an apostrophe as \' and "&" as &amp;.
            .replace("\\'", "'")
            .replace("&amp;", "&")
    }

    @Test
    fun everyQuotedLabelExistsInTheApps() {
        val source = appSource().lowercase()
        val quote = Regex("\"([^\"]+)\"")
        val missing = guideTexts()
            .flatMap { text -> quote.findAll(text).map { it.groupValues[1].trim() } }
            .filter { it.isNotEmpty() && it !in notInSource }
            .distinct()
            .filterNot { label ->
                // The child's name and "…" stand for text the app fills in: check the parts around them.
                label.lowercase().split("{child}", "…").map { it.trim() }.filter { it.length > 2 }.all { it in source }
            }
        assertTrue("Guide labels not found in the apps:\n" + missing.joinToString("\n"), missing.isEmpty())
    }
}
