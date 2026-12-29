package com.shahaabapps.watchdog.feature.childphoto

import com.shahaabapps.core.ui.components.ChildCharacter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Match a photo". The faces here are drawn, and what each must give was read from the design's own
 * check run on the same drawings, so this pins the phone's check to the design's.
 */
class CharacterMatchTest {
    private val blue = Rgb(40, 90, 200)

    private fun argb(c: Rgb): Int = (0xFF shl 24) or (c.r shl 16) or (c.g shl 8) or c.b

    /**
     * A face in the middle of a plain square: skin from 24 to 55 across and 22 to 61 down, hair over it
     * from 20 to 59 across and 10 to 21 down, and for long hair a strip down each side of the face.
     */
    private fun drawn(behind: Rgb, skin: Rgb?, hair: Rgb?, long: Boolean = false): IntArray {
        val n = MATCH_SIDE
        val pixels = IntArray(n * n) { argb(behind) }
        fun fill(xs: IntRange, ys: IntRange, c: Rgb) = ys.forEach { y -> xs.forEach { x -> pixels[y * n + x] = argb(c) } }
        if (skin != null) fill(24..55, 22..61, skin)
        if (hair != null) {
            fill(20..59, 10..21, hair)
            if (long) {
                fill(16..23, 22..61, hair)
                fill(56..63, 22..61, hair)
            }
        }
        return pixels
    }

    private fun closest(pixels: IntArray) = closestCharacters(faceFeatures(pixels))

    @Test fun readsSkinHairAndLength() {
        val short = faceFeatures(drawn(blue, Rgb(253, 205, 167), Rgb(94, 75, 69)))
        assertNotNull(short)
        assertEquals(listOf(253, 205, 167), short!!.skin.let { listOf(it.r, it.g, it.b) })
        assertEquals(listOf(94, 75, 69), short.hair!!.let { listOf(it.r, it.g, it.b) })
        assertEquals(0.0, short.hairLength, 0.0)
        val long = faceFeatures(drawn(blue, Rgb(253, 229, 199), Rgb(164, 105, 80), long = true))
        assertEquals(1.0, long!!.hairLength, 0.0)
    }

    @Test fun closestThreeAsTheDesignGivesThem() {
        assertEquals(
            listOf(ChildCharacter.LEO, ChildCharacter.OMAR_NOGLASS, ChildCharacter.OMAR),
            closest(drawn(blue, Rgb(253, 205, 167), Rgb(94, 75, 69))),
        )
        assertEquals(
            listOf(ChildCharacter.EMMA, ChildCharacter.MIA, ChildCharacter.LEO),
            closest(drawn(blue, Rgb(253, 229, 199), Rgb(164, 105, 80), long = true)),
        )
        assertEquals(
            listOf(ChildCharacter.ZAYD, ChildCharacter.LINA, ChildCharacter.OMAR),
            closest(drawn(blue, Rgb(159, 108, 88), Rgb(79, 75, 74))),
        )
        assertEquals(
            listOf(ChildCharacter.NOAH, ChildCharacter.MIA, ChildCharacter.LEO),
            closest(drawn(blue, Rgb(253, 214, 179), Rgb(242, 174, 105))),
        )
    }

    @Test fun blueOverTheHeadIsAScarf() {
        val scarf = drawn(Rgb(120, 120, 120), Rgb(253, 203, 164), Rgb(60, 110, 220))
        assertEquals(listOf(ChildCharacter.SARA, ChildCharacter.LEO, ChildCharacter.NOAH), closest(scarf))
    }

    @Test fun noFaceInTheMiddleGivesNothing() {
        assertNull(faceFeatures(drawn(blue, skin = null, hair = null)))
        assertTrue(closest(drawn(blue, skin = null, hair = null)).isEmpty())
        assertTrue(closestCharacters(null).isEmpty())
    }

    @Test fun everyCharacterHasALookAndIsOffered() {
        assertEquals(ChildCharacter.entries.toSet(), CHARACTER_LOOKS.keys)
        assertEquals(ChildCharacter.entries.toSet(), ChildCharacter.inPickerOrder.toSet())
        assertEquals(ChildCharacter.entries.size, ChildCharacter.inPickerOrder.size)
    }

    @Test fun addingCharactersLeavesTheStartersAlone() {
        val firstEight = listOf(
            ChildCharacter.LEO, ChildCharacter.EMMA, ChildCharacter.OMAR, ChildCharacter.SARA,
            ChildCharacter.NOAH, ChildCharacter.LINA, ChildCharacter.ZAYD, ChildCharacter.MIA,
        )
        assertEquals(firstEight, ChildCharacter.starters)
        assertEquals(firstEight, (0 until 8).map { ChildCharacter.at(it) })
        assertEquals(ChildCharacter.LEO, ChildCharacter.at(8))
    }
}
