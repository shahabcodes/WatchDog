package com.shahaabapps.core.common

import kotlinx.coroutines.CancellationException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class AppResultTest {

    private val sink = RecordingSink()

    @Before fun install() { Diag.sink = sink }

    @After fun remove() { Diag.sink = null }

    @Test fun mapTransformsSuccess() =
        assertEquals(AppResult.Success(4), AppResult.Success(2).map { it * 2 })

    @Test fun mapKeepsFailure() {
        val failure = AppResult.Failure(IllegalStateException("x"))
        var called = false
        val mapped = failure.map { called = true }
        assertSame(failure, mapped)
        assertTrue(!called)
    }

    @Test fun runCatchingWrapsAValue() {
        assertEquals(AppResult.Success("ok"), runCatchingResult { "ok" })
        assertTrue(sink.entries.isEmpty())
    }

    @Test fun runCatchingWrapsAndLogsAnError() {
        val boom = IllegalArgumentException("boom")
        val result = runCatchingResult { throw boom }
        assertEquals(AppResult.Failure(boom), result)
        val entry = sink.entries.single()
        assertEquals(Diag.Level.ERROR, entry.level)
        assertEquals("fail", entry.tag)
        assertSame(boom, entry.t)
        assertTrue(entry.message, entry.message.endsWith("IllegalArgumentException: boom"))
    }

    @Test fun runCatchingRethrowsCancellation() {
        val cancel = CancellationException("stop")
        try {
            runCatchingResult { throw cancel }
            fail("cancellation was swallowed")
        } catch (e: CancellationException) {
            assertSame(cancel, e)
        }
        assertTrue(sink.entries.isEmpty())
    }

    @Test fun runCatchingWrapsErrorsToo() {
        val err = StackOverflowError()
        assertEquals(AppResult.Failure(err), runCatchingResult { throw err })
    }
}

/** Collects what [Diag] logs. */
class RecordingSink : Diag.Sink {
    data class Entry(val level: Diag.Level, val tag: String, val message: String, val t: Throwable?)

    val entries = mutableListOf<Entry>()

    override fun log(level: Diag.Level, tag: String, message: String, t: Throwable?) {
        entries += Entry(level, tag, message, t)
    }
}
