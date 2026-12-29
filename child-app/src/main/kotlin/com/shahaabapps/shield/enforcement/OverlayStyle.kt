package com.shahaabapps.shield.enforcement

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.View
import com.shahaabapps.core.ui.text.AppText

/**
 * Colours and sizes of the plain views drawn over blocked windows ([CoverViews],
 * [SettingsCover]); they match BlockActivity's Compose screen (BlockContent's colours).
 */
internal object OverlayStyle {
    /** Words on light paper. */
    val INK = 0xFF14213D.toInt()
    val WHITE = 0xFFFFFFFF.toInt()
    val MUTED_ON_DARK = 0xFFC3D6FF.toInt()
    val MUTED_ON_LIGHT = 0xFF5B6780.toInt()

    /** The main button: the same blue with white words on light paper and at night. */
    val BUTTON = 0xFF2468EE.toInt()

    /** Plain-word buttons on light paper ("Go to home screen"). */
    val LINK = 0xFF1B5BE0.toInt()

    /** The pale blue behind a sign (the lock on the settings cover). */
    val PALE_BLUE = 0xFFE3EEFF.toInt()

    private val LIGHT_PAPER = intArrayOf(0xFFDCEBFF.toInt(), 0xFFF1F7FF.toInt(), WHITE)
    private val NIGHT_PAPER = intArrayOf(0xFF101B38.toInt(), 0xFF1C2C5C.toInt(), 0xFF2C4488.toInt())

    /** Corner radius of the blue button, in dp. */
    const val BUTTON_RADIUS_DP = 18

    /** The page behind a cover, as on the block screen: pale blue fading to white, or night-blue at bedtime. Opaque. */
    fun paper(night: Boolean) =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, if (night) NIGHT_PAPER else LIGHT_PAPER)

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
