package com.shahaabapps.core.model

/**
 * A user profile, shared by both parent and child roles.
 *
 * @param id the Firebase Auth uid (parent) or child document id.
 * @param name display name.
 * @param photoUrl remote URL of the avatar in Firebase Storage, or null.
 * @param dateOfBirthMillis date of birth as epoch millis (UTC), or null if unset.
 * @param role whether this profile belongs to a parent or a child.
 * @param character a child's character as both apps draw it (the character's name), or null when
 *   nobody has stored one: each app then shows the one it showed before. Only a picture.
 * @param colour a child's colour as both apps draw it (the colour's name), or null when none is stored.
 */
data class UserProfile(
    val id: String = "",
    val name: String = "",
    val photoUrl: String? = null,
    val dateOfBirthMillis: Long? = null,
    val role: UserRole = UserRole.CHILD,
    val character: String? = null,
    val colour: String? = null,
)

enum class UserRole {
    PARENT,
    CHILD,
}
