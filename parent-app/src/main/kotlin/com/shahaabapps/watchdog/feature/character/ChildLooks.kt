package com.shahaabapps.watchdog.feature.character

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.feature.kids.KidView
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/*
 * A child's character and colour as both apps draw them. The stored choice (the child's own in
 * Okiddo Kids, or a parent's on the picture page) comes first; a child with none stored is drawn
 * as before: the character picked on this phone, else the one for their place in the family, and
 * the colour for their place in the family. Only a picture: no rule reads it.
 */

/** The character stored for [kid], from the first of their devices that has one this app knows; null when none has. */
internal fun storedCharacter(kid: KidView): ChildCharacter? =
    kid.phones.firstNotNullOfOrNull { phone -> ChildCharacter.entries.firstOrNull { it.name == phone.profile.character } }

/** The colour stored for [kid], from the first of their devices that has one this app knows; null when none has. */
internal fun storedColour(kid: KidView): ChildColor? =
    kid.phones.firstNotNullOfOrNull { phone -> ChildColor.entries.firstOrNull { it.name == phone.profile.colour } }

/** Each child's character by their key: the stored one, else this phone's own pick in [picked], else by their place. */
internal fun childCharactersOf(kids: List<KidView>, picked: Map<String, ChildCharacter>): Map<String, ChildCharacter> =
    kids.mapIndexed { i, kid -> kid.key to (storedCharacter(kid) ?: picked[kid.key] ?: ChildCharacter.at(i)) }.toMap()

/** Each child's colour by their key: the stored one, else by their place in the family. */
internal fun childColoursOf(kids: List<KidView>): Map<String, ChildColor> =
    kids.mapIndexed { i, kid -> kid.key to (storedColour(kid) ?: ChildColor.at(i)) }.toMap()

/**
 * Stores [character] and / or [colour] (a null one is left as it is) on every device in [phoneIds],
 * all the devices of one child, so each shows the same. True when every device took it.
 */
internal suspend fun saveChildLook(
    repository: ChildRepository,
    phoneIds: List<String>,
    character: ChildCharacter?,
    colour: ChildColor?,
): Boolean = coroutineScope {
    // Side by side: a device that is slow to answer does not hold the others back.
    phoneIds.distinct()
        .map { id -> async { repository.setChildLook(id, character?.name, colour?.name) } }
        .awaitAll()
        .all { it is AppResult.Success }
}
