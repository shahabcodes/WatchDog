package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddRestrictionLogicTest {

    private val nothingOn = ProtectionSettings(blockNewApps = false)
    private val everythingOn = ProtectionSettings(
        uninstallBlocked = true,
        lockSettings = true,
        multiWindowBlock = MultiWindowBlock.ALWAYS,
        blockNewApps = true,
        newAppsBlocked = true,
    )

    @Test
    fun `only app restrictions pick an app first`() {
        listOf(
            ChildLockKind.APP_BLOCK, ChildLockKind.APP_LIMIT, ChildLockKind.APP_HOURS,
            ChildLockKind.APP_ALLOWED_HOURS, ChildLockKind.APP_SUPERVISE, ChildLockKind.INSTALL_BLOCK,
            ChildLockKind.APP_NO_FLOATING, ChildLockKind.APP_CHECK_PICTURES,
        ).forEach { assertTrue(it.name, it.needsApp()) }
        listOf(ChildLockKind.QUIET_TIME, ChildLockKind.PROTECTION, ChildLockKind.INSTALL_ALL, null)
            .forEach { assertFalse(it?.name ?: "null", it.needsApp()) }
    }

    @Test
    fun `every protection is offered while none is on`() {
        assertEquals(ProtectionLock.entries.toList(), protectionChoices(nothingOn, emptyList()))
    }

    @Test
    fun `protections already on or added here are not offered`() {
        assertEquals(emptyList<ProtectionLock>(), protectionChoices(everythingOn, emptyList()))
        val added = listOf(ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.PREVENT_UNINSTALL))
        assertFalse(ProtectionLock.PREVENT_UNINSTALL in protectionChoices(nothingOn, added))
    }

    @Test
    fun `pop-ups during focus is only offered while pop-ups are fully off`() {
        val focus = nothingOn.copy(multiWindowBlock = MultiWindowBlock.FOCUS)
        val choices = protectionChoices(focus, emptyList())
        assertTrue(ProtectionLock.BLOCK_POPUPS in choices)
        assertFalse(ProtectionLock.BLOCK_POPUPS_FOCUS in choices)
    }

    @Test
    fun `supervised new apps can still be made blocked`() {
        val supervised = nothingOn.copy(blockNewApps = true, newAppsBlocked = false)
        val choices = protectionChoices(supervised, emptyList())
        assertTrue(ProtectionLock.BLOCK_NEW_APPS in choices)
        assertFalse(ProtectionLock.SUPERVISE_NEW_APPS in choices)
    }

    @Test
    fun `all sections show while there is something to add`() {
        val groups = kindGroups(nothingOn, emptyList())
        assertEquals(listOf("Apps", "Rest times", "Apps from downloaded files", "This phone"), groups.map { it.first })
        assertEquals(8, groups[0].second.size)
        assertEquals(
            listOf(ChildLockKind.INSTALL_ALL, ChildLockKind.INSTALL_BLOCK),
            groups[2].second.map { it.first },
        )
    }

    @Test
    fun `stopping new apps is offered once, and protection goes when all is on`() {
        val locks = listOf(ChildLock(kind = ChildLockKind.INSTALL_ALL))
        val groups = kindGroups(everythingOn, locks)
        assertEquals(listOf("Apps", "Rest times", "Apps from downloaded files"), groups.map { it.first })
        assertEquals(listOf(ChildLockKind.INSTALL_BLOCK), groups[2].second.map { it.first })
    }

    @Test
    fun `app search matches name or package, ignoring case and spaces`() {
        val apps = listOf(
            InstalledApp(packageName = "com.google.android.youtube", label = "YouTube"),
            InstalledApp(packageName = "com.whatsapp", label = "WhatsApp"),
        )
        assertEquals(apps, matchingApps(apps, ""))
        assertEquals(apps, matchingApps(apps, "  "))
        assertEquals(listOf(apps[0]), matchingApps(apps, " youtube "))
        assertEquals(listOf(apps[1]), matchingApps(apps, "com.whats"))
        assertEquals(emptyList<InstalledApp>(), matchingApps(apps, "tiktok"))
    }

    @Test
    fun `hours ending at midnight run to the end of the day`() {
        val days = setOf(1, 2)
        val window = hoursWindow(21 * 60, 0, days)
        assertEquals(21 * 60, window.startMinuteOfDay)
        assertEquals(1440, window.endMinuteOfDay)
        assertEquals(days, window.daysOfWeek)
        assertEquals(18 * 60, hoursWindow(16 * 60, 18 * 60, days).endMinuteOfDay)
    }
}
