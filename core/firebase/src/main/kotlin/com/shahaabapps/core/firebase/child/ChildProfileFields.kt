package com.shahaabapps.core.firebase.child

import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.model.UserRole

/**
 * The `profile` map of a `children/{id}` document: how it is read, and the keys a one-field
 * change writes. The profile is stored as plain values (the name is read by the server), so
 * the character, the colour and the date of birth are too.
 */
internal object ChildProfileFields {
    const val NAME = "name"
    const val PHOTO_URL = "photoUrl"
    const val DATE_OF_BIRTH = "dateOfBirthMillis"
    const val CHARACTER = "character"
    const val COLOUR = "colour"

    /** The longest name of a character or colour that is stored or read (the server's rule has the same limit). */
    const val LOOK_NAME_MAX = 32

    /**
     * The profile of child [id] from its stored [profileMap]. [kidName], when the phone belongs
     * to a child with several phones, is used in place of the phone's own name. A document from
     * before the character and colour were stored has neither key: both read as null, and each
     * app then draws what it drew before.
     */
    fun profile(id: String, kidName: String?, profileMap: Map<String, Any?>): UserProfile = UserProfile(
        id = id,
        name = kidName?.takeIf { it.isNotBlank() } ?: profileMap[NAME] as? String ?: "",
        photoUrl = profileMap[PHOTO_URL] as? String,
        dateOfBirthMillis = profileMap[DATE_OF_BIRTH] as? Long,
        role = UserRole.CHILD,
        character = lookName(profileMap[CHARACTER]),
        colour = lookName(profileMap[COLOUR]),
    )

    /** A stored name of a character or colour; null when it is missing, empty, too long or not text. */
    fun lookName(stored: Any?): String? = (stored as? String)?.takeIf { it.isNotEmpty() && it.length <= LOOK_NAME_MAX }

    /** The keys to change for a new [character] and / or [colour]; a null one is left out, so it stays as stored. */
    fun lookUpdate(character: String?, colour: String?): Map<String, Any> = buildMap {
        lookName(character)?.let { put("${FirebaseChildRepository.FIELD_PROFILE}.$CHARACTER", it) }
        lookName(colour)?.let { put("${FirebaseChildRepository.FIELD_PROFILE}.$COLOUR", it) }
    }

    /** The one key to change for a new date of birth; null clears it. */
    fun dateOfBirthUpdate(dateOfBirthMillis: Long?): Map<String, Any?> =
        mapOf("${FirebaseChildRepository.FIELD_PROFILE}.$DATE_OF_BIRTH" to dateOfBirthMillis)
}
