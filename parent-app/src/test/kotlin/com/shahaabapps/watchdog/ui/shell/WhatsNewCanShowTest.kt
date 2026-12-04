package com.shahaabapps.watchdog.ui.shell

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewCanShowTest {

    @Test
    fun shows_whenNothingElseIsInTheWay() {
        assertTrue(whatsNewCanShow(alreadyShown = false, mfaNoticeShowing = false, deepLinked = false, hasChildren = true))
    }

    @Test
    fun hidden_whenShownNoticeDeepLinkOrNoChildren() {
        assertFalse(whatsNewCanShow(alreadyShown = true, mfaNoticeShowing = false, deepLinked = false, hasChildren = true))
        assertFalse(whatsNewCanShow(alreadyShown = false, mfaNoticeShowing = true, deepLinked = false, hasChildren = true))
        assertFalse(whatsNewCanShow(alreadyShown = false, mfaNoticeShowing = false, deepLinked = true, hasChildren = true))
        assertFalse(whatsNewCanShow(alreadyShown = false, mfaNoticeShowing = false, deepLinked = false, hasChildren = false))
    }
}
