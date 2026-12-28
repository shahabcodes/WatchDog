package com.shahaabapps.shield.feature.rules

import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.ProtectionSettings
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
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PhoneLocksStateTest {

    private val linked = ChildAccount(childId = "kid", linkedParents = listOf("parent"))
    private val unlinked = ChildAccount(childId = "kid")

    private fun sources(
        child: Flow<ChildAccount?>,
        apps: Flow<List<InstalledApp>> = flowOf(emptyList()),
        protection: Flow<ProtectionSettings> = flowOf(ProtectionSettings()),
    ) = PhoneLocksSources(locks = flowOf(emptyList<ChildLock>()), apps = apps, protection = protection, child = child)

    private fun TestScope.latest(sources: PhoneLocksSources): () -> PhoneLocksState {
        var state = PhoneLocksState()
        backgroundScope.launch { phoneLocksState(sources, shieldPackage = "shield").collect { state = it } }
        return { state }
    }

    @Test
    fun `whether a parent is linked is unknown until this phone's record loads`() = runTest {
        val child = MutableSharedFlow<ChildAccount?>()
        val state = latest(sources(child))
        runCurrent()
        // Not false: that drew "Link a parent first" on a linked phone.
        assertNull(state().supervised)

        child.emit(linked)
        runCurrent()
        assertEquals(true, state().supervised)
    }

    @Test
    fun `a record that could not be read is unknown, not unlinked`() = runTest {
        // The repository answers null when its read fails.
        val state = latest(sources(flowOf(null)))
        runCurrent()
        assertNull(state().supervised)
    }

    @Test
    fun `a phone with no parent says so once that is known`() = runTest {
        val state = latest(sources(flowOf(unlinked)))
        runCurrent()
        assertEquals(false, state().supervised)
    }

    @Test
    fun `an error is tried again instead of sticking on not linked`() = runTest {
        var tries = 0
        val flaky = flow {
            if (tries++ == 0) throw IOException("offline")
            emit(linked)
        }
        val state = latest(sources(flaky))
        runCurrent()
        assertNull(state().supervised)

        advanceTimeBy(RETRY_FIRST_MS + 1)
        assertEquals(true, state().supervised)
    }

    @Test
    fun `apps and protection are null until they load, then Shield is left out and apps are by name`() = runTest {
        val apps = MutableSharedFlow<List<InstalledApp>>()
        val protection = MutableSharedFlow<ProtectionSettings>()
        val state = latest(sources(flowOf(linked), apps, protection))
        runCurrent()
        assertNull(state().apps)
        assertNull(state().protection)

        apps.emit(listOf(InstalledApp("z.app", "Zebra"), InstalledApp("shield", "Okiddo Kids"), InstalledApp("a.app", "apple")))
        protection.emit(ProtectionSettings(lockSettings = true))
        runCurrent()
        assertEquals(listOf("apple", "Zebra"), state().apps?.map { it.label })
        assertEquals(true, state().protection?.lockSettings)
    }

    @Test
    fun `the hint under Add a restriction never claims no parent while unknown`() {
        assertEquals("Checking…", addRestrictionHint(null))
        assertNull(addRestrictionHint(true))
        assertEquals("Link a parent first: only they can remove it", addRestrictionHint(false))
    }

    @Test
    fun `signed out has nothing to wait for and no parent`() {
        val s = PhoneLocksState.SignedOut
        assertEquals(false, s.supervised)
        assertEquals(emptyList<InstalledApp>(), s.apps)
        assertEquals(ProtectionSettings(), s.protection)
    }
}
