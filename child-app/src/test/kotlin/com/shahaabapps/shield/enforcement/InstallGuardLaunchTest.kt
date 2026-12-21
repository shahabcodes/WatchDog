package com.shahaabapps.shield.enforcement

import com.shahaabapps.core.model.InstallGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallGuardLaunchTest {

    private val named = InstallGuard(enabled = true, allowlist = false, packages = listOf("com.x"))
    private val onlyListed = InstallGuard(enabled = true, allowlist = true, packages = listOf("com.ok"))

    private fun closed(guard: InstallGuard, sideloaded: Boolean = true, installedAt: Long = 500, since: Long = 0) =
        InstallGuardLaunch.keepsClosed(guard, sideloaded, installedAt, since)

    @Test
    fun `a named app that was sideloaded stays closed whenever it was installed`() {
        assertTrue(closed(named))
        assertTrue(closed(named, installedAt = 1, since = 1_000))
    }

    @Test
    fun `an app from the Play Store is never closed`() {
        assertFalse(closed(named, sideloaded = false))
        assertFalse(closed(onlyListed, sideloaded = false, since = 100))
    }

    @Test
    fun `the guard switched off closes nothing`() {
        assertFalse(closed(named.copy(enabled = false)))
    }

    @Test
    fun `only listed apps - an app sideloaded since then stays closed`() {
        assertTrue(closed(onlyListed, installedAt = 500, since = 400))
        assertTrue(closed(onlyListed, installedAt = 400, since = 400))
    }

    @Test
    fun `only listed apps - apps the phone already had keep working`() {
        assertFalse(closed(onlyListed, installedAt = 300, since = 400))
    }

    @Test
    fun `only listed apps - nothing is closed before the policy was seen`() {
        assertFalse(closed(onlyListed, installedAt = 500, since = 0))
    }

    @Test
    fun `only listed apps - an unknown install time counts as since`() {
        assertTrue(closed(onlyListed, installedAt = 0, since = 400))
    }
}
