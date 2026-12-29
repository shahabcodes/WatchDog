package com.shahaabapps.core.ui.components

/**
 * The grown-up a parent's account is drawn as when they are shown alone: on their own Family page in
 * Okiddo (where they come first) and on Okiddo Kids when they ask something of the child's phone.
 * Nobody chooses it and none is stored: it follows from the account id, so it is the same on every
 * phone, every time.
 */
fun grownUpCharacterOf(uid: String): GrownUpCharacter {
    val all = GrownUpCharacter.entries
    return all[uid.hashCode().mod(all.size)]
}

/**
 * The grown-up each parent is drawn as when several are shown together, in the order of [uids].
 * Each starts from [grownUpCharacterOf]; two parents whose accounts lead to the same one are told
 * apart: the later one takes the next that is free. With more parents than characters some are shared.
 */
fun grownUpCharactersOf(uids: List<String>): List<GrownUpCharacter> {
    val all = GrownUpCharacter.entries
    val taken = mutableSetOf<GrownUpCharacter>()
    return uids.map { uid ->
        val own = grownUpCharacterOf(uid).ordinal
        val pick = all.indices.map { all[(own + it) % all.size] }.firstOrNull { it !in taken } ?: all[own]
        taken += pick
        pick
    }
}
