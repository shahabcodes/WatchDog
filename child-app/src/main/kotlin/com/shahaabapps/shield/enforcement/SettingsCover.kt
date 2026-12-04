package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** The full-screen overlay [SettingsGuard] puts over a locked Settings page. */
internal object SettingsCover {

    fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Not focusable (keys and system gestures still work); touches on it are
        // swallowed, so nothing on the page underneath can be tapped.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    /** Same look as the block page. [ownLabel] is Shield's name, "Shield" if blank. */
    fun buildView(service: AccessibilityService, ownLabel: String): View {
        fun dp(v: Int): Int = (v * service.resources.displayMetrics.density).toInt()
        val navy = 0xFF00133F.toInt()
        val gold = 0xFFF5B83D.toInt()
        val label = ownLabel.ifBlank { "Shield" }
        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(navy)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            isClickable = true
        }
        root.addView(
            TextView(service).apply {
                text = "$label settings are locked"
                setTextColor(0xFFFFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            },
        )
        root.addView(
            TextView(service).apply {
                text = "Ask a parent to unlock them."
                setTextColor(0xFFC7D3F0.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            },
        )
        root.addView(
            TextView(service).apply {
                text = "Go to Home screen"
                setTextColor(navy)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(12), dp(20), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(gold)
                }
                setOnClickListener { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(20) },
        )
        return root
    }
}
