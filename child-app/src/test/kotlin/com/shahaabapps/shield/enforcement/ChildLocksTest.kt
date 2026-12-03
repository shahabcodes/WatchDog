package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ChildLocksTest {

    private val tiktok = "com.zhiliaoapp.musically"

    @Test
    fun `a block added on the phone blocks an app the parent allows`() {
        val rules = ChildLocks.applyToRules(emptyList(), listOf(ChildLock(kind = ChildLockKind.APP_BLOCK, packageName = tiktok, appLabel = "TikTok")))
        assertTrue(rules.single().blocked)
        assertEquals("TikTok", rules.single().appLabel)
    }

    @Test
    fun `the lower daily limit wins, whoever set it`() {
        val parent = listOf(AppRule(packageName = tiktok, dailyLimitMinutes = 30))
        val looser = ChildLock(kind = ChildLockKind.APP_LIMIT, packageName = tiktok, dailyLimitMinutes = 90)
        val tighter = ChildLock(kind = ChildLockKind.APP_LIMIT, packageName = tiktok, dailyLimitMinutes = 15)
        assertEquals(30, ChildLocks.applyToRules(parent, listOf(looser)).single().dailyLimitMinutes)
        assertEquals(15, ChildLocks.applyToRules(parent, listOf(tighter)).single().dailyLimitMinutes)
    }

    @Test
    fun `a phone lock never lifts the parent's block or hours`() {
        val parent = listOf(AppRule(packageName = tiktok, blocked = true, schedule = listOf(TimeWindow(600, 700)), updatedAtMillis = 5))
        val merged = ChildLocks.applyToRules(parent, listOf(ChildLock(kind = ChildLockKind.APP_LIMIT, packageName = tiktok, dailyLimitMinutes = 60)))
        val r = merged.single()
        assertTrue(r.blocked)
        assertEquals(parent.single().schedule, r.schedule)
    }

    @Test
    fun `a new lock voids an older approval`() {
        val parent = listOf(AppRule(packageName = tiktok, updatedAtMillis = 100))
        val r = ChildLocks.applyToRules(parent, listOf(ChildLock(kind = ChildLockKind.APP_BLOCK, packageName = tiktok, createdAtMillis = 500)))
        assertEquals(500L, r.single().updatedAtMillis)
    }

    @Test
    fun `blocked hours added on the phone block the app then`() {
        val window = TimeWindow(startMinuteOfDay = 16 * 60, endMinuteOfDay = 18 * 60)
        val rule = ChildLocks.applyToRules(emptyList(), listOf(ChildLock(kind = ChildLockKind.APP_HOURS, packageName = tiktok, window = window))).single()
        fun at(hour: Int) = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0) }
        assertTrue(RuleEvaluator.evaluate(rule, 0, at(17)).block)
        assertFalse(RuleEvaluator.evaluate(rule, 0, at(19)).block)
    }

    @Test
    fun `quiet time runs alongside bedtime`() {
        val focus = ChildLocks.applyToFocus(
            FocusSettings(),
            listOf(ChildLock(kind = ChildLockKind.QUIET_TIME, window = TimeWindow(startMinuteOfDay = 13 * 60, endMinuteOfDay = 14 * 60))),
        )
        assertTrue(focus.anyActiveAt(13 * 60 + 30, 3))
        assertFalse(focus.anyActiveAt(15 * 60, 3))
    }

    @Test
    fun `install blocks apply in every parent mode`() {
        val lock = listOf(ChildLock(kind = ChildLockKind.INSTALL_BLOCK, packageName = tiktok))
        assertTrue(ChildLocks.applyToGuard(InstallGuard(), lock).blocks(tiktok))
        assertTrue(ChildLocks.applyToGuard(InstallGuard(enabled = true, packages = listOf("a.b")), lock).let { it.blocks(tiktok) && it.blocks("a.b") })
        // Allow-only mode: the parent allowed it, the phone takes it back off.
        val allow = ChildLocks.applyToGuard(InstallGuard(enabled = true, allowlist = true, packages = listOf(tiktok, "a.b")), lock)
        assertTrue(allow.blocks(tiktok))
        assertFalse(allow.blocks("a.b"))
    }

    @Test
    fun `protection switches only turn on`() {
        val parent = ProtectionSettings(uninstallBlocked = false, lockSettings = true, multiWindowBlock = MultiWindowBlock.FOCUS, blockNewApps = false)
        val p = ChildLocks.applyToProtection(
            parent,
            listOf(
                ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.PREVENT_UNINSTALL),
                ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.BLOCK_POPUPS),
                ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.BLOCK_NEW_APPS),
            ),
        )
        assertTrue(p.uninstallBlocked && p.lockSettings && p.blockNewApps && p.newAppsBlocked)
        assertEquals(MultiWindowBlock.ALWAYS, p.multiWindowBlock)
        assertEquals(parent, ChildLocks.applyToProtection(parent, emptyList()))
    }
}
