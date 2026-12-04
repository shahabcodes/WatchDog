package com.shahaabapps.core.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandTest {

    @Test fun sameKeySameColours() {
        assertEquals(Brand.avatarColors("child-123"), Brand.avatarColors("child-123"))
        assertEquals(Brand.avatarColors("child-123"), Brand.avatarColors(StringBuilder("child-").append(123).toString()))
    }

    @Test fun avatarIsATwoStopGradient() {
        listOf("", "a", "kid", "polygenelubricants").forEach { assertEquals(it, 2, Brand.avatarColors(it).size) }
    }

    @Test fun differentKeysGetDifferentColours() {
        // "a".."e" hash to 97..101: one of each of the five palettes.
        val palettes = listOf("a", "b", "c", "d", "e").map { Brand.avatarColors(it) }
        assertEquals(5, palettes.toSet().size)
        assertNotEquals(Brand.avatarColors("a"), Brand.avatarColors("b"))
    }

    @Test fun negativeHashesStillPickAPalette() {
        // Its hashCode is Int.MIN_VALUE.
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())
        val all = listOf("a", "b", "c", "d", "e").map { Brand.avatarColors(it) }.toSet()
        assertTrue(Brand.avatarColors("polygenelubricants") in all)
    }
}
