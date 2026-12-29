package com.shahaabapps.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class GrownUpCharactersTest {

    @Test fun anAccountIsAlwaysTheSameCharacter() {
        assertEquals(grownUpCharacterOf("uid-nadia"), grownUpCharacterOf("uid-nadia"))
    }

    @Test fun theCharacterFollowsFromTheAccountId() {
        val all = GrownUpCharacter.entries
        listOf("uid-nadia", "uid-adam", "uid-grandpa", "", "a").forEach { uid ->
            assertEquals(uid, all[uid.hashCode().mod(all.size)], grownUpCharacterOf(uid))
        }
    }

    @Test fun aNegativeHashStillGivesACharacter() {
        // "polygenelubricants" hashes to Int.MIN_VALUE: a plain remainder would be negative.
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())
        assertEquals(GrownUpCharacter.entries[Int.MIN_VALUE.mod(GrownUpCharacter.entries.size)], grownUpCharacterOf("polygenelubricants"))
    }

    @Test fun theFirstOfSeveralIsDrawnAsWhenAlone() {
        val uids = listOf("uid-nadia", "uid-adam", "uid-grandpa")
        assertEquals(grownUpCharacterOf("uid-nadia"), grownUpCharactersOf(uids).first())
        assertEquals(listOf(grownUpCharacterOf("uid-adam")), grownUpCharactersOf(listOf("uid-adam")))
    }

    @Test fun parentsShownTogetherAreToldApart() {
        assertEquals(GrownUpCharacter.entries.toSet(), grownUpCharactersOf(listOf("a", "b", "c")).toSet())
        assertEquals(2, grownUpCharactersOf(listOf("same", "same")).toSet().size)
        assertEquals(grownUpCharactersOf(listOf("a", "b", "c")), grownUpCharactersOf(listOf("a", "b", "c")))
    }
}
