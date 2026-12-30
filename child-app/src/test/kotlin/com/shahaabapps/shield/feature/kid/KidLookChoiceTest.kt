package com.shahaabapps.shield.feature.kid

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.theme.ChildColor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class KidLookChoiceTest {

    /** This phone's copy, in memory; [writes] counts how often it was changed. */
    private class Kept : KidLookKeeper {
        val characters = mutableMapOf<String, String>()
        val colours = mutableMapOf<String, String>()
        var writes = 0
        override fun character(childId: String): String? = characters[childId]
        override fun colour(childId: String): String? = colours[childId]
        override fun keepCharacter(childId: String, name: String) {
            characters[childId] = name
            writes++
        }
        override fun keepColour(childId: String, name: String) {
            colours[childId] = name
            writes++
        }
    }

    /** Records each `setChildLook` call as "child:character:colour"; [refuse] makes the server say no. */
    private class Looks(private val refuse: Boolean = false) {
        val calls = mutableListOf<String>()
        val repository = Proxy.newProxyInstance(
            ChildRepository::class.java.classLoader,
            arrayOf(ChildRepository::class.java),
        ) { _, method, args ->
            if (method.name != "setChildLook") throw UnsupportedOperationException(method.name)
            calls += "${args[0]}:${args[1]}:${args[2]}"
            if (refuse) AppResult.Failure(IllegalStateException("refused")) else AppResult.Success(Unit)
        } as ChildRepository
    }

    @Test fun withNothingStoredThePhoneDrawsWhatItDrewBefore() {
        // The pick kept on this phone, else the character and colour this child always started with.
        assertEquals(ChildCharacter.ZAYD, kidCharacterFor(null, "ZAYD", "c1"))
        assertEquals(kidCharacterOf("c1"), kidCharacterFor(null, null, "c1"))
        assertEquals(ChildColor.GREEN, kidColourFor(null, "GREEN", "c1"))
        assertEquals(kidColorOf("c1"), kidColourFor(null, null, "c1"))
    }

    @Test fun theStoredChoiceWinsOverThePhonesOwn() {
        assertEquals(ChildCharacter.MIA, kidCharacterFor("MIA", "ZAYD", "c1"))
        assertEquals(ChildColor.PINK, kidColourFor("PINK", "GREEN", "c1"))
    }

    @Test fun aStoredNameThisAppDoesNotKnowFallsBack() {
        assertEquals(ChildCharacter.ZAYD, kidCharacterFor("SOMEONE_NEW", "ZAYD", "c1"))
        assertEquals(kidCharacterOf("c1"), kidCharacterFor("SOMEONE_NEW", null, "c1"))
        assertEquals(ChildColor.GREEN, kidColourFor("TEAL", "GREEN", "c1"))
    }

    @Test fun aPickIsKeptHereAndStoredForTheChildItself() = runTest {
        val kept = Kept()
        val looks = Looks()
        val choice = KidLookChoice(looks.repository, kept)
        assertTrue(choice.pickCharacter("c1", ChildCharacter.OMAR_SWEEP))
        assertTrue(choice.pickColour("c1", ChildColor.VIOLET))
        assertEquals("OMAR_SWEEP", kept.characters["c1"])
        assertEquals("VIOLET", kept.colours["c1"])
        // One key at a time, on the child's own record: the other is left as it is stored.
        assertEquals(listOf("c1:OMAR_SWEEP:null", "c1:null:VIOLET"), looks.calls)
    }

    @Test fun aPickTheServerRefusesStillShowsOnThisPhone() = runTest {
        val kept = Kept()
        val choice = KidLookChoice(Looks(refuse = true).repository, kept)
        assertFalse(choice.pickCharacter("c1", ChildCharacter.LINA))
        assertEquals("LINA", kept.characters["c1"])
        assertEquals(ChildCharacter.LINA, kidCharacterFor(null, kept.character("c1"), "c1"))
    }

    @Test fun whatAParentChoseIsCopiedOntoThisPhone() {
        val kept = Kept().apply { characters["c1"] = "ZAYD" }
        val looks = Looks()
        val choice = KidLookChoice(looks.repository, kept)
        choice.keepStored("c1", UserProfile(id = "c1", character = "MIA", colour = "PINK"))
        assertEquals("MIA", kept.characters["c1"])
        assertEquals("PINK", kept.colours["c1"])
        // Reading what is stored never writes back to the server.
        assertTrue(looks.calls.isEmpty())
        // The same again changes nothing.
        val before = kept.writes
        choice.keepStored("c1", UserProfile(id = "c1", character = "MIA", colour = "PINK"))
        assertEquals(before, kept.writes)
    }

    @Test fun anOldRecordWithNothingStoredLeavesThePhonesOwnPick() {
        val kept = Kept().apply {
            characters["c1"] = "ZAYD"
            colours["c1"] = "GREEN"
        }
        val choice = KidLookChoice(Looks().repository, kept)
        choice.keepStored("c1", UserProfile(id = "c1", name = "Leo"))
        choice.keepStored("c1", UserProfile(id = "c1", character = "SOMEONE_NEW", colour = "TEAL"))
        assertEquals("ZAYD", kept.characters["c1"])
        assertEquals("GREEN", kept.colours["c1"])
        assertEquals(0, kept.writes)
        assertNull(Kept().character("c1"))
    }

    @Test fun aCharacterChosenSomewhereElseIsNews() {
        val kept = Kept().apply { characters["c1"] = "ZAYD" }
        val choice = KidLookChoice(Looks().repository, kept)
        assertTrue(choice.keepStored("c1", UserProfile(id = "c1", character = "MIA")))
        // The same again, and a colour alone, are not a new picture.
        assertFalse(choice.keepStored("c1", UserProfile(id = "c1", character = "MIA")))
        assertFalse(choice.keepStored("c1", UserProfile(id = "c1", character = "MIA", colour = "PINK")))
        // A name this app does not know changes nothing, so it is not news either.
        assertFalse(choice.keepStored("c1", UserProfile(id = "c1", character = "SOMEONE_NEW")))
    }

    @Test fun aPickMadeOnThisPhoneIsNotNewsWhenItComesBack() = runTest {
        val kept = Kept().apply { characters["c1"] = "ZAYD" }
        val choice = KidLookChoice(Looks().repository, kept)
        choice.pickCharacter("c1", ChildCharacter.LINA)
        assertFalse(choice.keepStored("c1", UserProfile(id = "c1", character = "LINA")))
    }

    @Test fun thePhonesFirstReadIsNotNews() {
        val kept = Kept()
        val choice = KidLookChoice(Looks().repository, kept)
        assertFalse(choice.keepStored("c1", UserProfile(id = "c1", character = "MIA")))
        assertEquals("MIA", kept.characters["c1"])
    }

    @Test fun aPhotoIsNewOnlyAfterAnotherWasShown() {
        assertFalse(newPhoto(known = false, before = 0, mark = 7))
        assertFalse(newPhoto(known = true, before = 7, mark = 7))
        assertTrue(newPhoto(known = true, before = 7, mark = 8))
    }
}
