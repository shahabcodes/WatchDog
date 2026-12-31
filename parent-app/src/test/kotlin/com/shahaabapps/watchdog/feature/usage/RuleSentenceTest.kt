package com.shahaabapps.watchdog.feature.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RuleSentenceTest {

    private fun draft(
        access: Access = Access.ALLOWED,
        limit: Int? = null,
        windows: List<Pair<Int, Int>> = emptyList(),
        blocks: Boolean = false,
    ) = RuleDraft(access = access, watchEvery = DEFAULT_WATCH_SECONDS, limit = limit, windows = windows, scheduleBlocks = blocks)

    private val night = 21 * 60 to 7 * 60

    @Test
    fun `times are said the short way`() {
        assertEquals("9 pm", spokenTime(21 * 60))
        assertEquals("7:30 am", spokenTime(7 * 60 + 30))
        assertEquals("12:05 am", spokenTime(5))
        assertEquals("noon", spokenTime(12 * 60))
        assertEquals("midnight", spokenTime(0))
        assertEquals("midnight", spokenTime(24 * 60))
    }

    @Test
    fun `durations are said in words`() {
        assertEquals("15 minutes", spokenDuration(15))
        assertEquals("1 hour", spokenDuration(60))
        assertEquals("2 hours", spokenDuration(120))
        assertEquals("1 hour 30 minutes", spokenDuration(90))
        assertEquals("2 hours 1 minute", spokenDuration(121))
    }

    @Test
    fun `no rule reads as open all day`() {
        assertEquals("Calculator is open all day, with no limit.", ruleSentence("Calculator", draft()))
        assertEquals("This app is open all day, with no limit.", ruleSentence("", draft()))
    }

    @Test
    fun `a limit and blocked hours read in one line`() {
        assertEquals(
            "YouTube: 1 hour a day, not from 9 pm to 7 am.",
            ruleSentence("YouTube", draft(limit = 60, windows = listOf(night), blocks = true)),
        )
        assertEquals("YouTube: 45 minutes a day.", ruleSentence("YouTube", draft(limit = 45)))
    }

    @Test
    fun `allowed hours read as only from`() {
        assertEquals(
            "YouTube: only from 8 am to 11 am and 3 pm to 5:30 pm.",
            ruleSentence("YouTube", draft(windows = listOf(480 to 660, 900 to 1050))),
        )
        assertEquals(
            "not from 8 am to 11 am, noon to 1 pm or 9 pm to 7 am",
            spokenTimes(listOf(480 to 660, 720 to 780, night), blocks = true),
        )
    }

    @Test
    fun `an empty time does not count`() {
        assertNull(spokenTimes(listOf(600 to 600), blocks = true))
        assertEquals("YouTube is open all day, with no limit.", ruleSentence("YouTube", draft(windows = listOf(600 to 600))))
        assertEquals("Any time", timesTileValue(listOf(600 to 600), blocks = false))
    }

    @Test
    fun `blocked says so and nothing else`() {
        val blocked = draft(access = Access.BLOCKED, limit = 60, windows = listOf(night), blocks = true).copy(noFloating = true)
        assertEquals("TikTok is closed. It can't be opened at all.", ruleSentence("TikTok", blocked))
    }

    @Test
    fun `supervised and the switches are listed`() {
        val all = draft(access = Access.WATCHED).copy(noFloating = true, closeWhenHidden = true, checkPictures = true)
        assertEquals(
            "Chrome: open all day, with screenshots, no floating video, no private tabs, pictures checked.",
            ruleSentence("Chrome", all),
        )
        assertEquals("Chrome: 2 hours a day, with screenshots.", ruleSentence("Chrome", draft(access = Access.WATCHED, limit = 120)))
        assertEquals("Chrome: open all day, no floating video.", ruleSentence("Chrome", draft().copy(noFloating = true)))
    }

    @Test
    fun `a new app says what holds it until the parent chooses`() {
        assertEquals(
            "Snapchat is new. It's open with screenshots until you choose.",
            ruleSentence("Snapchat", draft(access = Access.WATCHED), reviewing = true),
        )
        assertEquals(
            "Snapchat is new. It's closed until you choose.",
            ruleSentence("Snapchat", draft(access = Access.BLOCKED), reviewing = true),
        )
        assertEquals("Keep screenshots on", keepReviewLabel(Access.WATCHED))
        assertEquals("Keep it closed", keepReviewLabel(Access.BLOCKED))
        assertEquals("Allow it", keepReviewLabel(Access.ALLOWED))
    }

    @Test
    fun `each tile says its value in a word or two`() {
        assertEquals("No limit", limitTileValue(null))
        assertEquals("15 min", limitTileValue(15))
        assertEquals("1 hour", limitTileValue(60))
        assertEquals("3 hours", limitTileValue(180))
        assertEquals("1h 30m", limitTileValue(90))
        assertEquals("Any time", timesTileValue(emptyList(), blocks = true))
        assertEquals("Not after 9 pm", timesTileValue(listOf(night), blocks = true))
        assertEquals("Not 3 pm – 5 pm", timesTileValue(listOf(900 to 1020), blocks = true))
        assertEquals("Only 8 am – 11 am", timesTileValue(listOf(480 to 660), blocks = false))
        assertEquals("Only 9 pm – 7 am", timesTileValue(listOf(night), blocks = false))
        assertEquals("2 closed times", timesTileValue(listOf(night, 900 to 1020), blocks = true))
        assertEquals("2 open times", timesTileValue(listOf(night, 900 to 1020), blocks = false))
        assertEquals("Off", picturesTileValue(on = false, holdMinutes = 5))
        assertEquals("On · 5 min", picturesTileValue(on = true, holdMinutes = 5))
        assertEquals("On · 1 h", picturesTileValue(on = true, holdMinutes = 60))
        assertEquals("One every minute", screenshotsValue(60))
        assertEquals("One every 5 minutes", screenshotsValue(300))
        assertEquals("One twice a minute", screenshotsValue(30))
        assertEquals("One 4 times a minute", screenshotsValue(15))
    }

    @Test
    fun `hours added on the phone are part of the sentence`() {
        val phone = "closed 4:00 PM – 6:00 PM"
        assertEquals(
            "Calendar is open all day, with no limit. On the phone: closed 4:00 PM – 6:00 PM.",
            ruleSentence("Calendar", draft(), phoneHours = phone),
        )
        // A blocked app is closed all day: the phone's hours add nothing.
        assertEquals(
            "Calendar is closed. It can't be opened at all.",
            ruleSentence("Calendar", draft(access = Access.BLOCKED), phoneHours = phone),
        )
    }
}
