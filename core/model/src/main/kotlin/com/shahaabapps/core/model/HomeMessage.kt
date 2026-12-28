package com.shahaabapps.core.model

/**
 * What a child can tell their parents with one tap. There is no free text: the
 * child picks one of these, and each app shows it in its own words. [HELP] is
 * "I need help": the parents' phones ring and open the map.
 */
enum class HomeMessageKind { HERE, ON_MY_WAY, CALL_ME, PICK_ME_UP, HOMEWORK_DONE, HELP }

/**
 * One message from the child's phone to the parents. It carries no rule and no
 * permission: nothing on the child's phone reads it back.
 *
 * Firestore: `children/{childId}/messages/{id}`.
 */
data class HomeMessage(
    val id: String = "",
    val kind: HomeMessageKind = HomeMessageKind.HERE,
    val createdAtMillis: Long = 0L,
    /** Okiddo only: which of the child's phones sent it. */
    val childId: String = "",
)
