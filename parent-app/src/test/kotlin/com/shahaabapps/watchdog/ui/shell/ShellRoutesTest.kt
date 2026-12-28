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
    fun `Home and a child's page count as home, other screens do not`() {
        assertTrue(isHomeRoute("home"))
        assertTrue(isHomeRoute("overview/{childId}"))
        assertFalse(isHomeRoute("map/{childId}"))
        assertFalse(isHomeRoute("settings"))
    }
}
