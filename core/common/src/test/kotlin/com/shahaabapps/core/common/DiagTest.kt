package com.shahaabapps.core.common

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import java.io.IOException

class DiagTest {

    private val sink = RecordingSink()

    @Before fun install() { Diag.sink = sink }

    @After fun remove() { Diag.sink = null }

    private fun frame(cls: String, method: String = "run", line: Int = 1) = StackTraceElement(cls, method, "F.kt", line)

    private fun <T : Throwable> T.at(vararg frames: StackTraceElement): T = apply { stackTrace = arrayOf(*frames) }

    @Test fun levelsAndAction() {
        Diag.info("t", "i")
        Diag.warn("t", "w")
        Diag.error("t", "e")
        Diag.action("ring")
        Diag.action("ring", "child=1")
        assertEquals(
            listOf(
                RecordingSink.Entry(Diag.Level.INFO, "t", "i", null),
                RecordingSink.Entry(Diag.Level.WARN, "t", "w", null),
                RecordingSink.Entry(Diag.Level.ERROR, "t", "e", null),
                RecordingSink.Entry(Diag.Level.INFO, "action", "ring", null),
                RecordingSink.Entry(Diag.Level.INFO, "action", "ring child=1", null),
            ),
            sink.entries,
        )
    }

    @Test fun noSinkDropsQuietly() {
        Diag.sink = null
        Diag.failure(IllegalStateException("x"))
        Diag.info("t", "i")
    }

    @Test fun failurePicksTheFirstAppFrameOutsideCommon() {
        val t = IllegalStateException("bad").at(
            frame("java.util.ArrayList", "get"),
            frame("com.shahaabapps.core.common.AppResultKt", "runCatchingResult"),
            frame("com.shahaabapps.watchdog.feature.usage.UsageViewModel", "save", 42),
            frame("com.shahaabapps.core.firebase.Other", "later", 7),
        )
        Diag.failure(t)
        val entry = sink.entries.single()
        assertEquals(Diag.Level.ERROR, entry.level)
        assertEquals("fail", entry.tag)
        assertEquals("UsageViewModel.save:42 IllegalStateException: bad", entry.message)
        assertSame(t, entry.t)
    }

    @Test fun failureFallsBackToTheCallSite() {
        val t = IllegalStateException("bad").at(frame("com.google.Lib", "call"))
        val callSite = Throwable().at(
            frame("com.shahaabapps.core.common.Diag", "failure"),
            frame("com.shahaabapps.shield.Kid", "load", 9),
        )
        Diag.failure(t, callSite)
        assertEquals("Kid.load:9 IllegalStateException: bad", sink.entries.single().message)
    }

    @Test fun failureWithoutAnAppFrameSaysUnknown() {
        Diag.failure(IllegalStateException().at(frame("com.google.Lib")), Throwable().at(frame("java.lang.Thread")))
        assertEquals("? IllegalStateException: ", sink.entries.single().message)
    }

    @Test fun failureTrimsLongMessages() {
        Diag.failure(IllegalStateException("x".repeat(500)).at())
        assertEquals("? IllegalStateException: " + "x".repeat(200), sink.entries.single().message)
    }

    @Test fun connectionFailuresAreWarnings() {
        Diag.failure(RuntimeException("wrapped", IOException("no network")).at())
        val wrapped = sink.entries.single()
        assertEquals(Diag.Level.WARN, wrapped.level)
        assertNull(wrapped.t)

        sink.entries.clear()
        Diag.failure(ClientOfflineException().at())
        assertEquals(Diag.Level.WARN, sink.entries.single().level)
    }

    private class ClientOfflineException : RuntimeException("offline")
}
