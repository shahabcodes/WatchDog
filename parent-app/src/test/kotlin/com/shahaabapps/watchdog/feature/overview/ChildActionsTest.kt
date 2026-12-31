package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.watchdog.feature.home.FocusKind
import com.shahaabapps.watchdog.feature.home.FocusNow
import org.junit.Assert.assertEquals
import org.junit.Test

/** What letting go of Close apps on the child's figure does. */
class ChildActionsTest {
    private val none = GrantsNow(emptySet(), stayUp = false)
    private fun day(kind: FocusKind?) = ChildSummary(emptyList(), 0, kind?.let { FocusNow(it, 0) })

    @Test
    fun `open apps are closed, closed ones opened`() {
        assertEquals(CloseDrop.CLOSE, closeDrop(day(null), none, opens = false))
        assertEquals(CloseDrop.CLOSE, closeDrop(day(FocusKind.SCHOOL), none, opens = false))
        assertEquals(CloseDrop.OPEN, closeDrop(day(FocusKind.CLOSED), none, opens = true))
    }

    @Test
    fun `the sheet asks until it is known what closes the apps`() {
        assertEquals(CloseDrop.ASK, closeDrop(null, none, opens = false))
        assertEquals(CloseDrop.ASK, closeDrop(day(null), null, opens = false))
    }

    @Test
    fun `apps that changed while the action was carried are never opened or closed blindly`() {
        assertEquals(CloseDrop.ASK, closeDrop(day(FocusKind.CLOSED), none, opens = false))
        assertEquals(CloseDrop.ASK, closeDrop(day(null), none, opens = true))
    }

    @Test
    fun `bedtime asks, unless a parent opened it for an hour`() {
        assertEquals(CloseDrop.ASK, closeDrop(day(FocusKind.BEDTIME), none, opens = false))
        assertEquals(CloseDrop.CLOSE, closeDrop(day(FocusKind.BEDTIME), none.copy(stayUp = true), opens = false))
    }
}
