package com.shahaabapps.watchdog.ui.shell

import com.shahaabapps.core.firebase.child.ParentRemoval
import org.junit.Assert.assertEquals
import org.junit.Test

class ParentRemovalsTest {

    private fun removal(id: String, email: String) = ParentRemoval(id, email, "asker@example.com", expiresAtMillis = 1L)

    @Test
    fun `a parent waiting on several devices is named once`() {
        val adam = removal("a", "adam@example.com")
        val waiting = waitingParents(listOf(listOf(adam), emptyList(), listOf(adam, removal("b", "sara@example.com"))))
        assertEquals(listOf("adam@example.com", "sara@example.com"), waiting)
    }

    @Test
    fun `nobody waiting, or nobody with a name, says nothing`() {
        assertEquals(emptyList<String>(), waitingParents(listOf(emptyList(), emptyList())))
        assertEquals(emptyList<String>(), waitingParents(listOf(listOf(removal("a", "")))))
    }

    @Test
    fun `the wait said on the page is the one the server keeps`() {
        assertEquals(24, REMOVAL_WAIT_HOURS)
    }
}
