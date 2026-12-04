package com.shahaabapps.shield.enforcement

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenshotRepeatTest {

    private val now = 10_000_000L

    private fun action(nonce: Long, last: Long) = RemoteScreenshots.actionFor(nonce, last, now)

    @Test
    fun `the first fresh request captures`() {
        assertEquals(ScreenshotAction.CAPTURE, action(nonce = now - 1_000, last = 0L))
    }

    @Test
    fun `a request already handled is ignored`() {
        assertEquals(ScreenshotAction.IGNORE, action(nonce = now - 1_000, last = now - 1_000))
        assertEquals(ScreenshotAction.IGNORE, action(nonce = now - 5_000, last = now - 1_000))
    }

    @Test
    fun `a stale request is ignored`() {
        assertEquals(ScreenshotAction.IGNORE, action(nonce = now - RemoteScreenshots.REQUEST_FRESH_MS, last = 0L))
        assertEquals(ScreenshotAction.CAPTURE, action(nonce = now - RemoteScreenshots.REQUEST_FRESH_MS + 1, last = 0L))
    }

    @Test
    fun `a repeat request seconds after the last shares that capture`() {
        val last = now - 2_000
        assertEquals(ScreenshotAction.SHARE_LAST, action(nonce = last + 1, last = last))
        assertEquals(ScreenshotAction.SHARE_LAST, action(nonce = last + RemoteScreenshots.SCREENSHOT_REPEAT_MS - 1, last = last))
    }

    @Test
    fun `a request after the repeat window captures again`() {
        val last = now - 10_000
        assertEquals(ScreenshotAction.CAPTURE, action(nonce = last + RemoteScreenshots.SCREENSHOT_REPEAT_MS, last = last))
    }
}
