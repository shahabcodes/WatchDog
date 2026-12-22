package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.shield.feature.RETRY_FIRST_MS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RulesStateTest {

    private val bedtimeOn = FocusSettings(bedtime = FocusWindow(enabled = true))
    private val uninstallBlocked = ProtectionSettings(uninstallBlocked = true)

    /** Every section answering at once, except what a test replaces. */
    private fun sources(
        focus: Flow<FocusSettings> = flowOf(bedtimeOn),
        protection: Flow<ProtectionSettings> = flowOf(uninstallBlocked),
        places: Flow<List<Geofence>> = flowOf(emptyList()),
        apps: Flow<List<InstalledApp>> = flowOf(emptyList()),
        child: Flow<ChildAccount?> = flowOf(null),
    ) = RulesSources(
        focus = focus,
        timeZone = flowOf("Asia/Qatar"),
        protection = protection,
        alerts = flowOf(AlertSettings()),
        installGuard = flowOf(InstallGuard()),
        places = places,
        tracking = flowOf(TrackingMode.DEFAULT),
        apps = apps,
        child = child,
    )

    /** The latest state of [sources], kept up to date while the test runs. */
    private fun TestScope.latest(sources: RulesSources): () -> RulesState {
        var state = RulesState()
        backgroundScope.launch { rulesState(sources).collect { state = it } }
        return { state }
    }

    @Test
    fun `nothing is shown as off before it loads`() = runTest {
        val never = MutableSharedFlow<Nothing>()
        val state = latest(
            RulesSources(never, never, never, never, never, never, never, never, never),
        )
        runCurrent()
        val s = state()
        assertNull(s.focus)
        assertNull(s.protection)
        assertNull(s.alerts)
        assertNull(s.installGuard)
        assertNull(s.places)
        assertNull(s.tracking)
    }

    @Test
    fun `each section shows as soon as its own source answers`() = runTest {
        val protection = MutableSharedFlow<ProtectionSettings>()
        val state = latest(sources(protection = protection))
        runCurrent()
        // Focus times are in; protection is slow and still reads as loading.
        assertEquals(bedtimeOn, state().focus)
        assertEquals("Asia/Qatar", state().timeZone)
        assertNull(state().protection)

        protection.emit(uninstallBlocked)
        runCurrent()
        assertEquals(uninstallBlocked, state().protection)
    }

    @Test
    fun `a section that fails is tried again, not left off for good`() = runTest {
        var tries = 0
        val flaky = flow {
            if (tries++ == 0) throw IOException("offline")
            emit(uninstallBlocked)
        }
        val state = latest(sources(protection = flaky))
        runCurrent()
        // The old screen showed "Prevent uninstall: off" from here on.
        assertNull(state().protection)
        assertNotNull(state().focus)

        advanceTimeBy(RETRY_FIRST_MS + 1)
        assertEquals(uninstallBlocked, state().protection)
        assertTrue(state().protection!!.uninstallBlocked)
    }

    @Test
    fun `a section keeps its value while a later failure is retried`() = runTest {
        var tries = 0
        val dropsOnce = flow {
            emit(uninstallBlocked)
            if (tries++ == 0) throw IOException("listener dropped")
        }
        val state = latest(sources(protection = dropsOnce))
        runCurrent()
        assertEquals(uninstallBlocked, state().protection)
        advanceTimeBy(RETRY_FIRST_MS + 1)
        assertEquals(uninstallBlocked, state().protection)
    }

    @Test
    fun `places are by name, apps name the packages, phones count the kid's`() = runTest {
        val state = latest(
            sources(
                places = flowOf(listOf(Geofence(name = "school"), Geofence(name = "Home"))),
                apps = flowOf(listOf(InstalledApp(packageName = "com.a", label = "Alpha"), InstalledApp(packageName = "com.b"))),
            ),
        )
        runCurrent()
        assertEquals(listOf("Home", "school"), state().places?.map { it.name })
        assertEquals(mapOf("com.a" to "Alpha", "com.b" to "com.b"), state().appLabels)
        assertEquals(1, state().phones)
    }

    @Test
    fun `signed out has nothing left to load`() {
        val s = RulesState.SignedOut
        assertNotNull(s.focus)
        assertNotNull(s.protection)
        assertNotNull(s.alerts)
        assertNotNull(s.installGuard)
        assertNotNull(s.places)
        assertNotNull(s.tracking)
    }
}
