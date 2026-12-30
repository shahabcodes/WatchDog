package com.shahaabapps.shield.feature.kid

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.theme.ChildColor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import javax.inject.Inject

/*
 * The child's character and colour, shared with the parents' app. The choice stored with the
 * child (their own, or a parent's) is the one drawn; this phone keeps a copy of it so the pages
 * that open without the child's record (a closed app, a ring) draw the same, and so a child
 * with nothing stored yet keeps the picture this phone showed before. It is only a picture:
 * nothing a parent set reads it.
 */

/** The character to draw: the [stored] one, else the one [kept] on this phone, else the one this child starts with. */
internal fun kidCharacterFor(stored: String?, kept: String?, childId: String): ChildCharacter =
    KidPicture.characterNamed(stored) ?: KidPicture.characterNamed(kept) ?: kidCharacterOf(childId)

/** The colour to draw: the [stored] one, else the one [kept] on this phone, else the one this child starts with. */
internal fun kidColourFor(stored: String?, kept: String?, childId: String): ChildColor =
    KidPicture.colourNamed(stored) ?: KidPicture.colourNamed(kept) ?: kidColorOf(childId)

/** This phone's copy of the child's picture, by name. */
internal interface KidLookKeeper {
    fun character(childId: String): String?
    fun colour(childId: String): String?
    fun keepCharacter(childId: String, name: String)
    fun keepColour(childId: String, name: String)
}

/** The child's own choices, and the copy this phone keeps of what is stored. */
internal class KidLookChoice(private val repository: ChildRepository, private val keeper: KidLookKeeper) {

    /** Keeps [character] on this phone at once, then stores it for the parents' app; true when it was stored. */
    suspend fun pickCharacter(childId: String, character: ChildCharacter): Boolean {
        keeper.keepCharacter(childId, character.name)
        return repository.setChildLook(childId, character = character.name) is AppResult.Success
    }

    /** Keeps [colour] on this phone at once, then stores it for the parents' app; true when it was stored. */
    suspend fun pickColour(childId: String, colour: ChildColor): Boolean {
        keeper.keepColour(childId, colour.name)
        return repository.setChildLook(childId, colour = colour.name) is AppResult.Success
    }

    /**
     * Copies what is stored in [profile] onto this phone. A stored name this app does not know
     * (a character from a newer app) and a missing one both leave the phone's own as it is.
     *
     * True when the character kept here was replaced by another: a pick made on this phone is
     * kept before it is stored, so a stored one that differs was chosen somewhere else (by a
     * parent, in Okiddo). A phone that had kept none yet is reading for the first time: not news.
     */
    fun keepStored(childId: String, profile: UserProfile): Boolean {
        val kept = keeper.character(childId)
        val stored = KidPicture.characterNamed(profile.character)?.name?.takeIf { it != kept }
        stored?.let { keeper.keepCharacter(childId, it) }
        KidPicture.colourNamed(profile.colour)?.name
            ?.takeIf { it != keeper.colour(childId) }?.let { keeper.keepColour(childId, it) }
        return stored != null && kept != null
    }
}

/** "My picture": the child's choice is kept here and stored for the parents' app. */
@HiltViewModel
class KidPictureViewModel @Inject constructor(
    @ApplicationContext context: Context,
    childRepository: ChildRepository,
) : ViewModel() {
    private val choice = KidLookChoice(childRepository, KidPicture.keeper(context))

    // A choice that could not be stored still shows on this phone, as it did before it was shared.
    fun pick(childId: String, character: ChildCharacter) {
        viewModelScope.launch { choice.pickCharacter(childId, character) }
    }

    fun pickColour(childId: String, colour: ChildColor) {
        viewModelScope.launch { choice.pickColour(childId, colour) }
    }

    /** What is stored for the child has arrived or changed: this phone's copy follows it. True when a parent changed the character. */
    fun stored(childId: String, profile: UserProfile): Boolean = choice.keepStored(childId, profile)
}
