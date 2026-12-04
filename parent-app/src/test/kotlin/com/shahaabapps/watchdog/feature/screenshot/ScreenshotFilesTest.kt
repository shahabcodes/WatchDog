package com.shahaabapps.watchdog.feature.screenshot

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ScreenshotFilesTest {
    private val now = 10 * 24 * 60 * 60 * 1000L
    private val minute = 60_000L

    @Test fun unknownTimeIsBlank() {
        assertEquals("", relativeTime(0, now))
        assertEquals("", relativeTime(-5, now))
    }

    @Test fun underAMinuteIsJustNow() {
        assertEquals("just now", relativeTime(now - 59_999, now))
    }

    @Test fun minutesHoursDays() {
        assertEquals("1m ago", relativeTime(now - minute, now))
        assertEquals("59m ago", relativeTime(now - 59 * minute, now))
        assertEquals("1h ago", relativeTime(now - 60 * minute, now))
        assertEquals("23h ago", relativeTime(now - 1439 * minute, now))
        assertEquals("1d ago", relativeTime(now - 1440 * minute, now))
        assertEquals("3d ago", relativeTime(now - 3 * 1440 * minute, now))
    }

    @Test fun pngIsPngEverythingElseJpeg() {
        assertEquals("image/png", mimeFor(LocalShot(File("a/1.png"), 1)))
        assertEquals("image/png", mimeFor(LocalShot(File("a/1.PNG"), 1)))
        assertEquals("image/jpeg", mimeFor(LocalShot(File("a/1.jpg"), 1)))
        assertEquals("image/jpeg", mimeFor(LocalShot(File("a/1"), 1)))
    }
}
