package com.shahaabapps.watchdog.messaging

import com.shahaabapps.core.model.RequestKind
import org.junit.Assert.assertEquals
import org.junit.Test

class AskTextTest {

    @Test
    fun `notification leads with the app, then the child`() {
        assertEquals("YouTube · Leo", AskText.notificationTitle(RequestKind.SUPERVISED_ACCESS, "YouTube", "Leo"))
        assertEquals("Asks to use it with screenshots", AskText.notificationText(RequestKind.SUPERVISED_ACCESS, "YouTube", 0))
    }

    @Test
    fun `asks without an app are titled with the child only`() {
        assertEquals("Leo", AskText.notificationTitle(RequestKind.EXTEND_BEDTIME, "", "Leo"))
        assertEquals("Leo", AskText.notificationTitle(RequestKind.MORE_TIME, "", "Leo"))
        assertEquals("Asks to stay up 15 more minutes", AskText.notificationText(RequestKind.EXTEND_BEDTIME, "", 15))
    }

    @Test
    fun `card title and widget line name the app`() {
        assertEquals("YouTube — with screenshots", AskText.cardTitle(RequestKind.SUPERVISED_ACCESS, "YouTube", 0))
        assertEquals("YouTube — 15 more min", AskText.cardTitle(RequestKind.MORE_TIME, "YouTube", 15))
        assertEquals("asks for 15 more minutes on YouTube", AskText.asks(RequestKind.MORE_TIME, "YouTube", 15))
    }

    @Test
    fun `quick approve grants what was asked, else half an hour, never for lasting changes`() {
        assertEquals(15, AskText.quickApproveMinutes(RequestKind.MORE_TIME, 15))
        assertEquals(30, AskText.quickApproveMinutes(RequestKind.UNLOCK_APP, 0))
        assertEquals(0, AskText.quickApproveMinutes(RequestKind.SUPERVISED_ACCESS, 0))
        assertEquals(0, AskText.quickApproveMinutes(RequestKind.ALLOW_INSTALL, 0))
        assertEquals(0, AskText.quickApproveMinutes(RequestKind.LIFT_HOURS, 0))
    }

    @Test
    fun `durations read plainly`() {
        assertEquals("30 min", AskText.duration(30))
        assertEquals("1 hour", AskText.duration(60))
        assertEquals("2 hours", AskText.duration(120))
        assertEquals("1 h 30 min", AskText.duration(90))
    }
}
