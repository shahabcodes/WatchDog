package com.shahaabapps.core.firebase.watch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchShotPagesTest {

    @Test fun asksTheServerOverHttps() {
        assertEquals(
            "https://firestore.googleapis.com/v1/projects/p1/databases/(default)/documents",
            WatchShotPages.documentsUrl("firestore.googleapis.com", ssl = true, project = "p1"),
        )
    }

    @Test fun asksTheLocalEmulatorInTestBuilds() {
        assertTrue(WatchShotPages.documentsUrl("10.0.2.2:8080", ssl = false, project = "p1").startsWith("http://10.0.2.2:8080/v1/"))
    }

    @Test fun listsShotsAfterATimeNewestFirstWithoutTheirImages() {
        val query = WatchShotPages.listQuery(sinceMillis = 1234, limit = 500)
        assertTrue(query.contains(""""select":{"fields":[{"fieldPath":"capturedAtMillis"}]}"""))
        assertTrue(query.contains(""""op":"GREATER_THAN","value":{"integerValue":"1234"}"""))
        assertTrue(query.contains(""""direction":"DESCENDING"}],"limit":500"""))
    }
}
