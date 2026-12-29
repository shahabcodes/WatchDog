package com.shahaabapps.shield.enforcement

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.View
import com.shahaabapps.core.ui.text.AppText

/**
 * Colours and sizes of the plain views drawn over blocked windows ([CoverViews],
 * [SettingsCover]); they match BlockActivity's Compose screen.
 */
internal object OverlayStyle {
    val NAVY = 0xFF00133F.toInt()
    val GOLD = 0xFFF5B83D.toInt()
    val WHITE = 0xFFFFFFFF.toInt()
    val LIGHT_BACKGROUND = 0xFFF3F6FC.toInt()
    val MUTED_ON_DARK = 0xFFC7D3F0.toInt()
    val MUTED_ON_LIGHT = 0xFF4A5878.toInt()
    val BUTTON_ON_LIGHT = 0xFF1D4ED8.toInt()

    /** Corner radius of the gold / blue button, in dp. */
    const val BUTTON_RADIUS_DP = 18

    /** [dp] density-independent pixels in pixels on this screen. */
    fun Context.px(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    /**
     * Lays this cover out in the reading direction of the app's chosen language,
     * not the phone's (the service's views would follow the phone). Views inside follow it.
     */
    fun View.followAppLanguage() {
        val direction = TextUtils.getLayoutDirectionFromLocale(AppText.locale())
        layoutDirection = direction
        textDirection = if (direction == View.LAYOUT_DIRECTION_RTL) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
    }

    /** A rounded button background. */
    fun Context.buttonBackground(color: Int) = GradientDrawable().apply {
        cornerRadius = px(BUTTON_RADIUS_DP).toFloat()
        setColor(color)
    }
}
