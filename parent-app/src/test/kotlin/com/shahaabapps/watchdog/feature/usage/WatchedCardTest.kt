package com.shahaabapps.watchdog.feature.usage

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shahaabapps.core.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Supervised apps card at the top of the Apps tab, run on the JVM (no phone). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class WatchedCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun countsAppsAndScreenshotsAndOpens() {
        var opened = 0
        compose.setContent { AppTheme { WatchedCard(apps = 1, shotsToday = 12, onClick = { opened++ }) } }
        compose.onNodeWithText("Apps with screenshots").assertIsDisplayed()
        compose.onNodeWithText("1 app · 12 screenshots today").assertIsDisplayed()
        compose.onNodeWithText("Apps with screenshots").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun usesSingularForOneScreenshot() {
        compose.setContent { AppTheme { WatchedCard(apps = 3, shotsToday = 1, onClick = {}) } }
        compose.onNodeWithText("3 apps · 1 screenshot today").assertIsDisplayed()
    }
}
