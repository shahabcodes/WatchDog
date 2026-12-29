package com.shahaabapps.shield

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisclosuresTest {
    @Test
    fun `sensitive permissions need a disclosure first`() {
        assertEquals(Disclosures.Kind.ACCESSIBILITY, Disclosures.kindFor("accessibility"))
        assertEquals(Disclosures.Kind.USAGE, Disclosures.kindFor("usageAccess"))
        assertEquals(Disclosures.Kind.LOCATION, Disclosures.kindFor("location"))
        assertEquals(Disclosures.Kind.LOCATION, Disclosures.kindFor("backgroundLocation"))
        assertNull(Disclosures.kindFor("admin"))
    }

    @Test
    fun `the location text says it is collected when the app is closed`() {
        assertTrue(Disclosures.Kind.LOCATION.body.contains("even when the app is closed or not in use"))
    }

    @Test
    fun `laying a disclosure out as a list keeps every word in its order`() {
        Disclosures.Kind.entries.forEach { kind ->
            val body = kind.body
            assertEquals(body, Disclosures.parts(body, kind.closing).whole)
        }
    }

    @Test
    fun `a disclosure is its first sentence, a list, and a last line where it has one`() {
        val text = "It sees the app in front. It closes apps. It sends pictures. It never records typing."
        val closed = Disclosures.parts(text, closing = true)
        assertEquals("It sees the app in front.", closed.lead)
        assertEquals(listOf("It closes apps.", "It sends pictures."), closed.points)
        assertEquals("It never records typing.", closed.last)

        val open = Disclosures.parts(text, closing = false)
        assertEquals(3, open.points.size)
        assertNull(open.last)

        // Two sentences: nothing is left to stand alone, so the second stays in the list.
        val short = Disclosures.parts("It reads usage. It applies limits.", closing = true)
        assertEquals(listOf("It applies limits."), short.points)
        assertNull(short.last)
    }

    @Test
    fun `the accessibility text still ends by saying typing is never recorded`() {
        val kind = Disclosures.Kind.ACCESSIBILITY
        assertEquals("Okiddo Kids never records what you type.", Disclosures.parts(kind.body, kind.closing).last)
    }
}
