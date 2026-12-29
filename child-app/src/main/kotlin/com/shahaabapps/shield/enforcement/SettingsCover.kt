package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.OverlayStyle.buttonBackground
import com.shahaabapps.shield.enforcement.OverlayStyle.followAppLanguage
import com.shahaabapps.shield.enforcement.OverlayStyle.px

/** The full-screen overlay [SettingsGuard] puts over a locked Settings page. */
internal object SettingsCover {

    private const val PADDING_DP = 24
    private const val MESSAGE_TOP_PADDING_DP = 9
    private const val BUTTON_TOP_MARGIN_DP = 20
    private const val BUTTON_PADDING_H_DP = 20
    private const val BUTTON_PADDING_V_DP = 12
    private const val TITLE_SP = 30f
    private const val BODY_SP = 17f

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
        val label = ownLabel.ifBlank { "Okiddo Kids" }
        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = OverlayStyle.paper(night = false)
            val padding = service.px(PADDING_DP)
            setPadding(padding, padding, padding, padding)
            isClickable = true
            followAppLanguage()
        }
        root.addView(
            TextView(service).apply {
                text = str(R.string.kw_settings_locked_title, label)
                setTextColor(OverlayStyle.INK)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, TITLE_SP)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            },
        )
        root.addView(
            TextView(service).apply {
                text = str(R.string.kw_settings_locked_message)
                setTextColor(OverlayStyle.MUTED_ON_LIGHT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, BODY_SP)
                gravity = Gravity.CENTER
                setPadding(0, service.px(MESSAGE_TOP_PADDING_DP), 0, 0)
            },
        )
        root.addView(
            homeButton(service),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = service.px(BUTTON_TOP_MARGIN_DP) },
        )
        return root
    }

    private fun homeButton(service: AccessibilityService) = TextView(service).apply {
        text = str(R.string.kw_settings_locked_home)
        setTextColor(OverlayStyle.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, BODY_SP)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        val h = service.px(BUTTON_PADDING_H_DP)
        val v = service.px(BUTTON_PADDING_V_DP)
        setPadding(h, v, h, v)
        background = service.buttonBackground(OverlayStyle.BUTTON)
        setOnClickListener { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }
    }
}
