package com.shahaabapps.core.firebase

import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.HttpsCallableReference
import com.google.firebase.functions.HttpsCallableResult
import com.shahaabapps.core.common.Diag
import kotlinx.coroutines.tasks.await
import java.io.IOException

/** Longest error message (in characters) copied into a call's log line. */
private const val MAX_MESSAGE_CHARS = 200

/** A Cloud Function couldn't be reached (no internet, timeout). */
class OfflineException(cause: Throwable? = null) : IOException("No internet connection. Connect and try again.", cause)

/**
 * Calls a Cloud Function, turning connection failures into [OfflineException].
 * Offline, the Functions SDK reports a bare "INTERNAL" (or UNAVAILABLE /
 * DEADLINE_EXCEEDED), which users saw as "INTERNAL"; errors the function itself
 * raises keep their own message.
 */
suspend fun HttpsCallableReference.callSafely(data: Any? = null, name: String = "function"): HttpsCallableResult {
    val start = System.currentTimeMillis()
    return try {
        (if (data == null) call() else call(data)).await().also {
            Diag.info("call", "$name ok ${System.currentTimeMillis() - start}ms")
        }
    } catch (e: FirebaseFunctionsException) {
        val ms = System.currentTimeMillis() - start
        val offline = e.isConnectionFailure()
        val detail = if (offline) "offline" else "${e.code}: ${e.message.orEmpty().take(MAX_MESSAGE_CHARS)}"
        Diag.warn("call", "$name $detail ${ms}ms")
        throw if (offline) OfflineException(e) else e
    } catch (e: IOException) {
        Diag.warn("call", "$name offline ${System.currentTimeMillis() - start}ms")
        throw OfflineException(e)
    }
}

private fun FirebaseFunctionsException.isConnectionFailure(): Boolean {
    if (code == FirebaseFunctionsException.Code.UNAVAILABLE ||
        code == FirebaseFunctionsException.Code.DEADLINE_EXCEEDED
    ) return true
    var c: Throwable? = cause
    while (c != null) {
        if (c is IOException) return true
        c = c.cause
    }
    // The SDK's own wrapper for transport errors has no server-supplied message.
    return code == FirebaseFunctionsException.Code.INTERNAL && (message == null || message == "INTERNAL")
}
