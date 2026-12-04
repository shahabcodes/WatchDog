package com.shahaabapps.watchdog.feature.focus

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The dashboard's Focus times card, run on the JVM (no phone). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FocusCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offWindowsAskToSetASchedule() {
        compose.setContent { AppTheme { FocusCard(settings = FocusSettings(), onEdit = {}) } }
        compose.onNodeWithText("Bedtime").assertIsDisplayed()
        compose.onNodeWithText("School").assertIsDisplayed()
        assertEquals(2, compose.onAllNodesWithText("Tap to set a schedule", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(2, compose.onAllNodesWithText("Off", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun onWindowShowsItsHoursAndOn() {
        val settings = FocusSettings(bedtime = FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60))
        compose.setContent { AppTheme { FocusCard(settings = settings, onEdit = {}) } }
        compose.onNodeWithText("On").assertIsDisplayed()
        compose.onNodeWithText("9:00 PM", substring = true).assertIsDisplayed()
        assertEquals(1, compose.onAllNodesWithText("Tap to set a schedule", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun tappingTheCardOpensTheEditor() {
        var edits = 0
        compose.setContent { AppTheme { FocusCard(settings = FocusSettings(), onEdit = { edits++ }) } }
        compose.onNodeWithText("Bedtime").performClick()
        assertEquals(1, edits)
    }
}
