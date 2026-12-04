package com.shahaabapps.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogTest {

    @Test fun everyReleaseHasAVersionAndHighlights() {
        assertTrue(Changelog.entries.isNotEmpty())
        Changelog.entries.forEach { note ->
            assertTrue(note.version.isNotBlank())
            assertTrue(note.version, note.highlights.isNotEmpty())
            note.highlights.forEach { assertTrue(note.version, it.isNotBlank()) }
        }
    }

    @Test fun versionsAreUnique() {
        val versions = Changelog.entries.map { it.version }
        assertEquals(versions.size, versions.toSet().size)
    }

    @Test fun oldestReleaseIsLast() = assertEquals("0.1", Changelog.entries.last().version)
}
