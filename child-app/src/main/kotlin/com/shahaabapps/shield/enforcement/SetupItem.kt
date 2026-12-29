package com.shahaabapps.shield.enforcement

/**
 * One line of the Protection setup list. This is only what is drawn: the check
 * and what its button does stay in the file that owns that permission.
 */
class SetupItem(
    val title: String,
    val reason: String?,
    /** Whether the check passes now. Null when nothing can tell: drawn neutral, never as off. */
    val on: Boolean?,
    /** The row's button. Null draws none, or "Why" when the row is on and has a [why]. */
    val action: SetupAction? = null,
    /** The explanation already shown elsewhere for this permission, if there is one. */
    val why: SetupWhy? = null,
    /** False for a nice-to-have: it is not one of the steps Home and the parent count. */
    val counted: Boolean = true,
)

class SetupAction(val label: String, val run: () -> Unit)

class SetupWhy(val title: String, val body: String)
