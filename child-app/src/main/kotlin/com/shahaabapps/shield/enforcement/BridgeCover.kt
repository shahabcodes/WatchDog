package com.shahaabapps.shield.enforcement

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * A plain full-screen cover put up the instant a blocked app is caught, until the
 * block screen (BlockActivity) is showing. Starting that screen takes about a
 * second, during which a blocked app opened from cold was on screen and usable
 * (seen in the child-bypass test). The cover swallows touches and goes as soon as
 * the block screen is up, or after [MAX_MS] in case it never comes. "Check
 * pictures" uses a second one while it takes its second look at a screen.
 */
internal class BridgeCover(private val context: Context, private val maxMs: Long = MAX_MS) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private val timeout = Runnable { hide() }

    fun show(dark: Boolean) {
        if (view == null) {
            val v = View(context).apply {
                setBackgroundColor(if (dark) 0xFF080B14.toInt() else 0xFFF4F6FB.toInt())
                // Swallow every touch on it.
                isClickable = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.OPAQUE,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (runCatching { windowManager.addView(v, params) }.isSuccess) view = v
        }
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, maxMs)
    }

    fun hide() {
        handler.removeCallbacks(timeout)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
    }

    val showing: Boolean get() = view != null

    private companion object {
        const val MAX_MS = 3_000L
    }
}
