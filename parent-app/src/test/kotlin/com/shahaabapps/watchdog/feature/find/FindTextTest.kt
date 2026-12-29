package com.shahaabapps.watchdog.feature.find

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FindTextTest {
    private val items = findItems("Leo")

    @Test
    fun nothingTypedFindsNothing() {
        assertTrue(hunt("  ", items).isEmpty())
    }

    @Test
    fun aWordInTheTitleComesFirst() {
        assertEquals("Bedtime", hunt("bed", items).first().title)
        assertEquals("Change password", hunt("password", items).first().title)
    }

    @Test
    fun hiddenWordsFindTheirPage() {
        assertEquals("Bedtime", hunt("sleep", items).first().title)
        assertEquals("Two-step sign-in", hunt("2fa", items).first().title)
    }

    @Test
    fun oneWrongLetterStillFinds() {
        assertEquals("Bedtime", hunt("bedtme", items).first().title)
        assertTrue(near("password", "pasword"))
        assertFalse(near("password", "bedtime"))
    }

    @Test
    fun everyWordMustMatch() {
        assertTrue(hunt("bedtime zebra", items).isEmpty())
    }

    @Test
    fun arabicIsReadWithoutMarksOrSpellingVariants() {
        assertEquals(plainWords("\u0645\u062f\u0631\u0633\u0647"), plainWords("\u0645\u064E\u062f\u0631\u0633\u0629"))
    }
}
