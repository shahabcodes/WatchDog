package com.shahaabapps.core.common.flow

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Emits [Unit] at once, then every [periodMs] for as long as it is collected:
 * a clock tick to combine with data that goes stale with time ("2 min ago",
 * an approval that runs out, today's date).
 */
fun tickerFlow(periodMs: Long): Flow<Unit> {
    require(periodMs > 0) { "periodMs must be positive: $periodMs" }
    return flow {
        while (true) {
            emit(Unit)
            delay(periodMs)
        }
    }
}
