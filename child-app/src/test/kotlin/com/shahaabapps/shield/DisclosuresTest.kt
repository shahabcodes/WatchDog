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
}
