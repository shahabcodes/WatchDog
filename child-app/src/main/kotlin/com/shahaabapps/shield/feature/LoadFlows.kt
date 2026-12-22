package com.shahaabapps.shield.feature

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen

/** The wait before the first retry of a failed flow; it doubles each time. */
internal const val RETRY_FIRST_MS = 1_000L

/** The longest wait between retries. */
internal const val RETRY_MAX_MS = 30_000L

/** Doubling stops here: 1s shifted 5 times is already past [RETRY_MAX_MS]. */
private const val RETRY_MAX_DOUBLINGS = 5L

/** How long to wait before retry number [attempt] (0 = the first): 1s, 2s, 4s… up to 30s. */
internal fun retryDelayMs(attempt: Long): Long =
    (RETRY_FIRST_MS shl attempt.coerceIn(0L, RETRY_MAX_DOUBLINGS).toInt()).coerceAtMost(RETRY_MAX_MS)

/**
 * Subscribes again after an error, with a growing pause, instead of ending the
 * flow. What already arrived stays on screen meanwhile; nothing is made up.
 */
internal fun <T> Flow<T>.retrying(): Flow<T> = retryWhen { _, attempt ->
    delay(retryDelayMs(attempt))
    true
}

/**
 * This flow with "not loaded yet" said plainly: null until the first real value,
 * and still null (retrying) after an error, never a default that reads as "off".
 */
internal fun <T : Any> Flow<T>.loaded(): Flow<T?> = retrying().map<T, T?> { it }.onStart { emit(null) }
