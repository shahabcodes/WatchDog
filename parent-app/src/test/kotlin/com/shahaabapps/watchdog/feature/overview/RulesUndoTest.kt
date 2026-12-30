package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.watchdog.feature.home.FocusKind
import com.shahaabapps.watchdog.feature.home.FocusNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Undo on Rules is offered only where taking the change back takes no protection away. */
class RulesUndoTest {

    private val strict = ProtectionSettings(
        uninstallBlocked = true,
        lockSettings = true,
        blockNewApps = true,
        newAppsBlocked = true,
        multiWindowBlock = MultiWindowBlock.ALWAYS,
    )

    @Test
    fun switchingThePinOrTheLockOffCanBeUndone() {
        assertTrue(canUndoProtection(strict, strict.copy(uninstallBlocked = false), newPin = false))
        assertTrue(canUndoProtection(strict, strict.copy(lockSettings = false), newPin = false))
    }

    @Test
    fun switchingThePinOrTheLockOnIsNeverUndoneFromTheNote() {
        val loose = strict.copy(uninstallBlocked = false, lockSettings = false)
        assertFalse("Undo would let anyone remove the app again", canUndoProtection(loose, loose.copy(uninstallBlocked = true), false))
        assertFalse("Undo would unlock the settings again", canUndoProtection(loose, loose.copy(lockSettings = true), false))
    }

    @Test
    fun aNewPinIsNeverUndone() {
        assertFalse(canUndoProtection(strict, strict.copy(uninstallBlocked = false), newPin = true))
        assertFalse(canUndoProtection(strict, strict, newPin = true))
    }

    @Test
    fun nothingChangedOffersNothing() {
        assertFalse(canUndoProtection(strict, strict, newPin = false))
    }

    @Test
    fun newAppsAndPopUpsAreUndoneOnlyTowardsTheStricterChoice() {
        val watched = strict.copy(newAppsBlocked = false)
        val open = strict.copy(blockNewApps = false)
        assertTrue(canUndoProtection(strict, watched, false))
        assertTrue(canUndoProtection(strict, open, false))
        assertTrue(canUndoProtection(watched, open, false))
        assertFalse(canUndoProtection(watched, strict, false))
        assertFalse(canUndoProtection(open, watched, false))
        assertTrue(canUndoProtection(strict, strict.copy(multiWindowBlock = MultiWindowBlock.FOCUS), false))
        assertTrue(canUndoProtection(strict, strict.copy(multiWindowBlock = MultiWindowBlock.OFF), false))
        assertFalse(canUndoProtection(strict.copy(multiWindowBlock = MultiWindowBlock.OFF), strict, false))
    }

    @Test
    fun aChangeThatLoosensOnePartAndTightensAnotherIsNotUndone() {
        val before = strict.copy(lockSettings = false)
        val after = strict.copy(uninstallBlocked = false)
        assertFalse(canUndoProtection(before, after, false))
    }

    @Test
    fun aKeptChoiceOfNewAppsDoesNotCountWhileNewAppsOpenRightAway() {
        // "Open right away" keeps the earlier choice underneath; the two are the same thing on the phone.
        val a = strict.copy(blockNewApps = false, newAppsBlocked = true)
        val b = strict.copy(blockNewApps = false, newAppsBlocked = false)
        assertTrue(undoKeepsProtection(a, b))
        assertTrue(undoKeepsProtection(b, a))
    }

    @Test
    fun undoWritesBackOnlyWhatChanged() {
        val after = strict.copy(uninstallBlocked = false)
        // Since then another parent allowed pop-ups: that stays.
        val now = after.copy(multiWindowBlock = MultiWindowBlock.OFF)
        val back = protectionPutBack(now, strict, after)
        assertTrue(back.uninstallBlocked)
        assertEquals(MultiWindowBlock.OFF, back.multiWindowBlock)
        assertEquals(now.copy(uninstallBlocked = true), back)
    }

    @Test
    fun onlyTheDownloadedFilesGuardSwitchedOffIsUndone() {
        val on = InstallGuard(enabled = true, allowlist = true, packages = listOf("a"))
        assertTrue(guardUndoable(on, on.copy(enabled = false)))
        assertFalse("switching it on is not undone", guardUndoable(on.copy(enabled = false), on))
        assertFalse(guardUndoable(on, on.copy(allowlist = false)))
        assertFalse(guardUndoable(on, on.copy(packages = emptyList())))
        assertFalse(guardUndoable(on, on.copy(enabled = false, packages = emptyList())))
    }

    @Test
    fun aChildWithNoLimitsIsToldSoOnlyOnceTheirRulesAreRead() {
        val none = ChildSummary(apps = emptyList(), leftMinutes = 0, focus = null)
        val some = ChildSummary(apps = listOf(LimitedApp("a", "A", null, 10)), leftMinutes = 10, focus = null)
        assertFalse("not before the rules have been read", noLimitsYet(null, null))
        assertTrue(noLimitsYet(none, null))
        assertFalse(noLimitsYet(some, null))
        assertFalse("bedtime is what counts right now", noLimitsYet(none, FocusNow(FocusKind.BEDTIME, 420)))
    }
}
