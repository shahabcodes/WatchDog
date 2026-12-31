package com.shahaabapps.shield.feature.kid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay

/**
 * The time now, for words like "30m left": read again as time passes and whenever [key], what the words
 * are about, changes. So time a parent just gave is counted from now, and runs down while the page is open.
 */
@Composable
internal fun rememberNow(key: Any?): Long {
    val now by produceState(System.currentTimeMillis(), key) {
        while (true) {
            value = System.currentTimeMillis()
            delay(LOOK_AGAIN_MS)
        }
    }
    return now
}

private const val LOOK_AGAIN_MS = 15_000L
