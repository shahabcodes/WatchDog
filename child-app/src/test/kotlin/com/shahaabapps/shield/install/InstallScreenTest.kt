package com.shahaabapps.shield.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InstallScreenTest {

    private val blocked = mapOf("TikTok" to "com.zhiliaoapp.musically", "Files" to "com.google.android.apps.nbu.files")

    @Test
    fun `an update to a blocked app is found by its name`() {
        val texts = listOf("TikTok", "Do you want to update this app?", "Cancel", "Update")
        assertEquals("com.zhiliaoapp.musically", InstallScreen.updateTarget(texts, "android.app.AlertDialog", blocked, null))
    }

    @Test
    fun `names match whole texts only, ignoring case and spaces`() {
        assertEquals("com.zhiliaoapp.musically", InstallScreen.updateTarget(listOf(" tiktok "), null, blocked, null))
        assertNull(InstallScreen.updateTarget(listOf("TikTok Lite"), null, blocked, null))
    }

    @Test
    fun `an uninstall is never stopped`() {
        assertNull(InstallScreen.updateTarget(listOf("TikTok", "Do you want to uninstall this app?"), null, blocked, null))
        assertNull(InstallScreen.updateTarget(listOf("TikTok"), "com.android.packageinstaller.UninstallerActivity", blocked, null))
    }

    @Test
    fun `the app that opened the installer is not the target`() {
        val texts = listOf("Files", "For your security, your phone isn't allowed to install unknown apps from this source.")
        assertNull(InstallScreen.updateTarget(texts, null, blocked, "com.google.android.apps.nbu.files"))
    }

    @Test
    fun `an app that isn't blocked passes`() {
        assertNull(InstallScreen.updateTarget(listOf("WhatsApp", "Update"), null, blocked, null))
    }

    @Test
    fun `only the install screen's window is read for names`() {
        assertEquals(true, InstallScreen.isInstallerWindow("com.google.android.packageinstaller"))
        assertEquals(true, InstallScreen.isInstallerWindow("com.samsung.android.packageinstaller"))
        // The home screen, in front once the installer closes: its icon labels aren't an update.
        assertEquals(false, InstallScreen.isInstallerWindow("com.sec.android.app.launcher"))
        assertEquals(false, InstallScreen.isInstallerWindow(null))
    }
}
