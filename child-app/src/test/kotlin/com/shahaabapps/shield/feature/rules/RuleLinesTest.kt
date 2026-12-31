package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.GeofenceTrigger
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.shield.feature.kid.MyApp
import com.shahaabapps.shield.feature.kid.MyAppsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleLinesTest {

    private val afternoon = TimeWindow(startMinuteOfDay = 16 * 60, endMinuteOfDay = 20 * 60)

    @Test
    fun `an app's rule is one sentence`() {
        assertEquals("Closed", appRuleText(AppRule(blocked = true, dailyLimitMinutes = 30)))
        assertEquals("1 h a day, no floating video", appRuleText(AppRule(dailyLimitMinutes = 60, noFloating = true)))
        assertEquals("45 min a day, open 4 PM to 8 PM", appRuleText(AppRule(dailyLimitMinutes = 45, schedule = listOf(afternoon))))
        assertEquals(
            "Screenshots once a minute, pictures checked on this phone, no private tabs",
            appRuleText(AppRule(watchEverySeconds = 60, checkPictures = true, closeWhenHidden = true)),
        )
    }

    @Test
    fun `hours say when the app is closed, and on which days`() {
        val weekdays = afternoon.copy(daysOfWeek = WEEKDAYS)
        assertEquals("Closed 4 PM to 8 PM, weekdays", appRuleText(AppRule(schedule = listOf(weekdays), scheduleBlocks = true)))
        assertEquals(
            "Open 4 PM to 8 PM, closed 4 PM to 8 PM, weekdays",
            appRuleText(AppRule(lockedAllowedHours = listOf(afternoon), lockedHours = listOf(weekdays))),
        )
    }

    @Test
    fun `every listed app is there once, and says when part of its rule is the child's`() {
        val state = MyAppsState(
            blocked = listOf(MyApp("c.new", "Zed", null, "New app: closed for now")),
            restricted = listOf(MyApp("c.a", "Alpha", null, "old words")),
            supervised = listOf(MyApp("c.a", "Alpha", null, "older words")),
            loading = false,
        )
        val rules = mapOf("c.a" to AppRule(packageName = "c.a", dailyLimitMinutes = 60, watchEverySeconds = 300))
        val own = listOf(ChildLock(kind = ChildLockKind.APP_LIMIT, packageName = "c.a", dailyLimitMinutes = 60))
        assertEquals(
            listOf("c.a" to "Screenshots every 5 min, 1 h a day. You added part of this", "c.new" to "New app: closed for now"),
            appRuleRows(state, rules, own).map { it.app.packageName to it.text },
        )
    }

    @Test
    fun `nothing about this phone or bedtime is said before it loads`() {
        assertTrue(thisPhoneRows(null, null) { it }.all { it.text == "Loading…" })
        assertTrue(restRows(null, emptyList()) { it }.all { it.text == "Loading…" })
    }

    @Test
    fun `this phone's rows say what is in force`() {
        val on = ProtectionSettings(
            uninstallBlocked = true,
            lockSettings = true,
            blockNewApps = true,
            newAppsBlocked = true,
            multiWindowBlock = MultiWindowBlock.FOCUS,
        )
        assertEquals(
            listOf(
                "New apps stay closed until your parent allows them",
                "Allowed",
                "Closed at rest times",
                "Locked: accessibility, usage access and app info",
                "Okiddo Kids can't be removed without your parent's PIN",
            ),
            thisPhoneRows(on, InstallGuard()) { it }.map { it.text },
        )
    }

    @Test
    fun `apps from files name the ones the rule names`() {
        val names = mapOf("c.a" to "zoom", "c.b" to "Alarm")
        fun said(guard: InstallGuard) = installsText(guard) { names.getValue(it) }
        val both = listOf("c.a", "c.b")
        assertEquals("Allowed", said(InstallGuard(enabled = false, packages = both)))
        assertEquals("Only these: Alarm, zoom", said(InstallGuard(enabled = true, allowlist = true, packages = both)))
        assertEquals("None. Apps come only from the Play Store", said(InstallGuard(enabled = true, allowlist = true)))
        assertEquals("All but these: Alarm, zoom", said(InstallGuard(enabled = true, packages = both)))
        assertEquals("Checked first. None is stopped yet", said(InstallGuard(enabled = true)))
    }

    @Test
    fun `the child's own rest times stand under bedtime and school`() {
        val own = listOf(ChildLock(kind = ChildLockKind.QUIET_TIME, window = afternoon, focusName = FocusName.QUIET))
        val rows = restRows(FocusSettings(), own) { it }
        assertEquals(listOf("Bedtime", "School", "Quiet time, yours"), rows.map { it.title })
        assertEquals(listOf("Off", "Off", "4 PM to 8 PM, every day"), rows.map { it.text })
    }

    @Test
    fun `places and alerts say what the parent sees`() {
        assertEquals("Your parent hasn't saved any places.", placesText(emptyList()))
        assertEquals(
            "Home: Your parent is told when you leave\nGym: Alerts off",
            placesText(listOf(Geofence(name = "Home", trigger = GeofenceTrigger.EXIT), Geofence(name = "Gym", active = false))),
        )
        val few = AlertSettings(protectionOff = false, travel = false, noCheckIn = false, blockedApps = false)
        assertTrue(alertsText(few).startsWith("The clock is changed by hand, a fake location is used\nNot told when: "))
        assertTrue(!alertsText(AlertSettings()).contains("Not told"))
        assertTrue(locationText(TrackingMode.HIGH).startsWith("Your parent can see where this phone is. High: "))
    }
}
