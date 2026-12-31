package com.shahaabapps.watchdog.util

import com.shahaabapps.core.model.DevicePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PresenceTest {
    private val now = 1_800_000_000_000L
    private fun ago(minutes: Int) = now - minutes * MINUTE_MS

    /** Last checked in [seen] minutes ago, when it said it was last used [used] minutes ago. */
    private fun phone(seen: Int, used: Int?): Presence =
        checkNotNull(Presence.of(ago(seen), DevicePermissions(reportedAtMillis = ago(seen), lastUsedMillis = used?.let(::ago))))

    private fun said(seen: Int, used: Int?, short: Boolean = false) =
        presenceText(phone(seen, used), now, short)

    @Test fun `a phone in someone's hands is in use now, until its next check-in is missed`() {
        assertEquals("Online, in use now", said(seen = 1, used = 1))
        assertEquals("In use now", said(seen = 2, used = 2, short = true))
        assertEquals("Offline, last seen 6 min ago", said(seen = 6, used = 6))
    }

    @Test fun `an unused phone that answers says when it was last used`() {
        assertEquals("Online, last used 12 min ago", said(seen = 1, used = 12))
        assertEquals("Used 3 h ago", said(seen = 1, used = 180, short = true))
    }

    @Test fun `a phone that never said when it was used is only online`() {
        assertEquals("Online", said(seen = 0, used = null))
    }

    @Test fun `a phone that does not answer says when it was last seen`() {
        assertEquals("Offline, last seen 2 h ago", said(seen = 120, used = 300))
        assertEquals("Offline, 2 h ago", said(seen = 120, used = 300, short = true))
    }

    @Test fun `several devices give one answer`() {
        assertNull(Presence.of(emptyList()))
        assertNull(Presence.of(0L, DevicePermissions(lastUsedMillis = ago(1))))
        // The tablet answers, the phone was used later but is switched off.
        assertEquals(Presence(ago(1), ago(30)), Presence.of(listOf(phone(1, 90), phone(25, 30))))
        // One in use wins, although the other checked in a moment later.
        assertEquals(phone(2, 2), Presence.of(listOf(phone(2, 2), phone(1, 50))))
        // One that was in use when it was switched off an hour ago does not.
        assertEquals(Presence(ago(1), ago(50)), Presence.of(listOf(phone(60, 60), phone(1, 50))))
    }
}
