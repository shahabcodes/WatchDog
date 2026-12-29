package com.shahaabapps.core.firebase.child

import com.shahaabapps.core.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildProfileFieldsTest {

    @Test fun aDocumentFromBeforeThePictureWasStoredReadsAsNoneStored() {
        val old = mapOf<String, Any?>("name" to "Leo", "photoUrl" to null, "dateOfBirthMillis" to 1_394_323_200_000L)
        val profile = ChildProfileFields.profile("c1", null, old)
        assertEquals("c1", profile.id)
        assertEquals("Leo", profile.name)
        assertEquals(1_394_323_200_000L, profile.dateOfBirthMillis)
        assertEquals(UserRole.CHILD, profile.role)
        // Nothing stored: each app draws what it drew before.
        assertNull(profile.character)
        assertNull(profile.colour)
    }

    @Test fun aDocumentWithNoProfileAtAllStillReads() {
        val profile = ChildProfileFields.profile("c1", null, emptyMap())
        assertEquals("", profile.name)
        assertNull(profile.dateOfBirthMillis)
        assertNull(profile.character)
        assertNull(profile.colour)
    }

    @Test fun theStoredPictureIsReadByName() {
        val profile = ChildProfileFields.profile("c1", null, mapOf("name" to "Leo", "character" to "OMAR_SWEEP", "colour" to "VIOLET"))
        assertEquals("OMAR_SWEEP", profile.character)
        assertEquals("VIOLET", profile.colour)
    }

    @Test fun aPictureOfTheWrongShapeIsNoneStored() {
        val map = mapOf<String, Any?>("character" to 3L, "colour" to listOf("BLUE"))
        assertNull(ChildProfileFields.profile("c1", null, map).character)
        assertNull(ChildProfileFields.profile("c1", null, map).colour)
        assertNull(ChildProfileFields.lookName(""))
        assertNull(ChildProfileFields.lookName("X".repeat(ChildProfileFields.LOOK_NAME_MAX + 1)))
        val longest = "X".repeat(ChildProfileFields.LOOK_NAME_MAX)
        assertEquals(longest, ChildProfileFields.lookName(longest))
    }

    @Test fun aMergedPhoneGoesByTheChildsNameAndKeepsItsOwnWhenThatIsBlank() {
        assertEquals("Leo", ChildProfileFields.profile("c1", "Leo", mapOf("name" to "Pixel")).name)
        assertEquals("Pixel", ChildProfileFields.profile("c1", " ", mapOf("name" to "Pixel")).name)
    }

    @Test fun aDateOfBirthOfTheWrongShapeIsNone() {
        assertNull(ChildProfileFields.profile("c1", null, mapOf("dateOfBirthMillis" to "2014-03-09")).dateOfBirthMillis)
    }

    @Test fun aPictureChangeWritesOnlyTheKeysGiven() {
        assertEquals(mapOf("profile.character" to "MIA"), ChildProfileFields.lookUpdate("MIA", null))
        assertEquals(mapOf("profile.colour" to "PINK"), ChildProfileFields.lookUpdate(null, "PINK"))
        assertEquals(mapOf("profile.character" to "MIA", "profile.colour" to "PINK"), ChildProfileFields.lookUpdate("MIA", "PINK"))
        // Nothing to change, or nothing that could be stored: nothing is written.
        assertTrue(ChildProfileFields.lookUpdate(null, null).isEmpty())
        assertTrue(ChildProfileFields.lookUpdate("", "X".repeat(ChildProfileFields.LOOK_NAME_MAX + 1)).isEmpty())
    }

    @Test fun aDateOfBirthChangeWritesOnlyThatKeyAndNullClearsIt() {
        assertEquals(mapOf<String, Any?>("profile.dateOfBirthMillis" to 5L), ChildProfileFields.dateOfBirthUpdate(5L))
        assertEquals(mapOf<String, Any?>("profile.dateOfBirthMillis" to null), ChildProfileFields.dateOfBirthUpdate(null))
    }
}
