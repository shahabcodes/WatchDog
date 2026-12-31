package com.shahaabapps.watchdog.feature.usage

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screen pieces of the Activity tab, run on the JVM (no phone). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
// Native graphics: a sheet sits in a layer whose matrix Robolectric's legacy graphics can't invert, so taps never reach it.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UsageScreenPartsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun hoursAskBannerRemoveAndKeep() {
        var removed = 0
        var kept = 0
        compose.setContent {
            AppTheme { HoursAskBanner(hours = "9:00 PM – 7:00 AM", blocks = true, onRemove = { removed++ }, onKeep = { kept++ }) }
        }
        compose.onNodeWithText("Your child asked to remove the set hours").assertIsDisplayed()
        compose.onNodeWithText("Closed 9:00 PM – 7:00 AM.", substring = true).assertIsDisplayed()
        // Both buttons get room (Not now used to take the whole row).
        compose.onNodeWithText("Remove times").assertWidthIsAtLeast(80.dp).performClick()
        assertEquals(1 to 0, removed to kept)
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1 to 1, removed to kept)
    }

    @Test
    fun customLimitDialogShowsAndReturnsTheStartValue() {
        var set: Int? = null
        compose.setContent {
            AppTheme { CustomLimitDialog(initialMinutes = 90, onDismiss = {}, onConfirm = { set = it }) }
        }
        compose.onNodeWithText("Daily limit").assertIsDisplayed()
        compose.onNodeWithText("1h 30m a day").assertIsDisplayed()
        compose.onNodeWithText("Set").performClick()
        assertEquals(90, set)
    }

    @Test
    fun customLimitDialogKeepsTheLimitInRange() {
        var set: Int? = null
        compose.setContent {
            AppTheme { CustomLimitDialog(initialMinutes = 0, onDismiss = {}, onConfirm = { set = it }) }
        }
        compose.onNodeWithText("5m a day").assertIsDisplayed()
        compose.onNodeWithText("Set").performClick()
        assertEquals(5, set)
    }

    @Test
    fun emptyBlockedListOffersShowAll() {
        var shown = 0
        compose.setContent {
            AppTheme { EmptyApps(filter = AppFilter.BLOCKED, query = "", onShowAll = { shown++ }) }
        }
        compose.onNodeWithText("No closed apps").assertIsDisplayed()
        compose.onNodeWithText("Show all apps").performClick()
        assertEquals(1, shown)
    }

    @Test
    fun emptySearchSaysWhatToTry() {
        compose.setContent {
            AppTheme { EmptyApps(filter = AppFilter.ALL, query = " tiktok ", onShowAll = {}) }
        }
        compose.onNodeWithText("No app matches").assertIsDisplayed()
        compose.onNodeWithText("Try a shorter word, or show all.").assertIsDisplayed()
    }
}
