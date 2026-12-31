package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each page of "Make my own rule" saves. These must not change with its looks. */
class OwnRuleDraftsTest {

    private val nothingOn = ProtectionSettings(blockNewApps = false)
    private val app = InstalledApp(packageName = "com.a", label = "Alpha")
    private val unnamed = InstalledApp(packageName = "com.b")
    private val window = hoursWindow(16 * 60, 18 * 60, setOf(1, 2))

    @Test
    fun `each page saves its own kind with only what was chosen`() {
        assertEquals(
            ChildLock(kind = ChildLockKind.APP_LIMIT, packageName = "com.a", appLabel = "Alpha", dailyLimitMinutes = 45),
            limitDraft(app, 45),
        )
        assertEquals(
            ChildLock(kind = ChildLockKind.APP_SUPERVISE, packageName = "com.a", appLabel = "Alpha", watchEverySeconds = 30),
            screenshotsDraft(app, 30),
        )
        assertEquals(
            ChildLock(
                kind = ChildLockKind.APP_CHECK_PICTURES,
                packageName = "com.a",
                appLabel = "Alpha",
                pictureLevel = 1,
                holdMinutes = 5,
            ),
            picturesDraft(app, 1, 5),
        )
        assertEquals(
            ChildLock(kind = ChildLockKind.QUIET_TIME, window = window, focusName = FocusName.SCHOOL),
            quietDraft(window, FocusName.SCHOOL),
        )
        assertEquals(
            ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.BLOCK_POPUPS),
            protectionDraft(ProtectionLock.BLOCK_POPUPS),
        )
    }

    @Test
    fun `set hours are saved as they always were`() {
        listOf(ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS).forEach { kind ->
            assertEquals(
                ChildLock(kind = kind, packageName = "com.a", appLabel = "Alpha", window = window, focusName = FocusName.BEDTIME),
                hoursDraft(kind, app, window),
            )
        }
    }

    @Test
    fun `an app with no name is saved by its package where nothing is set`() {
        assertEquals(
            ChildLock(kind = ChildLockKind.APP_BLOCK, packageName = "com.b", appLabel = "com.b"),
            plainDraft(ChildLockKind.APP_BLOCK, unnamed),
        )
        assertEquals("", limitDraft(unnamed, 15).appLabel)
    }

    @Test
    fun `the list still offers every kind of rule`() {
        val offered = ownRuleChoices(nothingOn, emptyList()).map { it.kind }.toSet()
        // The two kinds of set hours share a line; its page asks which.
        assertEquals(ChildLockKind.entries.toSet() - ChildLockKind.APP_HOURS, offered)
    }

    @Test
    fun `every protection is on the list or on its page`() {
        val direct = ownRuleChoices(nothingOn, emptyList()).mapNotNull { it.protection }
        assertEquals(ProtectionLock.entries.toSet(), (direct + otherProtections(nothingOn, emptyList())).toSet())
    }

    @Test
    fun `what is already on is not offered`() {
        val popupsOff = nothingOn.copy(multiWindowBlock = MultiWindowBlock.ALWAYS)
        assertTrue(ownRuleChoices(popupsOff, emptyList()).none { it.protection != null })
        val installs = listOf(ChildLock(kind = ChildLockKind.INSTALL_ALL))
        assertFalse(ChildLockKind.INSTALL_ALL in ownRuleChoices(nothingOn, installs).map { it.kind })
    }

    @Test
    fun `the time a day rests only on the times that can be chosen`() {
        assertEquals(15, limitAt(0f))
        assertEquals(60, limitAt(0.34f))
        assertEquals(180, limitAt(1f))
        assertTrue((0..100).all { limitAt(it / 100f) in LIMIT_CHOICES })
    }

    @Test
    fun `a time steps round midnight`() {
        assertEquals(23 * 60 + 45, steppedMinute(0, -15))
        assertEquals(0, steppedMinute(23 * 60 + 45, 15))
        assertEquals(1, steppedMinute(16 * 60 + 1, -16 * 60))
    }
}
