package com.shahaabapps.watchdog.messaging

import com.shahaabapps.core.model.BlockAttemptReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PushTextTest {

    @Test fun acceptsRealPackageNames() {
        assertEquals("com.google.android.youtube", validPackageOrNull(" com.google.android.youtube "))
    }

    @Test fun rejectsNonPackages() {
        assertNull(validPackageOrNull(null))
        assertNull(validPackageOrNull("youtube"))
        assertNull(validPackageOrNull("com.app; rm -rf"))
    }

    @Test fun cleanLabelStripsLinksAndNewlines() {
        assertEquals("Sign in at now", cleanPushLabel("Sign in at https://evil.example\n now"))
        assertNull(cleanPushLabel("  www.evil.example  "))
    }

    @Test fun cleanLabelCapsLength() {
        val label = cleanPushLabel("a".repeat(80))!!
        assertEquals(60, label.length)
        assertEquals('…', label.last())
        assertEquals("a".repeat(60), cleanPushLabel("a".repeat(60)))
    }

    @Test fun everyReasonHasText() {
        BlockAttemptReason.entries.forEach { assertTrue(blockReasonText(it).isNotBlank()) }
        assertEquals(WatchdogMessagingService.UPDATED_OUTSIDE, blockReasonText(BlockAttemptReason.SIDELOAD_UPDATED))
        assertEquals("Blocked by you", blockReasonText(BlockAttemptReason.BLOCKED))
    }

    @Test fun blockAttemptCountsTries() {
        assertEquals(
            "Leo tried to open Chrome" to "Daily limit reached · tried 3 times",
            blockAttemptPushText("Leo", "Chrome", BlockAttemptReason.LIMIT, 3),
        )
        assertEquals("Leo tried to open Chrome" to "Blocked by you", blockAttemptPushText("Leo", "Chrome", BlockAttemptReason.BLOCKED, 1))
    }

    @Test fun sideloadUpdateIsNotATry() {
        val (title, body) = blockAttemptPushText("Leo", "Chrome", BlockAttemptReason.SIDELOAD_UPDATED, 4)
        assertEquals("Leo updated Chrome", title)
        assertEquals(WatchdogMessagingService.UPDATED_OUTSIDE, body)
    }

    @Test fun geofenceText() {
        assertEquals("Leo left Home" to "Leo just left Home.", geofencePushText("Leo", left = true, place = "Home"))
        assertEquals("Leo arrived at School" to "Leo just arrived at School.", geofencePushText("Leo", left = false, place = "School"))
    }

    @Test fun requestWithKindLeadsWithApp() {
        val data = mapOf("kind" to "SUPERVISED_ACCESS", "appLabel" to "YouTube", "childName" to "Leo")
        assertEquals("YouTube · Leo" to "Asks to use it with supervision", requestPushText(data, ""))
    }

    @Test fun requestNamesThePhone() {
        val data = mapOf("kind" to "SUPERVISED_ACCESS", "appLabel" to "YouTube", "childName" to "Leo")
        assertEquals("Asks to use it with supervision · on Tablet", requestPushText(data, "Tablet").second)
    }

    @Test fun requestWithoutKindFallsBack() {
        assertEquals("A new request" to "Approve it or tap Not now.", requestPushText(emptyMap(), ""))
        assertEquals("Hi" to "There", requestPushText(mapOf("kind" to "NOPE", "title" to "Hi", "body" to "There"), ""))
    }
}
