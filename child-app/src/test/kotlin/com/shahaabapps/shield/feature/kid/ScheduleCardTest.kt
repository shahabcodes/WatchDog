package com.shahaabapps.shield.feature.kid

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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

/** The child's Focus times card, run on the JVM (no phone). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ScheduleCardTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(focus: FocusSettings?, onRules: () -> Unit = {}) =
        compose.setContent { AppTheme { ScheduleCard(focus = focus, onRules = onRules) } }

    @Test
    fun beforeTheyLoadItSaysLoadingNotNone() {
        show(null)
        compose.onNodeWithText("Loading…").assertIsDisplayed()
        compose.onNodeWithText("No focus times yet.").assertDoesNotExist()
    }

    @Test
    fun saysWhenThereAreNoFocusTimes() {
        show(FocusSettings())
        compose.onNodeWithText("No focus times yet.").assertIsDisplayed()
    }

    @Test
    fun listsSchoolAndBedtimeWithTheirHours() {
        show(
            FocusSettings(
                bedtime = FocusWindow(enabled = true, startMinute = 21 * 60, endMinute = 7 * 60),
                school = FocusWindow(enabled = true, startMinute = 8 * 60, endMinute = 15 * 60 + 30, days = setOf(1, 2, 3, 4, 5)),
            ),
        )
        compose.onNodeWithText("School").assertIsDisplayed()
        compose.onNodeWithText("8:00 AM – 3:30 PM · Weekdays").assertIsDisplayed()
        compose.onNodeWithText("Bedtime").assertIsDisplayed()
        compose.onNodeWithText("9:00 PM – 7:00 AM · Every day").assertIsDisplayed()
    }

    @Test
    fun showsTimesTheChildAdded() {
        val lunch = FocusWindow(enabled = true, startMinute = 12 * 60, endMinute = 13 * 60, days = setOf(6, 7))
        show(FocusSettings(quietTimes = listOf(lunch)))
        compose.onNodeWithText("Quiet time (you added)").assertIsDisplayed()
        compose.onNodeWithText("12:00 PM – 1:00 PM · Weekends").assertIsDisplayed()
    }

    @Test
    fun seeAllRulesOpensRules() {
        var opened = 0
        show(FocusSettings()) { opened++ }
        compose.onNodeWithText("See all rules").performClick()
        assertEquals(1, opened)
    }
}
