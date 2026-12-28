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

/** An app's rule page, run on the JVM (no phone). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-xhdpi")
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
            AppTheme { RulePage(page = page, childPhone = "Emma's phone", hoursAsk = null, notice = notice, actions = actions) }
        }
    }

    /** The tile titled [title]: its text sits inside the one clickable box. */
    private fun toggle(title: String) = compose.onNode(isToggleable() and hasText(title))

    private fun tile(title: String) = compose.onNode(hasClickAction() and hasText(title))

    private val rule = AppRule(
        packageName = "com.yt", appLabel = "YouTube", dailyLimitMinutes = 60,
        schedule = listOf(TimeWindow(21 * 60, 7 * 60)), scheduleBlocks = true, noFloating = true,
    )

    @Test
    fun showsTheLoadedRuleInWords() {
        show(ready(rule))
        compose.onNodeWithText("YouTube").assertIsDisplayed()
        compose.onNodeWithText("on Emma's phone").assertIsDisplayed()
        compose.onNodeWithText("Used 1h 5m today, time is up").assertIsDisplayed()
        compose.onNodeWithText("YouTube: 1 hour a day, not from 9 pm to 7 am, no floating player.").assertIsDisplayed()
        toggle("Open").assertIsOn()
        toggle("With screenshots").assertIsOff()
        compose.onNodeWithText("1h").assertIsSelected()
        compose.onNodeWithText("Not after 9 pm").assertIsDisplayed()
        tile("No floating player").assertIsOn()
        tile("Private browsing").assertIsOff()
        assertTrue(saved.isEmpty())
    }

    @Test
    fun fitsOnOneScreenWithoutScrolling() {
        // A 360 x 800 dp phone, less the status bar, the floating tab bar and the gesture bar.
        val room = 800 - 28 - 96 - 24
        show(ready(rule))
        val footer = compose.onNodeWithText("Changes save as you tap.", substring = true).fetchSemanticsNode()
        val bottomDp = footer.boundsInRoot.bottom / compose.density.density
        assertTrue("the page is ${bottomDp.toInt()}dp tall, the room is ${room}dp", bottomDp <= room)
    }

    @Test
    fun nothingCanBeChangedWhileTheRuleLoads() {
        show(RulePageState.Loading(app))
        compose.onNodeWithText("YouTube").assertIsDisplayed()
        compose.onNodeWithText("Loading this app's rule…").assertIsDisplayed()
        compose.onNodeWithText("Open").assertDoesNotExist()
        compose.onNodeWithText("Time a day").assertDoesNotExist()
        compose.onNodeWithText("Remove rule").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun blockingSavesAtOnceAndKeepsTheRest() {
        show(ready(rule))
        toggle("Open").performClick()
        assertEquals(listOf(ready(rule).start.copy(access = Access.BLOCKED)), saved)
        compose.onNodeWithText("YouTube is closed. It can't be opened at all.").assertIsDisplayed()
        toggle("Open").assertIsOff()
        // Screenshots mean nothing for an app that can't be opened.
        compose.onNodeWithText("With screenshots").assertDoesNotExist()
        // The rest stays as it was, but can't be changed while the app is blocked.
        compose.onNodeWithText("1h").assertIsNotEnabled()
        tile("No floating player").assertIsNotEnabled()
        // Opening it again brings the same limit back.
        toggle("Open").performClick()
        assertEquals(Access.ALLOWED, saved.last().access)
        assertEquals(60, saved.last().limit)
    }

    @Test
    fun aSwitchTileSavesInOneTap() {
        show(ready(rule))
        tile("Private browsing").performClick()
        assertEquals(listOf(ready(rule).start.copy(closeWhenHidden = true)), saved)
        tile("Private browsing").assertIsOn()
        compose.onNodeWithText("Not allowed").assertIsDisplayed()
        tile("No floating player").performClick()
        assertEquals(false, saved.last().noFloating)
        assertEquals(true, saved.last().closeWhenHidden)
    }

    @Test
    fun aTimeChipSetsTheDailyLimitInOneTap() {
        show(ready())
        // With no limit the row starts at its end, where "No limit" is; the shorter times are a swipe away.
        compose.onNodeWithText("No limit").assertIsSelected()
        compose.onNodeWithText("30m").performScrollTo().performClick()
        assertEquals(30, saved.single().limit)
        compose.onNodeWithText("30m").assertIsSelected()
        compose.onNodeWithText("YouTube: 30 minutes a day.").assertIsDisplayed()
    }

    @Test
    fun timesSaveOnlyOnDone() {
        show(ready())
        tile("Times").performClick()
        compose.onNodeWithText("Block during").performClick()
        compose.onNodeWithText("Add times").performClick()
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("Done").performClick()
        assertEquals(listOf(NEW_WINDOW), saved.single().windows)
        assertEquals(true, saved.single().scheduleBlocks)
        compose.onNodeWithText("Not 8 am – 11 am").assertIsDisplayed()
    }

    @Test
    fun checkPicturesSavesItsSettingsTogether() {
        show(ready())
        tile("Check pictures").performClick()
        compose.onNodeWithContentDescription("Check pictures").performClick()
        compose.onNodeWithText("Suggestive too").performClick()
        compose.onNodeWithText("5 min").performClick()
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("Done").performClick()
        val draft = saved.single()
        assertEquals(Triple(true, 1, 5), Triple(draft.checkPictures, draft.pictureLevel, draft.pictureHold))
        compose.onNodeWithText("On · 5 min").assertIsDisplayed()
    }

    @Test
    fun supervisedShowsItsScreenshotRate() {
        show(ready())
        compose.onNodeWithText("Screenshots").assertDoesNotExist()
        toggle("With screenshots").performClick()
        assertEquals(Access.WATCHED, saved.single().access)
        compose.onNodeWithText("Screenshots").performClick()
        compose.onNodeWithText("2 a minute").performClick()
        assertEquals(30, saved.last().watchEvery)
        compose.onNodeWithText("About twice a minute").assertIsDisplayed()
    }

    @Test
    fun removeRuleAsksFirst() {
        show(ready(rule))
        tile("Remove rule").performClick()
        compose.onNodeWithText("Remove rule?").assertIsDisplayed()
        assertEquals(0, removed)
        compose.onNodeWithText("Remove").performClick()
        assertEquals(1, removed)
    }

    @Test
    fun thereIsNoRuleToRemoveFromAnAppWithoutOne() {
        show(ready())
        compose.onNodeWithText("YouTube is open all day, with no limit.").assertIsDisplayed()
        compose.onNodeWithText("No rule yet").assertIsDisplayed()
        tile("Remove rule").assertIsNotEnabled()
    }

    @Test
    fun aNewAppIsKeptAsItIsHeldWithOneTap() {
        show(ready(newApp = true))
        compose.onNodeWithText("YouTube is new. It's open with screenshots until you choose.").assertIsDisplayed()
        toggle("With screenshots").assertIsOn()
        compose.onNodeWithText("Keep screenshots on").performClick()
        assertEquals(Access.WATCHED, saved.single().access)
    }

    @Test
    fun aNewAppsChoiceSavesEvenWhenItIsTheOneShown() {
        show(ready(newApp = true, newAppsBlocked = true))
        toggle("Open").assertIsOff()
        compose.onNodeWithText("Keep it closed").performClick()
        assertEquals(Access.BLOCKED, saved.single().access)
    }

    @Test
    fun holdingATileExplainsIt() {
        show(ready())
        tile("Private browsing").performTouchInput { longClick() }
        compose.onNodeWithText("Close when the screen is hidden.").assertIsDisplayed()
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithContentDescription("What is Open?").performClick()
        compose.onNodeWithText("Not open: can't be opened at all.", substring = true).assertIsDisplayed()
    }

    @Test
    fun theLastChangeShowsUnderTheTilesWithUndo() {
        show(ready(rule), notice = RuleNotice("YouTube closed for Emma") {})
        compose.onNodeWithText("YouTube closed for Emma").assertIsDisplayed()
        compose.onNodeWithText("Changes save as you tap.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Undo").performClick()
        assertEquals(1, undone)
    }
}
