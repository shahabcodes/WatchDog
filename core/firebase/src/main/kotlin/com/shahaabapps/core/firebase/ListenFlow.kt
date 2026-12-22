package com.shahaabapps.core.firebase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen

private const val FIRST_RETRY_MS = 1_000L
private const val MAX_RETRY_MS = 30_000L
private const val MAX_DOUBLINGS = 5L

/** The wait before listening again after the [attempt]th failure in a row: 1 s, 2 s, 4 s … 30 s. */
internal fun relistenDelayMs(attempt: Long): Long =
    minOf(MAX_RETRY_MS, FIRST_RETRY_MS shl attempt.coerceIn(0, MAX_DOUBLINGS).toInt())

/**
 * A snapshot-listener flow whose failed read is never a value. A Firestore listener
 * that errors is dead, and sending "nothing set" for it made a failed read look like
 * no rules, no focus times, no places. The listener closes with its error instead
 * ([ProducerScope.close]) and is attached again after a wait, so collectors keep the
 * last real value and see the next one when the read works again.
 */
internal fun <T> listenFlow(block: suspend ProducerScope<T>.() -> Unit): Flow<T> =
    callbackFlow(block).retryWhen { cause, attempt ->
        if (cause is CancellationException) return@retryWhen false
        delay(relistenDelayMs(attempt))
        true
    }
