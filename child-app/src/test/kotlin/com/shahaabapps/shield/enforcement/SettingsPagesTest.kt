package com.shahaabapps.shield.enforcement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPagesTest {

    private val label = "Okiddo Kids"
    private val titles = SettingsPages.SECTION_TITLES_EN
    private val hint = "Okiddo Kids keeps this phone safe"
    private val settings = "com.android.settings"

    private fun scan(
        text: String,
        exactLabel: Boolean = false,
        hasSwitch: Boolean = false,
        nodes: Int = 100,
        labelIndex: Int = -1,
        firstTexts: List<String> = emptyList(),
    ) = PageScan(text, exactLabel, hasSwitch, nodes, labelIndex, firstTexts)

    private fun isProtected(
        scan: PageScan,
        cls: String? = "com.android.settings.SubSettings",
        pkg: String = settings,
        label: String = this.label,
        hint: String = this.hint,
    ) = SettingsPages.isProtected(pkg, cls, scan, label, titles, hint)

    // ---- Locked pages -------------------------------------------------------------

    @Test
    fun `Shield's app info page is locked`() {
        assertTrue(isProtected(scan("App info\nOkiddo Kids\nOpen\nForce stop")))
        assertTrue(isProtected(scan("Okiddo Kids\nUninstall\nForce stop")))
        assertTrue(isProtected(scan("Okiddo Kids\nStorage\nClear data")))
        assertTrue(isProtected(scan("Okiddo Kids"), cls = "com.android.settings.applications.InstalledAppDetails"))
    }

    @Test
    fun `Shield's switch-off pages are locked`() {
        assertTrue(isProtected(scan("Usage access\nOkiddo Kids\nPermit usage access")))
        assertTrue(isProtected(scan("Stop Okiddo Kids?\nCancel\nStop")))
        assertTrue(isProtected(scan("Use Okiddo Kids\nOn")))
        assertTrue(isProtected(scan("Turn off Okiddo Kids")))
    }

    @Test
    fun `the whole Accessibility section is locked`() {
        assertTrue(isProtected(scan("Vision\nHearing"), pkg = "com.samsung.accessibility"))
        assertTrue(isProtected(scan("Talkback\nSelect to Speak", firstTexts = listOf("installed apps"))))
        assertTrue(isProtected(scan("Talkback"), cls = "com.android.settings.accessibility.AccessibilitySettings"))
    }

    @Test
    fun `Shield's own switch page is locked while it loads and once loaded`() {
        // Its description shows.
        assertTrue(isProtected(scan("Okiddo Kids\nOkiddo Kids keeps this phone safe and reports to a parent")))
        // A row reading exactly "Shield" with a switch.
        assertTrue(isProtected(scan("Okiddo Kids\nOff", exactLabel = true, hasSwitch = true)))
        // Titled "Shield" (among the first texts).
        assertTrue(isProtected(scan("Okiddo Kids", exactLabel = true, labelIndex = 0)))
        assertTrue(isProtected(scan("Back\nMore\nOkiddo Kids", exactLabel = true, labelIndex = 2)))
        // A small page with "Shield" on it.
        assertTrue(isProtected(scan("Okiddo Kids", exactLabel = true, labelIndex = 5, nodes = SettingsPages.SMALL_PAGE_NODES)))
    }

    // ---- Allowed pages ------------------------------------------------------------

    @Test
    fun `the rest of Settings stays reachable`() {
        assertFalse(isProtected(scan("Wi-Fi\nBluetooth\nDisplay\nSound")))
        assertFalse(isProtected(scan("Display\nBrightness\nDark mode")))
    }

    @Test
    fun `another app's info page stays reachable`() {
        assertFalse(isProtected(scan("App info\nYouTube\nForce stop\nUninstall")))
    }

    @Test
    fun `Shield's name far down a long list with no switch is let through`() {
        assertFalse(isProtected(scan("Apps\nCamera\nOkiddo Kids\nYouTube", exactLabel = true, labelIndex = 3, nodes = 200)))
        assertFalse(isProtected(scan("Okiddo " +
            "Kids", exactLabel = true, labelIndex = TITLE_PAST, nodes = SettingsPages.SMALL_PAGE_NODES + 1)))
    }

    @Test
    fun `a blank label or hint never locks by itself`() {
        assertFalse(isProtected(scan("Okiddo Kids keeps this phone safe"), label = "", hint = ""))
        assertFalse(isProtected(scan("Wi-Fi"), hint = ""))
    }

    // ---- Titles and window events -------------------------------------------------

    @Test
    fun `window titles of Shield or the locked section are caught`() {
        assertTrue(SettingsPages.isLockedWindowTitle(settings, " Okiddo Kids ", label, titles))
        assertTrue(SettingsPages.isLockedWindowTitle(settings, "Accessibility", label, titles))
        assertTrue(SettingsPages.isLockedWindowTitle("com.google.android.permissioncontroller", "Installed apps", label, titles))
    }

    @Test
    fun `other window titles and other apps are not`() {
        assertFalse(SettingsPages.isLockedWindowTitle(settings, "Wi-Fi", label, titles))
        assertFalse(SettingsPages.isLockedWindowTitle(settings, null, label, titles))
        assertFalse(SettingsPages.isLockedWindowTitle("com.example.notes", "Okiddo Kids", label, titles))
        assertFalse(SettingsPages.isLockedWindowTitle(settings, "", "", titles))
    }

    @Test
    fun `titles from the phone's own language count`() {
        assertTrue(SettingsPages.isLockedTitle("bedienungshilfen", label, titles + "bedienungshilfen"))
        assertFalse(SettingsPages.isLockedTitle("bedienungshilfen", label, titles))
    }

    @Test
    fun `a window event alone can name a locked page`() {
        assertEquals("accessibility/app", SettingsPages.instantPage("com.samsung.accessibility", null, null, label, titles))
        assertEquals(
            "settings/AccessibilitySettings",
            SettingsPages.instantPage(settings, "com.android.settings.accessibility.AccessibilitySettings", null, label, titles),
        )
        assertEquals("settings/eventTitle", SettingsPages.instantPage(settings, "SubSettings", " Okiddo Kids ", label, titles))
        assertEquals("settings/eventTitle", SettingsPages.instantPage(settings, null, "Installed apps", label, titles))
    }

    @Test
    fun `a window event for another page names nothing`() {
        assertNull(SettingsPages.instantPage(settings, "SubSettings", "Wi-Fi", label, titles))
        assertNull(SettingsPages.instantPage(settings, "SubSettings", null, label, titles))
        assertNull(SettingsPages.instantPage(settings, null, "", "", titles))
    }

    // ---- Device admin ---------------------------------------------------------------

    @Test
    fun `turning device admin on is recognised`() {
        assertTrue(SettingsPages.isAdminActivation("Activate device admin app?\nOkiddo Kids"))
        assertTrue(SettingsPages.isAdminActivation("ACTIVATE THIS DEVICE ADMIN APP"))
    }

    @Test
    fun `turning device admin off is not`() {
        assertFalse(SettingsPages.isAdminActivation("Deactivate this device admin app"))
        assertFalse(SettingsPages.isAdminActivation("Activate device admin app\nDeactivate"))
        assertFalse(SettingsPages.isAdminActivation("Device admin apps\nOkiddo Kids"))
    }

    @Test
    fun `page names keep only the short package and class`() {
        assertEquals("settings/SubSettings", SettingsPages.pageName(settings, "com.android.settings.SubSettings"))
        assertEquals("settings/", SettingsPages.pageName(settings, null))
    }

    private companion object {
        const val TITLE_PAST = SettingsPages.TITLE_TEXTS
    }
}
