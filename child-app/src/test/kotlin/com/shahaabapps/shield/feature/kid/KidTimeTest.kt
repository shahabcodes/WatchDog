package com.shahaabapps.shield.feature.kid

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.shahaabapps.core.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The child's My time tab, run on the JVM (no phone). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class KidTimeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(state: KidUiState) = compose.setContent { AppTheme { KidTime(state) } }

    @Test
    fun saysWhenNothingIsTrackedYet() {
        show(KidUiState(loading = false))
        compose.onNodeWithText("Nothing tracked yet today").assertIsDisplayed()
    }

    @Test
    fun beforeItLoadsItSaysLoadingNotZero() {
        show(KidUiState())
        compose.onNodeWithText("Loading your time…").assertIsDisplayed()
        compose.onNodeWithText(NOT_LOADED).assertIsDisplayed()
        compose.onNodeWithText("0m").assertDoesNotExist()
        compose.onNodeWithText("Nothing tracked yet today").assertDoesNotExist()
    }

    @Test
    fun weekViewSaysLoadingBeforeItLoads() {
        show(KidUiState())
        compose.onNodeWithText("This week").performClick()
        compose.onNodeWithText("Loading your week…").assertIsDisplayed()
    }

    @Test
    fun showsTotalAndEachAppsStatus() {
        show(
            KidUiState(
                totalMinutes = 95,
                loading = false,
                apps = listOf(
                    KidApp(label = "Minecraft", iconBase64 = null, minutes = 45, limitMinutes = 60, blocked = false),
                    KidApp(label = "YouTube", iconBase64 = null, minutes = 50, limitMinutes = null, blocked = true),
                ),
            ),
        )
        compose.onNodeWithText("1h 35m").assertIsDisplayed()
        compose.onNodeWithText("Minecraft").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("45m of 1h").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("50m · closed for now").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun weekViewShowsTheLastSevenDays() {
        show(
            KidUiState(
                loading = false,
                weekly = listOf(KidDay("Mon", 30, false), KidDay("Tue", 90, true)),
            ),
        )
        compose.onNodeWithText("This week").performClick()
        compose.onNodeWithText("Last 7 days").assertIsDisplayed()
        compose.onNodeWithText("Tue").assertIsDisplayed()
    }
}
