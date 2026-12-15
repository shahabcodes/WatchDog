package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.accessibilityservice.AccessibilityService.TakeScreenshotCallback
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.view.Display
import androidx.annotation.RequiresApi
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/** Takes screenshots through the accessibility screenshot API (API 30+). */
internal class ScreenGrabber(
    private val service: AccessibilityService,
    private val mainHandler: Handler,
) {
    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    /**
     * One screenshot of the whole screen as JPEG. [onResult] gets the bytes, or null
     * with hidden = true when a secure window (banking, DRM video) blocks capture.
     * Other failures go to [onError] as a status line ("decode failed", …).
     */
    @SuppressLint("NewApi") // checked at the top
    fun grab(
        maxWidth: Int,
        quality: Int,
        onError: (String) -> Unit = {},
        onResult: (bytes: ByteArray?, hidden: Boolean) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                screenshotExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        val bytes = runCatching { result.toImageBytes(maxWidth, quality) }.getOrNull()
                        result.hardwareBuffer.close()
                        if (bytes == null) onError("decode failed") else mainHandler.post { onResult(bytes, false) }
                    }

                    override fun onFailure(errorCode: Int) {
                        if (errorCode == AccessibilityService.ERROR_TAKE_SCREENSHOT_SECURE_WINDOW) {
                            mainHandler.post { onResult(null, true) }
                        } else {
                            onError("takeScreenshot failed: $errorCode")
                        }
                    }
                },
            )
        }.onFailure { onError("takeScreenshot threw: ${it.message}") }
    }

    /**
     * One screenshot of the whole screen as a bitmap at most [maxWidth] wide, for
     * checking on this phone. [onResult] runs on the screenshot thread and owns the
     * bitmap (recycle it); null with hidden = true for a secure window.
     */
    @SuppressLint("NewApi") // checked at the top
    fun grabBitmap(maxWidth: Int, onError: (String) -> Unit, onResult: (bitmap: Bitmap?, hidden: Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return onError("needs Android 11")
        runCatching {
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                screenshotExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        val bitmap = runCatching { result.toBitmap(maxWidth) }.getOrNull()
                        result.hardwareBuffer.close()
                        if (bitmap == null) onError("decode failed") else onResult(bitmap, false)
                    }

                    override fun onFailure(errorCode: Int) {
                        if (errorCode == AccessibilityService.ERROR_TAKE_SCREENSHOT_SECURE_WINDOW) {
                            onResult(null, true)
                        } else {
                            onError("takeScreenshot failed: $errorCode")
                        }
                    }
                },
            )
        }.onFailure { onError("takeScreenshot threw: ${it.message}") }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun ScreenshotResult.toBitmap(maxW: Int): Bitmap? {
        val hardware = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace) ?: return null
        val software = hardware.copy(Bitmap.Config.ARGB_8888, false)
        hardware.recycle()
        if (software == null || software.width <= maxW) return software
        val ratio = maxW.toFloat() / software.width
        return Bitmap.createScaledBitmap(software, maxW, (software.height * ratio).toInt(), true)
            .also { if (it !== software) software.recycle() }
    }

    fun shutdown() {
        screenshotExecutor.shutdown()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun ScreenshotResult.toImageBytes(maxW: Int, quality: Int): ByteArray? {
        val hardware = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace) ?: return null
        val software = hardware.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        val scaled = if (software.width > maxW) {
            val ratio = maxW.toFloat() / software.width
            Bitmap.createScaledBitmap(software, maxW, (software.height * ratio).toInt(), true)
        } else {
            software
        }
        // JPEG (not PNG) keeps the upload/download small (~100KB vs ~600KB) so the
        // screenshot reaches the parent quickly.
        return try {
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
        } finally {
            // Watched apps capture often: free the pixels now, not at the next GC.
            if (scaled !== software) scaled.recycle()
            software.recycle()
            hardware.recycle()
        }
    }
}
