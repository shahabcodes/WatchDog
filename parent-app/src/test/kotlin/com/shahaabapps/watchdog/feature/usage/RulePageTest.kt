package com.shahaabapps.watchdog.feature.usage

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An app's rule page, run on the JVM (no phone). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-xhdpi")
// Native graphics: a sheet sits in a layer whose matrix Robolectric's legacy graphics can't invert, so taps never reach it.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RulePageTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = InstalledApp(packageName = "com.yt", label = "YouTube")
    private val saved = mutableListOf<RuleDraft>()
    private var removed = 0
    private var closed = 0
    private var undone = 0

    private val actions = RulePageActions(
        onBack = { closed++ },
        onSave = { _, draft, _ -> saved += draft },
        onRemove = { removed++ },
        onViewShots = {},
        onLiftHours = {},
        onKeepHours = {},
        onRemovePhoneHours = {},
        onUndo = { undone++ },
    )

    private fun ready(rule: AppRule? = null, newApp: Boolean = false, newAppsBlocked: Boolean = false) =
        RulePageState.Ready(app, rule, minutesToday = 65, newApp = newApp, newAppsBlocked = newAppsBlocked)

    private fun show(page: RulePageState, notice: RuleNotice? = null) {
        compose.setContent {
            AppTheme {
                RulePage(page = page, child = RulePageChild("Emma", shotsToday = 3), hoursAsk = null, notice = notice, actions = actions)
            }
        }
    }

    /** The switch titled [title]: its text sits inside the one clickable box. */
    private fun toggle(title: String) = compose.onNode(isToggleable() and hasText(title))

    private fun tile(title: String) = compose.onNode(hasClickAction() and hasText(title))

    /** Folds "Screenshots and safety" open, where the four switch tiles are. */
    private fun openSafety() {
        tile("Screenshots and safety").performScrollTo().performClick()
    }

    private val rule = AppRule(
        packageName = "com.yt", appLabel = "YouTube", dailyLimitMinutes = 60,
        schedule = listOf(TimeWindow(21 * 60, 7 * 60)), scheduleBlocks = true, noFloating = true,
    )

    @Test
    fun showsTheLoadedRuleInWords() {
        show(ready(rule))
        compose.onNodeWithText("YouTube").assertIsDisplayed()
        compose.onNodeWithText("Emma").assertIsDisplayed()
        compose.onNodeWithText("1 h 5 min used today, time is up").assertIsDisplayed()
        compose.onNodeWithText("YouTube: 1 hour a day, not from 9 pm to 7 am, no floating video.").assertIsDisplayed()
        toggle("Open").assertIsOn()
        compose.onNodeWithText("1 h").assertIsSelected()
        compose.onNodeWithText("Closed 9 PM to 7 AM").assertIsDisplayed()
        compose.onNodeWithText("No floating video").assertIsDisplayed()
        // The four switches are folded away until their row is opened.
        compose.onNodeWithText("No private tabs").assertDoesNotExist()
        openSafety()
        toggle("No floating video").assertIsOn()
        toggle("No private tabs").assertIsOff()
        toggle("Screenshots").assertIsOff()
        assertTrue(saved.isEmpty())
    }

    @Test
    fun thePageScrollsAndEndsWithWhatElseCanBeDone() {
        // The page is the design's, taller than one screen: its last rows are reached by scrolling.
        show(ready(rule))
        compose.onNodeWithText("15 minutes now").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Emma can use it right away").assertIsDisplayed()
        compose.onNodeWithText("Screenshots of this app").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("3 today").assertIsDisplayed()
        compose.onNodeWithText("Remove every rule for this app").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun fifteenMinutesNowIsOnlyForAnOpenAppWithATimeADay() {
        var given = 0
        val giving = RulePageActions(
            onBack = {}, onSave = { _, _, _ -> }, onRemove = {}, onViewShots = {}, onLiftHours = {}, onKeepHours = {},
            onRemovePhoneHours = {}, onUndo = {}, onGiveNow = { given++ },
        )
        compose.setContent {
            AppTheme { RulePage(page = ready(rule), child = RulePageChild("Emma"), hoursAsk = null, notice = null, actions = giving) }
        }
        compose.onNodeWithText("15 minutes now").performScrollTo().performClick()
        assertEquals(1, given)
    }

    @Test
    fun anAppWithoutATimeADayHasNoFifteenMinutesNow() {
        show(ready())
        compose.onNodeWithText("15 minutes now").assertDoesNotExist()
        compose.onNodeWithText("Screenshots of this app").assertExists()
    }

    @Test
    fun nothingCanBeChangedWhileTheRuleLoads() {
        show(RulePageState.Loading(app))
        compose.onNodeWithText("YouTube").assertIsDisplayed()
        compose.onNodeWithText("Loading this app's rule…").assertIsDisplayed()
        compose.onNodeWithText("Open").assertDoesNotExist()
        compose.onNodeWithText("Time a day").assertDoesNotExist()
        compose.onNodeWithText("Remove every rule for this app").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun blockingSavesAtOnceAndKeepsTheRest() {
        show(ready(rule))
        toggle("Open").performClick()
        assertEquals(listOf(ready(rule).start.copy(access = Access.BLOCKED)), saved)
        compose.onNodeWithText("YouTube is closed. It can't be opened at all.").assertIsDisplayed()
        // The card now says so in its title.
        toggle("Closed").assertIsOff()
        compose.onNodeWithText("Open").assertDoesNotExist()
        // The rest stays as it was, but can't be changed while the app is closed.
        compose.onNodeWithText("1 h").assertIsNotEnabled()
        tile("Hours").assertIsNotEnabled()
        tile("Screenshots and safety").assertIsNotEnabled()
        // Opening it again brings the same limit back.
        toggle("Closed").performClick()
        assertEquals(Access.ALLOWED, saved.last().access)
        assertEquals(60, saved.last().limit)
    }

    @Test
    fun aSwitchTileSavesInOneTap() {
        show(ready(rule))
        openSafety()
        toggle("No private tabs").performScrollTo().performClick()
        assertEquals(listOf(ready(rule).start.copy(closeWhenHidden = true)), saved)
        toggle("No private tabs").assertIsOn()
        compose.onNodeWithText("Closes when hidden").assertIsDisplayed()
        toggle("No floating video").performClick()
        assertEquals(false, saved.last().noFloating)
        assertEquals(true, saved.last().closeWhenHidden)
    }

    @Test
    fun aTimeChipSetsTheDailyLimitInOneTap() {
        show(ready())
        compose.onNodeWithText("No limit").assertIsSelected()
        compose.onNodeWithText("30 m").performClick()
        assertEquals(30, saved.single().limit)
        compose.onNodeWithText("30 m").assertIsSelected()
        compose.onNodeWithText("YouTube: 30 minutes a day.").assertIsDisplayed()
    }

    @Test
    fun aTimeAddedUnderCustomSavesAtOnceAsOpenHoursOnEveryDay() {
        show(ready())
        compose.onNodeWithText("Open all day").assertIsDisplayed()
        tile("Hours").performClick()
        compose.onNodeWithText("Custom").performScrollTo().performClick()
        compose.onNodeWithText("Add a time").performScrollTo().performClick()
        // The first time is 3 PM to 8 PM, every day, saved as open hours.
        assertEquals(listOf(15 * 60 to 20 * 60), saved.single().windows)
        assertEquals(false, saved.single().scheduleBlocks)
        assertTrue(saved.single().everyDay)
        compose.onNodeWithText("Add another time").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun checkPicturesSwitchesInOneTapAndItsStrictnessSavesTogether() {
        show(ready())
        openSafety()
        toggle("Check pictures").performScrollTo().performClick()
        assertEquals(true, saved.single().checkPictures)
        // How strict, and how long closed, are asked at once in a sheet of their own, saved together on Done.
        compose.onNodeWithText("Pictures in YouTube").assertIsDisplayed()
        compose.onNodeWithText("Suggestive too").performClick()
        compose.onNodeWithText("5").performClick()
        assertEquals(1, saved.size)
        compose.onNodeWithText("Done").performClick()
        val draft = saved.last()
        assertEquals(Triple(true, 1, 5), Triple(draft.checkPictures, draft.pictureLevel, draft.pictureHold))
        compose.onNodeWithText("Suggestive too, closed 5 min").assertExists()
        // The same sheet again, from its button.
        compose.onNodeWithText("Change how strict pictures are").performScrollTo().performClick()
        compose.onNodeWithText("Pictures in YouTube").assertIsDisplayed()
        // Switching the check off asks nothing.
        compose.onNodeWithText("Done").performClick()
        toggle("Check pictures").performScrollTo().performClick()
        assertEquals(false, saved.last().checkPictures)
        compose.onNodeWithText("Pictures in YouTube").assertDoesNotExist()
    }

    @Test
    fun screenshotsSwitchOnAsATileAndShowTheirRate() {
        show(ready())
        openSafety()
        compose.onNodeWithText("A screenshot every").assertDoesNotExist()
        toggle("Screenshots").performScrollTo().performClick()
        assertEquals(Access.WATCHED, saved.single().access)
        compose.onNodeWithText("30 sec").performScrollTo().performClick()
        assertEquals(30, saved.last().watchEvery)
        compose.onNodeWithText("One twice a minute").assertExists()
    }

    @Test
    fun removingEveryRuleAsksFirst() {
        show(ready(rule))
        tile("Remove every rule for this app").performScrollTo().performClick()
        compose.onNodeWithText("Remove rule?").assertIsDisplayed()
        assertEquals(0, removed)
        compose.onNodeWithText("Remove").performClick()
        assertEquals(1, removed)
    }

    @Test
    fun thereIsNoRuleToRemoveFromAnAppWithoutOne() {
        show(ready())
        compose.onNodeWithText("YouTube is open all day, with no limit.").assertIsDisplayed()
        compose.onNodeWithText("Remove every rule for this app").assertDoesNotExist()
    }

    @Test
    fun aNewAppIsKeptAsItIsHeldWithOneTap() {
        show(ready(newApp = true))
        compose.onNodeWithText("YouTube is new. It's open with screenshots until you choose.").assertIsDisplayed()
        openSafety()
        toggle("Screenshots").assertIsOn()
        compose.onNodeWithText("Keep screenshots on").performScrollTo().performClick()
        assertEquals(Access.WATCHED, saved.single().access)
    }

    @Test
    fun aNewAppsChoiceSavesEvenWhenItIsTheOneShown() {
        show(ready(newApp = true, newAppsBlocked = true))
        toggle("Closed").assertIsOff()
        compose.onNodeWithText("Keep it closed").performScrollTo().performClick()
        assertEquals(Access.BLOCKED, saved.single().access)
    }

    @Test
    fun holdingATileExplainsIt() {
        show(ready())
        openSafety()
        toggle("No private tabs").performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("Close when the screen is hidden.").assertIsDisplayed()
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("OK").performClick()
        toggle("Open").performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithText("Not open: can't be opened at all.", substring = true).assertIsDisplayed()
        assertTrue(saved.isEmpty())
    }

    @Test
    fun theLastChangeShowsOverThePageWithUndo() {
        show(ready(rule), notice = RuleNotice("YouTube is closed") {})
        compose.onNodeWithText("YouTube is closed").assertIsDisplayed()
        compose.onNodeWithText("Undo").performClick()
        assertEquals(1, undone)
    }
}
