package com.shahaabapps.watchdog.feature.character

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.feature.kids.KidView
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class ChildLooksTest {

    private fun phone(id: String, character: String? = null, colour: String? = null) =
        ChildAccount(childId = id, profile = UserProfile(id = id, name = "Leo", character = character, colour = colour))

    private fun kid(key: String, vararg phones: ChildAccount) = KidView(key, "Leo", phones.toList())

    /** Records each `setChildLook` call as "phone:character:colour"; phones in [failing] answer with a failure. */
    private class Looks(private val failing: Set<String> = emptySet()) {
        val calls = mutableListOf<String>()
        val repository = Proxy.newProxyInstance(
            ChildRepository::class.java.classLoader,
            arrayOf(ChildRepository::class.java),
        ) { _, method, args ->
            if (method.name != "setChildLook") throw UnsupportedOperationException(method.name)
            calls += "${args[0]}:${args[1]}:${args[2]}"
            if (args[0] as String in failing) AppResult.Failure(IllegalStateException("refused")) else AppResult.Success(Unit)
        } as ChildRepository
    }

    @Test fun aChildWithNothingStoredIsDrawnAsBefore() {
        val kids = listOf(kid("a", phone("a")), kid("b", phone("b")), kid("c", phone("c")))
        // The pick kept on this phone, else the character for their place in the family.
        val characters = childCharactersOf(kids, mapOf("b" to ChildCharacter.ZAYD))
        assertEquals(ChildCharacter.at(0), characters["a"])
        assertEquals(ChildCharacter.ZAYD, characters["b"])
        assertEquals(ChildCharacter.at(2), characters["c"])
        // The colour for their place in the family, as it always was.
        assertEquals(mapOf("a" to ChildColor.at(0), "b" to ChildColor.at(1), "c" to ChildColor.at(2)), childColoursOf(kids))
    }

    @Test fun theStoredChoiceWinsOverThisPhonesOwn() {
        val kids = listOf(kid("a", phone("a", character = "MIA", colour = "PINK")), kid("b", phone("b")))
        val characters = childCharactersOf(kids, mapOf("a" to ChildCharacter.ZAYD))
        assertEquals(ChildCharacter.MIA, characters["a"])
        assertEquals(ChildCharacter.at(1), characters["b"])
        assertEquals(ChildColor.PINK, childColoursOf(kids)["a"])
        assertEquals(ChildColor.at(1), childColoursOf(kids)["b"])
    }

    @Test fun aStoredNameThisAppDoesNotKnowFallsBackAndNeverGuesses() {
        val kids = listOf(kid("a", phone("a", character = "SOMEONE_NEW", colour = "TEAL")))
        assertNull(storedCharacter(kids[0]))
        assertNull(storedColour(kids[0]))
        assertEquals(ChildCharacter.ZAYD, childCharactersOf(kids, mapOf("a" to ChildCharacter.ZAYD))["a"])
        assertEquals(ChildCharacter.at(0), childCharactersOf(kids, emptyMap())["a"])
        assertEquals(ChildColor.at(0), childColoursOf(kids)["a"])
    }

    @Test fun aChildWithTwoDevicesTakesTheFirstThatHasOne() {
        val both = kid("k", phone("p1"), phone("p2", character = "LINA", colour = "GREEN"))
        assertEquals(ChildCharacter.LINA, storedCharacter(both))
        assertEquals(ChildColor.GREEN, storedColour(both))
        val differ = kid("k", phone("p1", character = "NOAH"), phone("p2", character = "LINA"))
        assertEquals(ChildCharacter.NOAH, storedCharacter(differ))
    }

    @Test fun aParentsChoiceIsStoredOnEveryDeviceOfTheChild() = runTest {
        val looks = Looks()
        assertTrue(saveChildLook(looks.repository, listOf("p1", "p2", "p1"), ChildCharacter.MIA, null))
        assertEquals(listOf("p1:MIA:null", "p2:MIA:null"), looks.calls.sorted())
    }

    @Test fun theColourGoesWithItOnlyWhenOneWasChosen() = runTest {
        val looks = Looks()
        assertTrue(saveChildLook(looks.repository, listOf("p1"), ChildCharacter.MIA, ChildColor.YELLOW))
        assertTrue(saveChildLook(looks.repository, listOf("p1"), null, ChildColor.BLUE))
        assertEquals(listOf("p1:MIA:YELLOW", "p1:null:BLUE"), looks.calls)
    }

    @Test fun oneDeviceRefusingIsReportedAndTheOthersAreStillAsked() = runTest {
        val looks = Looks(failing = setOf("p1"))
        assertFalse(saveChildLook(looks.repository, listOf("p1", "p2"), ChildCharacter.MIA, null))
        assertEquals(2, looks.calls.size)
    }
}
