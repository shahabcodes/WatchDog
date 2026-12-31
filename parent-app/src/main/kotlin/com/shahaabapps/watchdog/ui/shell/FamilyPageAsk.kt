package com.shahaabapps.watchdog.ui.shell

/**
 * The face or "Name and picture" on a child's page: the next Family page should open on that child.
 * Asked just before Family is opened, and taken once by it.
 */
internal object FamilyPageAsk {
    @Volatile
    private var asked: String? = null

    fun ask(childId: String) {
        asked = childId
    }

    fun take(): String? = asked.also { asked = null }
}
