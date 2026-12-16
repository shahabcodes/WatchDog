package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.firebase.childlock.FirebaseChildLockRepository
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.FocusName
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
        val rules = ChildLocks.applyToRules(
            emptyList(),
            listOf(ChildLock(kind = ChildLockKind.APP_BLOCK, packageName = tiktok, appLabel = "TikTok")),
        )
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
        val merged = ChildLocks.applyToRules(
            parent,
            listOf(ChildLock(kind = ChildLockKind.APP_LIMIT, packageName = tiktok, dailyLimitMinutes = 60)),
        )
        val r = merged.single()
        assertTrue(r.blocked)
        assertEquals(parent.single().schedule, r.schedule)
    }

    @Test
    fun `a new lock voids an older approval`() {
        val parent = listOf(AppRule(packageName = tiktok, updatedAtMillis = 100))
        val r = ChildLocks.applyToRules(
            parent,
            listOf(ChildLock(kind = ChildLockKind.APP_BLOCK, packageName = tiktok, createdAtMillis = 500)),
        )
        assertEquals(500L, r.single().updatedAtMillis)
    }

    @Test
    fun `blocked hours added on the phone block the app then`() {
        val window = TimeWindow(startMinuteOfDay = 16 * 60, endMinuteOfDay = 18 * 60)
        val rule = ChildLocks.applyToRules(
            emptyList(),
            listOf(ChildLock(kind = ChildLockKind.APP_HOURS, packageName = tiktok, window = window)),
        ).single()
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
        val guard = ChildLocks.applyToGuard(InstallGuard(enabled = true, packages = listOf("a.b")), lock)
        assertTrue(guard.blocks(tiktok) && guard.blocks("a.b"))
        // Allow-only mode: the parent allowed it, the phone takes it back off.
        val allow = ChildLocks.applyToGuard(InstallGuard(enabled = true, allowlist = true, packages = listOf(tiktok, "a.b")), lock)
        assertTrue(allow.blocks(tiktok))
        assertFalse(allow.blocks("a.b"))
    }

    @Test
    fun `protection switches only turn on`() {
        val parent = ProtectionSettings(
            uninstallBlocked = false,
            lockSettings = true,
            multiWindowBlock = MultiWindowBlock.FOCUS,
            blockNewApps = false,
        )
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

    @Test
    fun `allowed hours added on the phone close the app outside them`() {
        val window = TimeWindow(startMinuteOfDay = 18 * 60, endMinuteOfDay = 20 * 60)
        val rule = ChildLocks.applyToRules(
            emptyList(),
            listOf(ChildLock(kind = ChildLockKind.APP_ALLOWED_HOURS, packageName = tiktok, window = window)),
        ).single()
        fun at(hour: Int) = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0) }
        assertFalse(RuleEvaluator.evaluate(rule, 0, at(19)).block)
        assertTrue(RuleEvaluator.evaluate(rule, 0, at(10)).block)
    }

    @Test
    fun `a floating player lock switches it off and keeps the app open`() {
        val lock = ChildLock(kind = ChildLockKind.APP_NO_FLOATING, packageName = tiktok)
        val rule = ChildLocks.applyToRules(listOf(AppRule(packageName = tiktok)), listOf(lock)).single()
        assertTrue(rule.noFloating)
        assertFalse(rule.blocked)
        assertFalse(RuleEvaluator.evaluate(rule, 0, Calendar.getInstance()).block)
        assertTrue(ChildLocks.applyToRules(emptyList(), listOf(lock)).single().noFloating)
    }

    @Test
    fun `a check pictures lock turns the check on and keeps the app open`() {
        val lock = ChildLock(kind = ChildLockKind.APP_CHECK_PICTURES, packageName = tiktok)
        val rule = ChildLocks.applyToRules(listOf(AppRule(packageName = tiktok)), listOf(lock)).single()
        assertTrue(rule.checkPictures)
        // The stricter level and the longer closed time win, whoever set them.
        val parent = AppRule(packageName = tiktok, checkPictures = true, pictureLevel = 1, pictureHoldMinutes = 30)
        val both = ChildLocks.applyToRules(listOf(parent), listOf(lock.copy(pictureLevel = 2, holdMinutes = 5))).single()
        assertEquals(2 to 30, both.pictureLevel to both.pictureHoldMinutes)
        assertFalse(rule.blocked)
        assertFalse(rule.noFloating)
    }

    @Test
    fun `the more frequent supervision wins`() {
        val lock = ChildLock(kind = ChildLockKind.APP_SUPERVISE, packageName = tiktok, watchEverySeconds = 60)
        assertEquals(60, ChildLocks.applyToRules(emptyList(), listOf(lock)).single().watchEverySeconds)
        assertEquals(
            15,
            ChildLocks.applyToRules(listOf(AppRule(packageName = tiktok, watchEverySeconds = 15)), listOf(lock)).single().watchEverySeconds,
        )
        val rules = ChildLocks.applyToRules(listOf(AppRule(packageName = tiktok, watchEverySeconds = 300)), listOf(lock))
        assertEquals(60, rules.single().watchEverySeconds)
    }

    @Test
    fun `blocking all sideloads keeps only what the parent allowed`() {
        val all = listOf(ChildLock(kind = ChildLockKind.INSTALL_ALL))
        assertTrue(ChildLocks.applyToGuard(InstallGuard(), all).blocks("any.app"))
        assertTrue(ChildLocks.applyToGuard(InstallGuard(enabled = true, packages = listOf("a.b")), all).blocks("c.d"))
        val allow = ChildLocks.applyToGuard(InstallGuard(enabled = true, allowlist = true, packages = listOf("a.b")), all)
        assertFalse(allow.blocks("a.b"))
        assertTrue(allow.blocks("c.d"))
    }

    @Test
    fun `a school time added on the phone counts as school`() {
        val focus = ChildLocks.applyToFocus(
            FocusSettings(),
            listOf(ChildLock(kind = ChildLockKind.QUIET_TIME, focusName = FocusName.SCHOOL, window = TimeWindow(9 * 60, 12 * 60))),
        )
        assertEquals(1, focus.schoolTimes.size)
        assertTrue(focus.quietTimes.isEmpty())
        assertTrue(focus.anyActiveAt(10 * 60, 2))
    }

    @Test
    fun `the gentler protection levels never lower the parent's`() {
        val focusOnly = ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.BLOCK_POPUPS_FOCUS)
        val supervise = ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.SUPERVISE_NEW_APPS)
        val strict = ProtectionSettings(multiWindowBlock = MultiWindowBlock.ALWAYS, blockNewApps = true, newAppsBlocked = true)
        assertEquals(strict, ChildLocks.applyToProtection(strict, listOf(focusOnly, supervise)))
        val open = ChildLocks.applyToProtection(ProtectionSettings(blockNewApps = false), listOf(focusOnly, supervise))
        assertEquals(MultiWindowBlock.FOCUS, open.multiWindowBlock)
        assertTrue(open.blockNewApps)
        assertFalse(open.newAppsBlocked)
    }

    @Test
    fun `every kind survives being saved and read back`() {
        ChildLockKind.entries.forEach { kind ->
            val lock = ChildLock(
                id = "x", kind = kind, createdAtMillis = 7, packageName = tiktok, appLabel = "TikTok", dailyLimitMinutes = 30,
                window = TimeWindow(60, 120, setOf(1, 3)), protection = ProtectionLock.SUPERVISE_NEW_APPS,
                focusName = FocusName.SCHOOL, watchEverySeconds = 15,
            )
            val json = FirebaseChildLockRepository.encode(lock)
            assertEquals(
                lock,
                FirebaseChildLockRepository.decode("x", org.json.JSONObject(json.toString()), 7),
            )
        }
    }

    @Test
    fun `a private browsing lock closes hidden screens and keeps the app open`() {
        val lock = ChildLock(kind = ChildLockKind.APP_NO_HIDDEN, packageName = tiktok)
        val rule = ChildLocks.applyToRules(emptyList(), listOf(lock)).single()
        assertTrue(rule.closeWhenHidden)
        assertFalse(rule.blocked || rule.checkPictures)
    }

    @Test
    fun `repeats for one app are one row showing the stricter, and a weaker one is not added`() {
        val first = ChildLock(id = "a", kind = ChildLockKind.APP_CHECK_PICTURES, packageName = tiktok, createdAtMillis = 1)
        val second = first.copy(id = "b", pictureLevel = 1, holdMinutes = 5, createdAtMillis = 2)
        val other = first.copy(id = "c", packageName = "com.example.other")
        val rows = ChildLocks.rows(listOf(first, second, other))
        assertEquals(listOf(listOf("a", "b"), listOf("c")), rows.map { it.ids })
        assertEquals(Triple(1, 5, 2L), rows.first().lock.let { Triple(it.pictureLevel, it.holdMinutes, it.createdAtMillis) })
        // The same or a weaker one changes nothing; a stricter one does.
        assertTrue(ChildLocks.covered(first.copy(id = ""), listOf(first, second)))
        assertTrue(ChildLocks.covered(second.copy(id = ""), listOf(first, second)))
        assertFalse(ChildLocks.covered(second.copy(id = "", pictureLevel = 2), listOf(first, second)))
        assertFalse(ChildLocks.covered(first.copy(id = "", packageName = "com.example.new"), listOf(first, second)))
        // Limits: the lower one shows. Hours add up, so different hours stay apart.
        val limits = listOf(60, 30).mapIndexed { i, m ->
            ChildLock(id = "l$i", kind = ChildLockKind.APP_LIMIT, packageName = tiktok, dailyLimitMinutes = m)
        }
        assertEquals(30, ChildLocks.rows(limits).single().lock.dailyLimitMinutes)
        val hours = listOf(60, 120).mapIndexed { i, start ->
            ChildLock(id = "h$i", kind = ChildLockKind.APP_HOURS, packageName = tiktok, window = TimeWindow(start, start + 60))
        }
        assertEquals(2, ChildLocks.rows(hours).size)
        assertTrue(ChildLocks.covered(hours.first().copy(id = ""), hours))
    }
}
