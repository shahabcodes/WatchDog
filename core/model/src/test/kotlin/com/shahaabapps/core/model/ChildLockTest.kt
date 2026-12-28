package com.shahaabapps.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildLockTest {

    private val evenings = TimeWindow(startMinuteOfDay = 21 * 60, endMinuteOfDay = 7 * 60, daysOfWeek = setOf(1, 2, 3, 4, 5))
    private val evening = "9:00 PM – 7:00 AM, weekdays"

    private fun lock(kind: ChildLockKind, app: String = "YouTube", pkg: String = "com.yt") =
        ChildLock(kind = kind, packageName = pkg, appLabel = app, window = evenings)

    // ---- describe ----

    @Test fun describesAppKinds() {
        assertEquals("Block YouTube" to "Always blocked", ChildLocks.describe(lock(ChildLockKind.APP_BLOCK)))
        assertEquals(
            "Limit YouTube" to "1 h 30 min a day",
            ChildLocks.describe(lock(ChildLockKind.APP_LIMIT).copy(dailyLimitMinutes = 90)),
        )
        assertEquals("Block YouTube at set hours" to evening, ChildLocks.describe(lock(ChildLockKind.APP_HOURS)))
        assertEquals("YouTube only at set hours" to "Open $evening", ChildLocks.describe(lock(ChildLockKind.APP_ALLOWED_HOURS)))
        assertEquals(
            "Supervise YouTube" to "Screenshots once a minute while it's used",
            ChildLocks.describe(lock(ChildLockKind.APP_SUPERVISE).copy(watchEverySeconds = 60)),
        )
    }

    @Test fun describeFallsBackToPackageName() =
        assertEquals("Block com.yt", ChildLocks.describe(lock(ChildLockKind.APP_BLOCK, app = "")).first)

    @Test fun describesQuietTimes() {
        val detail = "All apps pause except calls: $evening"
        val quiet = lock(ChildLockKind.QUIET_TIME)
        assertEquals("Quiet time" to detail, ChildLocks.describe(quiet))
        assertEquals("Bedtime" to detail, ChildLocks.describe(quiet.copy(focusName = FocusName.BEDTIME)))
        assertEquals("School" to detail, ChildLocks.describe(quiet.copy(focusName = FocusName.SCHOOL)))
    }

    @Test fun describesInstallKinds() {
        assertEquals(
            "Block installing YouTube" to "Not from outside the Play Store, updates included",
            ChildLocks.describe(lock(ChildLockKind.INSTALL_BLOCK)),
        )
        assertEquals(
            "Stop new apps from outside the Play Store" to "No app can be installed or updated from outside the Play Store",
            ChildLocks.describe(lock(ChildLockKind.INSTALL_ALL)),
        )
    }

    @Test fun describesEveryProtectionSwitch() {
        val titles = ProtectionLock.entries.associateWith {
            ChildLocks.describe(ChildLock(kind = ChildLockKind.PROTECTION, protection = it)).first
        }
        assertEquals("Prevent uninstall", titles[ProtectionLock.PREVENT_UNINSTALL])
        assertEquals("Lock Okiddo Kids' settings", titles[ProtectionLock.LOCK_SETTINGS])
        assertEquals("Block pop-up and split screen", titles[ProtectionLock.BLOCK_POPUPS])
        assertEquals("Block pop-up and split screen", titles[ProtectionLock.BLOCK_POPUPS_FOCUS])
        assertEquals("Block new apps", titles[ProtectionLock.BLOCK_NEW_APPS])
        assertEquals("Supervise new apps", titles[ProtectionLock.SUPERVISE_NEW_APPS])
        assertEquals(
            "During Bedtime and School",
            ChildLocks.describe(ChildLock(kind = ChildLockKind.PROTECTION, protection = ProtectionLock.BLOCK_POPUPS_FOCUS)).second,
        )
    }

    @Test fun everyKindHasATitleAndDetail() {
        ChildLockKind.entries.forEach { kind ->
            val (title, detail) = ChildLocks.describe(lock(kind))
            assertTrue(kind.name, title.isNotBlank() && detail.isNotBlank())
        }
    }

    // ---- labels ----

    @Test fun watchLabels() {
        assertEquals("every 5 min", ChildLocks.watchLabel(300))
        assertEquals("every 2 min", ChildLocks.watchLabel(120))
        assertEquals("once a minute", ChildLocks.watchLabel(119))
        assertEquals("once a minute", ChildLocks.watchLabel(60))
        assertEquals("2 a minute", ChildLocks.watchLabel(30))
        assertEquals("4 a minute", ChildLocks.watchLabel(15))
        assertEquals("60 a minute", ChildLocks.watchLabel(0))
        ChildLocks.WATCH_OPTIONS.forEach { assertTrue(ChildLocks.watchLabel(it).isNotBlank()) }
    }

    @Test fun minutesLabels() {
        assertEquals("0 min", ChildLocks.minutesLabel(0))
        assertEquals("45 min", ChildLocks.minutesLabel(45))
        assertEquals("1 h", ChildLocks.minutesLabel(60))
        assertEquals("2 h", ChildLocks.minutesLabel(120))
        assertEquals("1 h 30 min", ChildLocks.minutesLabel(90))
    }

    @Test fun clockLabels() {
        assertEquals("12:00 AM", ChildLocks.clock(0))
        assertEquals("10:15 AM", ChildLocks.clock(10 * 60 + 15))
        assertEquals("12:00 PM", ChildLocks.clock(12 * 60))
        assertEquals("1:05 PM", ChildLocks.clock(13 * 60 + 5))
        assertEquals("11:59 PM", ChildLocks.clock(1439))
        assertEquals("12:00 AM", ChildLocks.clock(1440))
    }

    @Test fun daysLabels() {
        assertEquals("every day", ChildLocks.daysLabel(setOf(1, 2, 3, 4, 5, 6, 7)))
        assertEquals("weekdays", ChildLocks.daysLabel(setOf(5, 4, 3, 2, 1)))
        assertEquals("weekends", ChildLocks.daysLabel(setOf(6, 7)))
        assertEquals("Mon, Wed", ChildLocks.daysLabel(setOf(3, 1)))
        assertEquals("Mon, Sun", ChildLocks.daysLabel(setOf(7, 1)))
        assertEquals("", ChildLocks.daysLabel(emptySet()))
    }

    // ---- name lookups ----

    @Test fun nameLookups() {
        assertEquals(FocusName.SCHOOL, FocusName.of("SCHOOL"))
        assertEquals(FocusName.QUIET, FocusName.of("nope"))
        assertEquals(FocusName.QUIET, FocusName.of(null))
        assertEquals(ChildLockKind.APP_LIMIT, ChildLockKind.of("APP_LIMIT"))
        assertNull(ChildLockKind.of("app_limit"))
        assertNull(ChildLockKind.of(null))
        assertEquals(ProtectionLock.BLOCK_POPUPS, ProtectionLock.of("BLOCK_POPUPS"))
        assertNull(ProtectionLock.of("?"))
    }

    // ---- applyToRules ----

    @Test fun noAppLocksLeavesRulesAlone() {
        val rules = listOf(AppRule(packageName = "a"))
        assertSame(rules, ChildLocks.applyToRules(rules, emptyList()))
        // Non-app kinds and app kinds without a package don't count.
        assertSame(
            rules,
            ChildLocks.applyToRules(rules, listOf(ChildLock(kind = ChildLockKind.QUIET_TIME), ChildLock(kind = ChildLockKind.APP_BLOCK))),
        )
    }

    @Test fun blockAddsARuleForAnUnruledApp() {
        val out = ChildLocks.applyToRules(emptyList(), listOf(lock(ChildLockKind.APP_BLOCK).copy(createdAtMillis = 7)))
        assertEquals(listOf(AppRule(packageName = "com.yt", appLabel = "YouTube", blocked = true, updatedAtMillis = 7)), out)
    }

    @Test fun limitTakesTheLower() {
        fun limit(parent: Int?, phone: Int) = ChildLocks.applyToRules(
            listOf(AppRule(packageName = "com.yt", dailyLimitMinutes = parent)),
            listOf(lock(ChildLockKind.APP_LIMIT).copy(dailyLimitMinutes = phone)),
        ).single().dailyLimitMinutes
        assertEquals(30, limit(60, 30))
        assertEquals(20, limit(20, 30))
        assertEquals(30, limit(null, 30))
        // A zero limit on the phone is ignored.
        assertEquals(60, limit(60, 0))
    }

    @Test fun hoursAreAdded() {
        val rule = AppRule(packageName = "com.yt", lockedHours = listOf(TimeWindow()))
        val out = ChildLocks.applyToRules(
            listOf(rule),
            listOf(lock(ChildLockKind.APP_HOURS), lock(ChildLockKind.APP_ALLOWED_HOURS)),
        ).single()
        assertEquals(listOf(TimeWindow(), evenings), out.lockedHours)
        assertEquals(listOf(evenings), out.lockedAllowedHours)
        assertFalse(out.blocked)
    }

    @Test fun watchDogShowsPhoneRestrictionsAsTheRule() {
        val out = ChildLocks.shownRules(
            listOf(AppRule(packageName = "com.yt")),
            listOf(
                lock(ChildLockKind.APP_CHECK_PICTURES),
                lock(ChildLockKind.APP_NO_FLOATING),
                lock(ChildLockKind.APP_HOURS),
                lock(ChildLockKind.APP_BLOCK, pkg = "x", app = "Other"),
            ),
        )
        val yt = out.first { it.packageName == "com.yt" }
        assertTrue(yt.checkPictures)
        assertTrue(yt.noFloating)
        // Set hours aren't a switch of the rule: they show beside it, as the phone's.
        assertEquals(1, yt.lockedHours.size)
        assertEquals(emptyList<TimeWindow>(), yt.schedule)
        assertTrue(ChildLocks.setHours(lock(ChildLockKind.APP_HOURS)))
        assertTrue(ChildLocks.setHours(lock(ChildLockKind.APP_ALLOWED_HOURS)))
        assertFalse(ChildLocks.setHours(lock(ChildLockKind.APP_BLOCK)))
        assertTrue(ChildLocks.onAppPage(lock(ChildLockKind.APP_HOURS)))
        assertFalse(ChildLocks.onAppPage(lock(ChildLockKind.QUIET_TIME)))
        assertTrue(out.first { it.packageName == "x" }.blocked)
        assertTrue(ChildLocks.inRule(lock(ChildLockKind.APP_CHECK_PICTURES)))
        assertFalse(ChildLocks.inRule(lock(ChildLockKind.APP_HOURS)))
        assertFalse(ChildLocks.inRule(lock(ChildLockKind.QUIET_TIME)))
    }

    @Test fun supervisionTakesTheMoreFrequent() {
        fun watch(parent: Int, phone: Int) = ChildLocks.applyToRules(
            listOf(AppRule(packageName = "com.yt", watchEverySeconds = parent)),
            listOf(lock(ChildLockKind.APP_SUPERVISE).copy(watchEverySeconds = phone)),
        ).single().watchEverySeconds
        assertEquals(30, watch(60, 30))
        assertEquals(15, watch(15, 30))
        assertEquals(30, watch(0, 30))
        assertEquals(60, watch(60, 0))
    }

    @Test fun keepsParentLabelOrderAndNewerTime() {
        val rules = listOf(
            AppRule(packageName = "x", appLabel = "X", updatedAtMillis = 100),
            AppRule(packageName = "com.yt", appLabel = "", updatedAtMillis = 100),
        )
        val out = ChildLocks.applyToRules(
            rules,
            listOf(
                lock(ChildLockKind.APP_BLOCK, pkg = "x", app = "Other").copy(createdAtMillis = 50),
                lock(ChildLockKind.APP_BLOCK).copy(createdAtMillis = 200),
            ),
        )
        assertEquals(listOf("x", "com.yt"), out.map { it.packageName })
        assertEquals("X", out[0].appLabel)
        assertEquals(100L, out[0].updatedAtMillis)
        assertEquals("YouTube", out[1].appLabel)
        assertEquals(200L, out[1].updatedAtMillis)
    }

    // ---- applyToFocus ----

    @Test fun quietTimesSplitBySchool() {
        val focus = FocusSettings()
        assertSame(focus, ChildLocks.applyToFocus(focus, listOf(lock(ChildLockKind.APP_BLOCK))))
        val allDay = TimeWindow(startMinuteOfDay = 60, endMinuteOfDay = 1440, daysOfWeek = setOf(6))
        val out = ChildLocks.applyToFocus(
            focus,
            listOf(
                ChildLock(kind = ChildLockKind.QUIET_TIME, focusName = FocusName.SCHOOL, window = evenings),
                ChildLock(kind = ChildLockKind.QUIET_TIME, focusName = FocusName.BEDTIME, window = allDay),
            ),
        )
        assertEquals(
            listOf(FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60, days = setOf(1, 2, 3, 4, 5))),
            out.schoolTimes,
        )
        // An end at midnight (1440) becomes minute 0.
        assertEquals(listOf(FocusWindow(enabled = true, startMinute = 60, endMinute = 0, days = setOf(6))), out.quietTimes)
        assertEquals(focus.bedtime, out.bedtime)
        assertEquals(focus.school, out.school)
    }

    // ---- applyToGuard ----

    private fun installBlock(pkg: String) = ChildLock(kind = ChildLockKind.INSTALL_BLOCK, packageName = pkg)
    private val installAll = ChildLock(kind = ChildLockKind.INSTALL_ALL)

    @Test fun guardWithoutInstallLocksIsUnchanged() {
        val guard = InstallGuard(enabled = true, packages = listOf("a"))
        assertSame(guard, ChildLocks.applyToGuard(guard, listOf(lock(ChildLockKind.APP_BLOCK), installBlock(""))))
    }

    @Test fun blockAllKeepsOnlyParentsAllowlist() {
        assertEquals(
            InstallGuard(enabled = true, allowlist = true, packages = listOf("b")),
            ChildLocks.applyToGuard(
                InstallGuard(enabled = true, allowlist = true, packages = listOf("a", "b")),
                listOf(installAll, installBlock("a")),
            ),
        )
        assertEquals(
            InstallGuard(enabled = true, allowlist = true, packages = emptyList()),
            ChildLocks.applyToGuard(InstallGuard(enabled = true, allowlist = false, packages = listOf("a")), listOf(installAll)),
        )
        assertEquals(
            InstallGuard(enabled = true, allowlist = true, packages = emptyList()),
            ChildLocks.applyToGuard(InstallGuard(enabled = false, allowlist = true, packages = listOf("a")), listOf(installAll)),
        )
    }

    @Test fun phoneBlocksJoinTheGuard() {
        assertEquals(
            InstallGuard(enabled = true, allowlist = false, packages = listOf("a")),
            ChildLocks.applyToGuard(InstallGuard(), listOf(installBlock("a"), installBlock("a"))),
        )
        assertEquals(
            InstallGuard(enabled = true, allowlist = true, packages = listOf("b")),
            ChildLocks.applyToGuard(InstallGuard(enabled = true, allowlist = true, packages = listOf("a", "b")), listOf(installBlock("a"))),
        )
        assertEquals(
            InstallGuard(enabled = true, allowlist = false, packages = listOf("a", "b")),
            ChildLocks.applyToGuard(InstallGuard(enabled = true, packages = listOf("a")), listOf(installBlock("a"), installBlock("b"))),
        )
    }

    // ---- applyToProtection ----

    private fun protect(vararg on: ProtectionLock) = on.map { ChildLock(kind = ChildLockKind.PROTECTION, protection = it) }

    @Test fun protectionWithoutLocksIsUnchanged() {
        val p = ProtectionSettings()
        assertSame(p, ChildLocks.applyToProtection(p, listOf(lock(ChildLockKind.APP_BLOCK))))
    }

    @Test fun protectionSwitchesTurnOn() {
        val off = ProtectionSettings(blockNewApps = false)
        val out = ChildLocks.applyToProtection(off, protect(ProtectionLock.PREVENT_UNINSTALL, ProtectionLock.LOCK_SETTINGS))
        assertTrue(out.uninstallBlocked)
        assertTrue(out.lockSettings)
        assertFalse(out.blockNewApps)
        assertEquals(MultiWindowBlock.OFF, out.multiWindowBlock)
    }

    @Test fun popupsTakeTheStricter() {
        fun mw(parent: MultiWindowBlock, vararg on: ProtectionLock) =
            ChildLocks.applyToProtection(ProtectionSettings(multiWindowBlock = parent), protect(*on)).multiWindowBlock
        assertEquals(MultiWindowBlock.ALWAYS, mw(MultiWindowBlock.OFF, ProtectionLock.BLOCK_POPUPS))
        assertEquals(MultiWindowBlock.ALWAYS, mw(MultiWindowBlock.FOCUS, ProtectionLock.BLOCK_POPUPS, ProtectionLock.BLOCK_POPUPS_FOCUS))
        assertEquals(MultiWindowBlock.FOCUS, mw(MultiWindowBlock.OFF, ProtectionLock.BLOCK_POPUPS_FOCUS))
        assertEquals(MultiWindowBlock.ALWAYS, mw(MultiWindowBlock.ALWAYS, ProtectionLock.BLOCK_POPUPS_FOCUS))
        assertEquals(MultiWindowBlock.OFF, mw(MultiWindowBlock.OFF, ProtectionLock.LOCK_SETTINGS))
    }

    @Test fun newAppsBlockedOrSupervised() {
        val off = ProtectionSettings(blockNewApps = false, newAppsBlocked = true)
        val supervised = ChildLocks.applyToProtection(off, protect(ProtectionLock.SUPERVISE_NEW_APPS))
        assertTrue(supervised.blockNewApps)
        // The parent's "blocked" only counts while their switch was on.
        assertFalse(supervised.newAppsBlocked)
        val blocked = ChildLocks.applyToProtection(off, protect(ProtectionLock.BLOCK_NEW_APPS))
        assertTrue(blocked.blockNewApps)
        assertTrue(blocked.newAppsBlocked)
        val parentBlocks = ProtectionSettings(blockNewApps = true, newAppsBlocked = true)
        assertTrue(ChildLocks.applyToProtection(parentBlocks, protect(ProtectionLock.SUPERVISE_NEW_APPS)).newAppsBlocked)
    }
}
