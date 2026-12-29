package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.OverlayStyle.followAppLanguage
import com.shahaabapps.shield.enforcement.OverlayStyle.px

/** The full-screen overlay [SettingsGuard] puts over a locked Settings page. */
internal object SettingsCover {

    // The block page's own measures: 20 at the sides, 26 under the status bar, 30 above the bottom.
    private const val PADDING_SIDE_DP = 20
    private const val PADDING_TOP_DP = 26
    private const val PADDING_BOTTOM_DP = 30

    /** Room kept for the status and navigation bars until the system says how tall they are. */
    private const val STATUS_BAR_DP = 24
    private const val NAVIGATION_BAR_DP = 48

    /** The lock sign sits where the block page has the child's picture (a 180 box), 20 above the title. */
    private const val BADGE_DP = 108
    private const val BADGE_TOP_MARGIN_DP = 36
    private const val BADGE_BOTTOM_MARGIN_DP = 56

    /** Screens shorter than this (a phone on its side) get no sign. */
    private const val ROOMY_HEIGHT_DP = 600
    private const val TEXT_SIDE_PADDING_DP = 6
    private const val MESSAGE_TOP_PADDING_DP = 9
    private const val HOME_MIN_HEIGHT_DP = 46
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

    /**
     * Same look as the block page: the sign, the title and the line from the top down, and the way home as plain
     * words at the bottom. [ownLabel] is Shield's name; the title no longer names it.
     */
    @Suppress("UNUSED_PARAMETER")
    fun buildView(service: AccessibilityService, ownLabel: String): View {
        val side = service.px(PADDING_SIDE_DP)
        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = OverlayStyle.paper(night = false)
            setPadding(
                side,
                service.px(PADDING_TOP_DP + STATUS_BAR_DP),
                side,
                service.px(PADDING_BOTTOM_DP + NAVIGATION_BAR_DP),
            )
            isClickable = true
            followAppLanguage()
        }
        // Once the system tells the bars' real heights, the words start exactly under the status bar.
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(side, service.px(PADDING_TOP_DP) + bars.top, side, service.px(PADDING_BOTTOM_DP) + bars.bottom)
            insets
        }
        // Only a drawing, and only where there is room: on a short screen the words and the way home come first.
        if (service.resources.configuration.screenHeightDp >= ROOMY_HEIGHT_DP) root.addView(lockSign(service))
        root.addView(words(service, str(R.string.kv_settings_locked_title), title = true))
        root.addView(words(service, str(R.string.kw_settings_locked_message), title = false))
        // The free space: the way home stays at the bottom.
        root.addView(View(service), LinearLayout.LayoutParams(0, 0, 1f))
        root.addView(
            homeButton(service),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        return root
    }

    private fun lockSign(service: AccessibilityService): View {
        val badge = service.px(BADGE_DP)
        return ImageView(service).apply {
            setImageBitmap(LockBadge.draw(badge))
            layoutParams = LinearLayout.LayoutParams(badge, badge).apply {
                topMargin = service.px(BADGE_TOP_MARGIN_DP)
                bottomMargin = service.px(BADGE_BOTTOM_MARGIN_DP)
            }
        }
    }

    /** The big title, or the quieter line under it. */
    private fun words(service: AccessibilityService, words: String, title: Boolean) = TextView(service).apply {
        text = words
        setTextColor(if (title) OverlayStyle.INK else OverlayStyle.MUTED_ON_LIGHT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (title) TITLE_SP else BODY_SP)
        if (title) typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        val side = service.px(TEXT_SIDE_PADDING_DP)
        setPadding(side, if (title) 0 else service.px(MESSAGE_TOP_PADDING_DP), side, 0)
    }

    private fun homeButton(service: AccessibilityService) = TextView(service).apply {
        text = str(R.string.kw_go_to_home_screen)
        setTextColor(OverlayStyle.LINK)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, BODY_SP)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minHeight = service.px(HOME_MIN_HEIGHT_DP)
        setOnClickListener { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }
    }

    /** A lock on a pale blue rounded square with a white edge, as the block page's badge. Only a drawing. */
    private object LockBadge {
        // Shares of the badge's side.
        private const val EDGE = 0.06f
        private const val EDGE_RADIUS = 0.33f
        private const val INNER_RADIUS = 0.29f
        private const val ICON = 0.5f

        // Shares of the lock's own square. The shackle's oval is centred on the body's top edge.
        private const val STROKE = 0.085f
        private const val BODY_LEFT = 0.18f
        private const val BODY_RIGHT = 0.82f
        private const val BODY_TOP = 0.45f
        private const val BODY_BOTTOM = 0.92f
        private const val BODY_RADIUS = 0.12f
        private const val SHACKLE_LEFT = 0.32f
        private const val SHACKLE_RIGHT = 0.68f
        private const val SHACKLE_TOP = 0.1f
        private const val SHACKLE_BOTTOM = 0.8f
        private const val HALF_TURN = 180f

        fun draw(sidePx: Int): Bitmap {
            val bitmap = Bitmap.createBitmap(sidePx, sidePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val side = sidePx.toFloat()
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val box = RectF(0f, 0f, side, side)
            fill.color = OverlayStyle.WHITE
            canvas.drawRoundRect(box, side * EDGE_RADIUS, side * EDGE_RADIUS, fill)
            fill.color = OverlayStyle.PALE_BLUE
            box.inset(side * EDGE, side * EDGE)
            canvas.drawRoundRect(box, side * INNER_RADIUS, side * INNER_RADIUS, fill)

            // The lock, in a square in the middle: a rounded body with a half-round shackle on top.
            val icon = side * ICON
            val start = (side - icon) / 2
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = icon * STROKE
                color = OverlayStyle.BUTTON
            }
            box.set(start + icon * BODY_LEFT, start + icon * BODY_TOP, start + icon * BODY_RIGHT, start + icon * BODY_BOTTOM)
            canvas.drawRoundRect(box, icon * BODY_RADIUS, icon * BODY_RADIUS, line)
            box.set(start + icon * SHACKLE_LEFT, start + icon * SHACKLE_TOP, start + icon * SHACKLE_RIGHT, start + icon * SHACKLE_BOTTOM)
            canvas.drawArc(box, HALF_TURN, HALF_TURN, false, line)
            return bitmap
        }
    }
}
