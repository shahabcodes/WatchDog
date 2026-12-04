package com.shahaabapps.watchdog.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellRoutesTest {

    @Test
    fun `tab and child of a tab route`() {
        assertEquals("screentime", tabOfRoute("screentime/kid1"))
        assertEquals("kid1", childOfRoute("screentime/kid1"))
        assertEquals("screentime", tabOfRoute("screentime/kid1?app=com.yt"))
        assertEquals("kid1", childOfRoute("screentime/kid1?app=com.yt"))
        assertEquals("overview", tabOfRoute("overview/kid2"))
    }

    @Test
    fun `screen of a route drops its arguments`() {
        assertEquals("alerts", screenOfRoute("alerts/{childId}?requestId={requestId}&action={action}"))
        assertEquals("guide", screenOfRoute("guide?tour={tour}"))
        assertEquals("settings", screenOfRoute("settings"))
        assertEquals("map", screenOfRoute("map/{childId}"))
        assertNull(screenOfRoute(null))
    }

    @Test
    fun `a tab saved for the same child is restored`() {
        val saved = mapOf("map" to "kid1", "screentime" to "kid2")
        assertTrue(restoresSavedTab("map/kid1", saved))
        assertTrue(restoresSavedTab("screentime/kid2", saved))
    }

    @Test
    fun `a tab saved for another child is not restored`() {
        val saved = mapOf("map" to "kid1")
        assertFalse(restoresSavedTab("map/kid2", saved))
        assertFalse(restoresSavedTab("screentime/kid1", saved))
    }

    @Test
    fun `Home and routes with arguments are never restored`() {
        val saved = mapOf("overview" to "kid1", "screentime" to "kid1")
        assertFalse(restoresSavedTab("overview/kid1", saved))
        assertFalse(restoresSavedTab("screentime/kid1?app=com.yt", saved))
    }
}
