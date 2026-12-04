package com.shahaabapps.core.common

import kotlinx.coroutines.CancellationException

/**
 * A lightweight result type for operations that can fail, avoiding exceptions
 * crossing layer boundaries.
 */
sealed interface AppResult<out T> {
    data class Success<out T>(val data: T) : AppResult<T>
    data class Failure(val error: Throwable) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Failure -> this
}

inline fun <T> runCatchingResult(block: () -> T): AppResult<T> = runCatching(block).fold(
    onSuccess = { AppResult.Success(it) },
    onFailure = { t ->
        if (t is CancellationException) throw t
        // Inlined, so this trace starts in the caller: it names the failing call when
        // the error itself was raised on a library thread (it logged "?").
        Diag.failure(t, callSite = Throwable("call site"))
        AppResult.Failure(t)
    },
)
