package com.shahaabapps.shield.enforcement

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.screenshot.ScreenshotRepository
import com.shahaabapps.shield.MILLIS_PER_SECOND
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** What to do with a parent's screenshot request. */
internal enum class ScreenshotAction {
    /** Already handled, or too old to act on. */
    IGNORE,

    /** Seconds after the last one: it shares that capture. */
    SHARE_LAST,
    CAPTURE,
}

/**
 * Parent screenshot requests — captured silently via the accessibility
 * screenshot API (no MediaProjection, no on-screen indicator). API 30+.
 */
internal class RemoteScreenshots(
    private val context: Context,
    private val scope: CoroutineScope,
    private val screenshotRepository: ScreenshotRepository,
    private val childId: () -> String?,
    private val grabber: ScreenGrabber,
) {
    private var lastScreenshotNonce = 0L

    /**
     * Act on any request not yet handled (persisted) that is recent, so the
     * first tap works even if it arrived before this listener attached, while
     * stale requests aren't replayed on restart.
     */
    fun start(childId: String) {
        lastScreenshotNonce = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_NONCE, 0L)
        // The instant path is an FCM data message (see ShieldMessagingService);
        // this Firestore listener is the fallback when a push is delayed/undelivered.
        scope.launch {
            screenshotRepository.observeCaptureRequests(childId).collectLatest { nonce ->
                onRequest(nonce)
            }
        }
    }

    /**
     * Triggered by a parent screenshot request — from an FCM data push (instant, even
     * when dozing) or the Firestore listener (fallback). De-dupes on the request nonce
     * (persisted) so the two paths never double-capture the same request, and ignores
     * stale requests. Safe to call from any thread.
     */
    @Synchronized
    fun onRequest(nonce: Long) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val childId = childId() ?: return
        val action = actionFor(nonce, lastScreenshotNonce, TrustedClock.now())
        if (action == ScreenshotAction.IGNORE) return
        lastScreenshotNonce = nonce
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_NONCE, nonce).apply()
        if (action == ScreenshotAction.SHARE_LAST) {
            Diag.info("screenshot", "repeat request shares the last capture")
            return
        }
        captureScreenshot(childId)
    }

    /**
     * Captures the screen via the accessibility screenshot API (API 30+) and uploads
     * it for the parent. No MediaProjection, no consent dialog, no capture indicator —
     * it reuses the already-granted accessibility permission.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun captureScreenshot(childId: String) {
        val started = SystemClock.elapsedRealtime()
        fun took() = "${(SystemClock.elapsedRealtime() - started) / MILLIS_PER_SECOND}s"
        scope.launch { screenshotRepository.reportStatus(childId, "capturing") }
        grabber.grab(SHOT_MAX_WIDTH, SHOT_QUALITY, onError = { error ->
            Diag.warn("screenshot", "capture failed after ${took()}: $error")
            scope.launch { screenshotRepository.reportStatus(childId, error) }
        }) { bytes, hidden ->
            scope.launch {
                if (bytes == null) {
                    if (hidden) {
                        // A secure window (banking, DRM video): say so instead of "failed".
                        Diag.info("screenshot", "app on screen hides it")
                        screenshotRepository.reportStatus(childId, "hidden")
                    }
                    return@launch
                }
                when (val r = screenshotRepository.uploadScreenshot(childId, bytes)) {
                    is AppResult.Success -> {
                        Diag.info("screenshot", "sent ${bytes.size / BYTES_PER_KB}KB in ${took()}")
                        screenshotRepository.reportStatus(childId, "ok ${bytes.size}b")
                    }
                    is AppResult.Failure -> {
                        Diag.warn("screenshot", "upload failed after ${took()}: ${r.error.message}")
                        screenshotRepository.reportStatus(childId, "upload failed: ${r.error.message}")
                    }
                }
            }
        }
    }

    companion object {
        private const val PREFS = "screenshot_state"
        private const val KEY_LAST_NONCE = "last_nonce"

        // Only honour a screenshot request this fresh, so stale requests aren't
        // replayed when the service (re)starts.
        internal const val REQUEST_FRESH_MS = 2 * 60_000L

        /** Requests this close together share one capture (matches the server; was 10 s). */
        internal const val SCREENSHOT_REPEAT_MS = 3_000L

        // On-demand screenshots: sharp enough to read.
        private const val SHOT_MAX_WIDTH = 1000
        private const val SHOT_QUALITY = 80
        private const val BYTES_PER_KB = 1024

        /**
         * What to do with request [nonce] (its send time) when [lastNonce] was the
         * last one handled: only newer, fresh requests count, and a repeat request
         * seconds after the last one shares that capture.
         */
        fun actionFor(nonce: Long, lastNonce: Long, now: Long): ScreenshotAction {
            val recent = now - nonce < REQUEST_FRESH_MS
            if (nonce <= lastNonce || !recent) return ScreenshotAction.IGNORE
            return if (nonce - lastNonce < SCREENSHOT_REPEAT_MS) ScreenshotAction.SHARE_LAST else ScreenshotAction.CAPTURE
        }
    }
}
