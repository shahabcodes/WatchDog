package com.shahaabapps.watchdog.messaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerWordsTest {

    // Copied from functions/test/push.test.js (ALERT_KINDS), which checks it against every
    // notifyParents call in functions/index.js, pairing.js, monitor.js and lib/update.js.
    private val alertKinds = listOf(
        "appKeyChanged", "appOlder", "appUpdated", "appUpdatedRules", "computerOff", "noContact", "notProtected", "parentLinked",
        "phoneBack", "protectionChanged", "removalApproved", "removalDeclined", "removalRequested", "restoreCancelled",
        "restoreDone", "restorePending", "restored", "ringStopped", "travelling",
    )

    // Copied from CHILD_LOCK_TEXT in functions/index.js.
    private val childLockKinds = listOf(
        "APP_BLOCK", "APP_LIMIT", "APP_HOURS", "APP_ALLOWED_HOURS", "APP_SUPERVISE", "QUIET_TIME", "INSTALL_BLOCK",
        "INSTALL_ALL", "PROTECTION",
    )

    // Copied from GUARD_LABELS and PERSISTENT_GUARDS in functions/monitor.js.
    private val guardChanges = listOf("accessibility", "usageAccess", "admin", "clockOk", "gpsGenuine", "adbOff", "parentKeysOk")
    private val guardNames = listOf("admin", "accessibility", "usageAccess")

    /** Every fact any alert can carry, so each kind can be built. */
    private val facts = mapOf(
        "childName" to "Leo", "email" to "nadia@example.com", "target" to "adam@example.com", "zone" to "Dubai",
        "homeZone" to "London", "minutes" to "30", "version" to "0.1.407", "build" to "407", "wasVersion" to "0.1.406",
        "wasBuild" to "406", "guards" to "admin",
    )

    @Test fun everyKindTheServerSendsHasWords() {
        assertEquals(alertKinds.sorted(), ServerWords.alerts.keys.sorted())
        alertKinds.forEach { kind ->
            val (title, body) = requireNotNull(ServerWords.alert(facts + ("kind" to kind))) { kind }
            assertTrue(kind, title.isNotBlank() && body.isNotBlank())
            assertTrue(kind, !title.contains('%') && !body.contains('%'))
        }
    }

    @Test fun anAlertAboutAComputerNeverSaysPhone() {
        val onPc = facts + ("device" to "computer")
        // The kinds the server sends with "device" (functions/lib/device.js): what the device itself reported.
        val about = listOf(
            "appKeyChanged", "appOlder", "appUpdated", "appUpdatedRules", "computerOff", "noContact", "notProtected", "phoneBack",
            "protectionChanged", "ringStopped", "travelling",
        )
        about.forEach { kind ->
            val (title, body) = requireNotNull(ServerWords.alert(onPc + ("kind" to kind))) { kind }
            assertTrue(kind, !title.contains("phone") && !body.contains("phone"))
        }
        assertEquals(
            "Leo's computer isn't fully protected" to
                "Leo's Windows account is an administrator, so Okiddo Kids can be removed. Make it a standard account in " +
                "Windows Settings, and keep the administrator password to yourself.",
            ServerWords.alert(onPc + ("kind" to "notProtected")),
        )
        assertEquals("New app on Leo's computer", ServerWords.newApp(onPc + ("label" to "Chrome"))?.first)
        assertTrue(requireNotNull(ServerWords.childLock(onPc + ("kind" to "APP_BLOCK"))).second.contains("computer"))
    }

    @Test fun everyChildLockKindHasWords() {
        assertEquals(childLockKinds.sorted(), ServerWords.childLocks.keys.sorted())
        childLockKinds.forEach { assertNotNull(it, ServerWords.childLock(mapOf("kind" to it, "childName" to "Leo"))) }
    }

    @Test fun everyProtectionHasWords() {
        assertEquals(guardChanges.sorted(), ServerWords.guardChanges.keys.sorted())
        assertEquals(guardNames.sorted(), ServerWords.guardNames.keys.sorted())
    }

    @Test fun unknownOrMissingKindKeepsTheServersWords() {
        assertNull(ServerWords.alert(mapOf("title" to "Hello", "body" to "World")))
        assertNull(ServerWords.alert(facts + ("kind" to "somethingNew")))
        assertNull(ServerWords.childLock(mapOf("kind" to "SOMETHING_NEW", "childName" to "Leo")))
        assertNull(ServerWords.childLock(mapOf("childId" to "c1")))
        assertNull(ServerWords.newApp(mapOf("childId" to "c1", "package" to "com.example.app")))
    }

    @Test fun aMissingFactKeepsTheServersWords() {
        assertNull(ServerWords.alert(mapOf("kind" to "travelling", "childName" to "Leo", "zone" to "Dubai")))
        assertNull(ServerWords.alert(mapOf("kind" to "protectionChanged", "childName" to "Leo", "guards" to "admin,newGuard")))
        assertNull(ServerWords.alert(mapOf("kind" to "notProtected", "childName" to "Leo", "guards" to "")))
    }

    @Test fun saysTheSameAsTheServer() {
        assertEquals(
            "Leo stopped the ring" to "They tapped \"I'm okay\" or pressed a button on their phone.",
            ServerWords.alert(mapOf("kind" to "ringStopped", "childName" to "Leo")),
        )
        assertEquals(
            "Leo's phone isn't fully protected" to
                "On Leo's phone, uninstall protection (device admin), app blocking (accessibility) are off. " +
                // The app names the page as Okiddo Kids calls it today (Me, then Setup); the server's own English, shown
                // by older apps, still says "Protection setup".
                "Open Okiddo Kids on that phone → Me → Setup to turn them on.",
            ServerWords.alert(mapOf("kind" to "notProtected", "childName" to "Leo", "guards" to "admin,accessibility")),
        )
        assertEquals(
            "Okiddo Kids went from build 406 back to 0.1.403. That only happens if Okiddo Kids was removed and " +
                "installed again. Ask why.",
            ServerWords.alert(
                mapOf("kind" to "appOlder", "childName" to "Leo", "version" to "0.1.403", "build" to "403", "wasBuild" to "406"),
            )?.second,
        )
        assertEquals(
            "Leo blocked an app" to "They added it on their phone in Okiddo Kids. Tap to see it. Only you can remove it.",
            ServerWords.childLock(mapOf("kind" to "APP_BLOCK", "childName" to "Leo")),
        )
        assertEquals(
            "New app on Leo's phone" to
                "Chrome was just installed. It's supervised (a screenshot a minute) until you decide. Tap to review it.",
            ServerWords.newApp(mapOf("childName" to "Leo", "label" to "Chrome")),
        )
    }

    @Test fun standInsForAMissingNameOrEmailAreSaidHere() {
        assertEquals(
            "Your child's phone is back" to "Okiddo Kids on your child's phone is checking in again.",
            ServerWords.alert(mapOf("kind" to "phoneBack", "childName" to "your child")),
        )
        assertEquals("Your child stopped the ring", ServerWords.alert(mapOf("kind" to "ringStopped", "childName" to "Your child"))?.first)
        assertEquals(
            "Another parent can now see Leo's location and activity. If you didn't expect this, open Okiddo.",
            ServerWords.alert(mapOf("kind" to "parentLinked", "childName" to "Leo", "email" to "Another parent"))?.second,
        )
    }
}
