package com.shahaabapps.shield.feature.kid

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.theme.AppTheme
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

    private fun show(focus: FocusSettings?) = compose.setContent { AppTheme { ScheduleCard(focus = focus) } }

    @Test
    fun beforeTheyLoadItSaysLoadingNotNone() {
        show(null)
        compose.onNodeWithText("Loading…").assertIsDisplayed()
        compose.onNodeWithText("Off").assertDoesNotExist()
    }

    @Test
    fun aTimeThatIsNotOnSaysOff() {
        show(FocusSettings())
        compose.onNodeWithText("Bedtime").assertIsDisplayed()
        compose.onNodeWithText("School").assertIsDisplayed()
        compose.onAllNodesWithText("Off").assertCountEquals(2)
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
        compose.onNodeWithText("8:00 AM to 3:30 PM, weekdays").assertIsDisplayed()
        compose.onNodeWithText("Bedtime").assertIsDisplayed()
        compose.onNodeWithText("9:00 PM to 7:00 AM, every day").assertIsDisplayed()
    }

    @Test
    fun showsTimesTheChildAdded() {
        val lunch = FocusWindow(enabled = true, startMinute = 12 * 60, endMinute = 13 * 60, days = setOf(6, 7))
        show(FocusSettings(quietTimes = listOf(lunch)))
        compose.onNodeWithText("Quiet time, yours").assertIsDisplayed()
        compose.onNodeWithText("12:00 PM to 1:00 PM, weekends").assertIsDisplayed()
    }
}
