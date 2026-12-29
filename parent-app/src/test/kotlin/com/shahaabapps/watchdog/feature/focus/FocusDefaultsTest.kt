package com.shahaabapps.watchdog.feature.focus

import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.IsoDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusDefaultsTest {

    private val defaults = FocusSettings()

    @Test
    fun `window length crosses midnight`() {
        assertEquals(10 * 60, windowMinutes(FocusWindow(startMinute = 21 * 60, endMinute = 7 * 60)))
        assertEquals(7 * 60, windowMinutes(FocusWindow(startMinute = 8 * 60, endMinute = 15 * 60)))
        assertEquals(0, windowMinutes(FocusWindow(startMinute = 0, endMinute = 0)))
        assertEquals(24 * 60 - 1, windowMinutes(FocusWindow(startMinute = 1, endMinute = 0)))
    }

    @Test
    fun `switching on an unset bedtime fills 9 PM to 7 AM every day`() {
        val unset = FocusWindow(enabled = false, startMinute = 1, endMinute = 0, allowedPackages = setOf("a.b"))
        val on = switchedOn(unset, defaults.bedtime)
        assertTrue(on.enabled)
        assertEquals(21 * 60, on.startMinute)
        assertEquals(7 * 60, on.endMinute)
        assertEquals(IsoDays.ALL, on.days)
        assertEquals(setOf("a.b"), on.allowedPackages)
    }

    @Test
    fun `switching on an unset school window fills 8 AM to 3 PM on weekdays`() {
        val on = switchedOn(FocusWindow(), defaults.school)
        assertEquals(8 * 60, on.startMinute)
        assertEquals(15 * 60, on.endMinute)
        assertEquals(IsoDays.WEEKDAYS, on.days)
    }

    @Test
    fun `switching on a window set before keeps its times`() {
        val set = FocusWindow(enabled = false, startMinute = 20 * 60, endMinute = 6 * 60, days = setOf(1, 2))
        assertEquals(set.copy(enabled = true), switchedOn(set, defaults.bedtime))
    }

    @Test
    fun `long windows are flagged only when on`() {
        val long = FocusWindow(enabled = true, startMinute = 1, endMinute = 0)
        assertTrue(isLongWindow(long))
        assertFalse(isLongWindow(long.copy(enabled = false)))
        assertFalse(isLongWindow(defaults.bedtime.copy(enabled = true)))
    }

    @Test
    fun `a page that saves each touch still asks before hours that close most of the day`() {
        val long = FocusWindow(enabled = true, startMinute = 1, endMinute = 0)
        // Never said yes to on this visit, even when it was saved that way before the page opened.
        assertTrue(asksBeforeSaving(long, agreed = null))
        // Said yes to: a day or an app changed under the same hours is sent without asking again.
        assertFalse(asksBeforeSaving(long.copy(days = setOf(1, 2)), agreed = long))
        // Other long hours are asked about again.
        assertTrue(asksBeforeSaving(long.copy(startMinute = 2), agreed = long))
        // Ordinary hours, and a window that is off, are sent as they are.
        assertFalse(asksBeforeSaving(defaults.bedtime.copy(enabled = true), agreed = null))
        assertFalse(asksBeforeSaving(long.copy(enabled = false), agreed = null))
    }
}
