package com.shahaabapps.shield.feature.settings

import com.shahaabapps.core.ui.text.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KidNewsTest {

    @Test
    fun thereIsSomethingToRead() = assertTrue(KidNews.notes.isNotEmpty())

    @Test
    fun noNoteIsSaidTwice() {
        val words = KidNews.notes.map { it.words }
        assertEquals(words.size, words.toSet().size)
    }

    @Test
    fun aVersionIsNeverLeftEmpty() {
        KidNews.notes.forEach { note -> assertTrue(note.version == null || note.version.isNotBlank()) }
    }

    @Test
    fun theNewestNotesComeFirst() {
        // "New" notes (no version yet) stand above the ones a release already carried.
        val firstReleased = KidNews.notes.indexOfFirst { it.version != null }
        if (firstReleased >= 0) assertTrue(KidNews.notes.drop(firstReleased).all { it.version != null })
    }

    @Test
    fun everyNoteIsOneShortPlainSentence() {
        KidNews.notes.forEach { note ->
            val text = str(note.words)
            assertTrue(text, text.isNotBlank())
            assertTrue(text, text.length <= LONGEST_NOTE)
            assertTrue(text, text.endsWith("."))
            GROWN_UP_WORDS.forEach { word -> assertFalse("$word in: $text", text.contains(word, ignoreCase = true)) }
        }
    }

    private companion object {
        const val LONGEST_NOTE = 90
        val GROWN_UP_WORDS = listOf("server", "sync", "widget", "enforce", "restriction", "supervis", "version", "update")
    }
}
