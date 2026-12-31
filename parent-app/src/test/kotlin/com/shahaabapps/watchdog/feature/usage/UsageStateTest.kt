package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the Apps tab and an app's rule page show while their data is still arriving. */
class UsageStateTest {

    private val youtube = InstalledApp(packageName = "com.yt", label = "YouTube")
    private val maps = InstalledApp(packageName = "com.maps", label = "Maps")
    private val blockedRule = AppRule(packageName = "com.yt", appLabel = "YouTube", blocked = true, dailyLimitMinutes = 30)

    /** Everything loaded: YouTube blocked, Maps without a rule. */
    private val loaded = AppsData(
        usage = mapOf("com.yt" to 25),
        apps = listOf(youtube, maps),
        rules = listOf(blockedRule),
        pending = emptySet(),
        newAppsBlocked = false,
    )

    private fun ui(data: AppsData, filter: AppFilter = AppFilter.ALL, query: String = "", sort: AppSort = AppSort.USED) =
        usageUiState(data, ListChoice(query, filter, sort), shotsToday = 0)

    @Test
    fun `nothing shows before the apps arrive`() {
        val state = ui(AppsData(rules = listOf(blockedRule)))
        assertTrue(state.loading)
        assertTrue(state.listLoading)
        assertTrue(state.rows.isEmpty())
    }

    @Test
    fun `apps without their rules yet are not apps without rules`() {
        val state = ui(loaded.copy(rules = null))
        assertFalse(state.loading)
        assertTrue(state.rulesLoading)
        // The list itself can show (no chips yet), and says the rules are still coming.
        assertFalse(state.listLoading)
        assertEquals(listOf("YouTube", "Maps"), state.rows.map { it.app.label })
        assertEquals("2 apps · Loading rules…", appCountLabel(state.listLoading, state.rows.size, state.rulesLoading))
    }

    @Test
    fun `a rules filter waits for the rules instead of showing an empty list`() {
        listOf(AppFilter.BLOCKED, AppFilter.RESTRICTED, AppFilter.SUPERVISED).forEach { filter ->
            val state = ui(loaded.copy(rules = null), filter)
            assertTrue("$filter", state.listLoading)
        }
        // The phone's restrictions, the review list and the new-apps choice count as rules too.
        assertTrue(ui(loaded.copy(pending = null), AppFilter.SUPERVISED).listLoading)
        assertTrue(ui(loaded.copy(newAppsBlocked = null), AppFilter.BLOCKED).listLoading)
        val state = ui(loaded, AppFilter.BLOCKED)
        assertFalse(state.listLoading)
        assertEquals(listOf("YouTube"), state.rows.map { it.app.label })
    }

    @Test
    fun `a new app is not marked for review until the rules are all here`() {
        val waiting = loaded.copy(pending = setOf("com.maps"), newAppsBlocked = null)
        assertFalse(ui(waiting).rows.first { it.app == maps }.reviewing)
        assertEquals(0, ui(waiting).watchedApps)
        val here = waiting.copy(newAppsBlocked = true)
        val row = ui(here).rows.first { it.app == maps }
        assertTrue(row.reviewing && row.blocked)
    }

    @Test
    fun `the list is searched and sorted as chosen`() {
        assertEquals(listOf("YouTube", "Maps"), ui(loaded).rows.map { it.app.label })
        assertEquals(listOf("Maps", "YouTube"), ui(loaded, sort = AppSort.NAME).rows.map { it.app.label })
        assertEquals(listOf("Maps"), ui(loaded, query = "map").rows.map { it.app.label })
        assertEquals(25, ui(loaded).totalMinutes)
        // The bar of the day stays the whole day, whatever is searched for.
        assertEquals(listOf("YouTube"), ui(loaded, query = "map").usedToday.map { it.app.label })
        assertTrue(ui(loaded.copy(usage = null)).usageLoading)
    }

    @Test
    fun `a new app that waits comes first in every order`() {
        val waiting = loaded.copy(pending = setOf("com.maps"))
        AppSort.entries.forEach { sort -> assertEquals("com.maps", ui(waiting, sort = sort).rows.first().app.packageName) }
    }

    @Test
    fun `no page is open without an app`() {
        assertNull(rulePageState(null, loaded))
    }

    @Test
    fun `the rule page waits for the rules`() {
        assertEquals(RulePageState.Loading(), rulePageState("com.yt", AppsData()))
        // The app list alone (it comes first, from the phone's own copy) is not enough.
        assertEquals(RulePageState.Loading(youtube), rulePageState("com.yt", loaded.copy(rules = null)))
        assertEquals(RulePageState.Loading(youtube), rulePageState("com.yt", loaded.copy(pending = null)))
        assertEquals(RulePageState.Loading(youtube), rulePageState("com.yt", loaded.copy(newAppsBlocked = null)))
    }

    @Test
    fun `the rule page opens on the loaded rule`() {
        val page = rulePageState("com.yt", loaded) as RulePageState.Ready
        assertEquals(blockedRule, page.rule)
        assertEquals(25, page.minutesToday)
        assertEquals(Access.BLOCKED, page.start.access)
        assertEquals(30, page.start.limit)
        // Usage still on its way: the page is usable, the time just isn't known.
        assertNull((rulePageState("com.yt", loaded.copy(usage = null)) as RulePageState.Ready).minutesToday)
    }

    @Test
    fun `an app without a rule opens as allowed only once that is known`() {
        val page = rulePageState("com.maps", loaded) as RulePageState.Ready
        assertNull(page.rule)
        assertFalse(page.reviewing)
        assertEquals(Access.ALLOWED, page.start.access)
        assertEquals(0, page.minutesToday)
    }

    @Test
    fun `a new app opens supervised or blocked until reviewed`() {
        val supervised = rulePageState("com.maps", loaded.copy(pending = setOf("com.maps"))) as RulePageState.Ready
        assertTrue(supervised.reviewing)
        assertEquals(Access.WATCHED, supervised.start.access)
        val held = rulePageState("com.maps", loaded.copy(pending = setOf("com.maps"), newAppsBlocked = true)) as RulePageState.Ready
        assertEquals(Access.BLOCKED, held.start.access)
        // With a rule of its own it is no longer under review, though still listed as new.
        val ruled = rulePageState("com.yt", loaded.copy(pending = setOf("com.yt"), newAppsBlocked = true)) as RulePageState.Ready
        assertTrue(ruled.newApp)
        assertFalse(ruled.reviewing)
    }

    @Test
    fun `an app that is not on the phone closes the page`() {
        assertEquals(RulePageState.Missing, rulePageState("com.gone", loaded))
    }
}
