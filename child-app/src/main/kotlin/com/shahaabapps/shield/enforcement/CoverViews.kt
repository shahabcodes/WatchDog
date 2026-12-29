package com.shahaabapps.shield.enforcement

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.OverlayStyle.buttonBackground
import com.shahaabapps.shield.enforcement.OverlayStyle.followAppLanguage
import com.shahaabapps.shield.enforcement.OverlayStyle.px
import com.shahaabapps.shield.enforcement.WindowGuard.Cover
import com.shahaabapps.core.ui.R as UiR

/** Builds the cover [WindowGuard] lays over a blocked window, and its window params. */
internal class CoverViews(
    private val context: Context,
    private val onAsk: (Cover) -> Unit,
    /** "Open … full screen" on a small-window cover: starts the app the normal way. */
    private val onOpenFullScreen: (Cover) -> Unit,
    /** "Go to home screen" on a small-window cover. */
    private val onHome: () -> Unit,
) {
    fun dp(v: Int): Int = context.px(v)

    fun paramsFor(bounds: Rect) = WindowManager.LayoutParams(
        bounds.width(),
        bounds.height(),
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Not focusable: touches outside the cover still reach other windows,
        // touches on it are swallowed.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = bounds.left
        y = bounds.top
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    /** A compact BlockActivity: same colours and wording, sized to the window. */
    fun buildView(cover: Cover, bounds: Rect): View {
        // A PiP window is tiny: just the title.
        val compact = bounds.height() < dp(COMPACT_MAX_HEIGHT_DP) || bounds.width() < dp(COMPACT_MAX_WIDTH_DP)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = OverlayStyle.paper(cover.dark)
            setPadding(dp(PADDING_H_DP), dp(PADDING_V_DP), dp(PADDING_H_DP), dp(PADDING_V_DP))
            // Swallow every touch so the app underneath can't be used.
            isClickable = true
            followAppLanguage()
        }
        root.addView(titleView(cover, compact))
        if (compact) return root
        root.addView(messageView(cover))
        val askLabel = cover.askLabel
        if (cover.ask != null && askLabel != null && bounds.height() >= dp(ASK_MIN_HEIGHT_DP)) {
            root.addView(
                askButton(cover, askLabel),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(ASK_TOP_MARGIN_DP) },
            )
        }
        // Only where the app itself is open and just the small window is not allowed.
        if (cover.offersFullScreen) addFullScreenButtons(root, cover, bounds.height())
        return root
    }

    /**
     * "Open YouTube full screen" and, where there is room, "Go to home screen". The cover stays
     * as it is: it still swallows every touch, and the window under it is closed as before.
     */
    private fun addFullScreenButtons(root: LinearLayout, cover: Cover, height: Int) {
        if (height < dp(ASK_MIN_HEIGHT_DP)) return
        val open = blueButton(str(R.string.kc4_open_x_full_screen, cover.label)).apply {
            setOnClickListener { onOpenFullScreen(cover) }
        }
        root.addView(open, below(ASK_TOP_MARGIN_DP))
        if (height < dp(HOME_MIN_HEIGHT_DP)) return
        val home = TextView(context).apply {
            text = str(R.string.kw_go_to_home_screen)
            setTextColor(OverlayStyle.LINK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, BUTTON_SP)
            appFont(BUTTON_WEIGHT)
            gravity = Gravity.CENTER
            setPadding(dp(BUTTON_PADDING_H_DP), dp(BUTTON_PADDING_V_DP), dp(BUTTON_PADDING_H_DP), dp(BUTTON_PADDING_V_DP))
            setOnClickListener { onHome() }
        }
        root.addView(home, below(HOME_TOP_MARGIN_DP))
    }

    private fun below(marginDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = dp(marginDp) }

    private fun titleView(cover: Cover, compact: Boolean) = TextView(context).apply {
        text = cover.title
        setTextColor(if (cover.dark) OverlayStyle.WHITE else OverlayStyle.INK)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, if (compact) COMPACT_TITLE_SP else TITLE_SP)
        appFont(TITLE_WEIGHT)
        gravity = Gravity.CENTER
        maxLines = if (compact) COMPACT_TITLE_LINES else TITLE_LINES
        ellipsize = TextUtils.TruncateAt.END
    }

    private fun messageView(cover: Cover) = TextView(context).apply {
        text = cover.message
        setTextColor(if (cover.dark) OverlayStyle.MUTED_ON_DARK else OverlayStyle.MUTED_ON_LIGHT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, MESSAGE_SP)
        appFont(MESSAGE_WEIGHT)
        gravity = Gravity.CENTER
        maxLines = MESSAGE_LINES
        ellipsize = TextUtils.TruncateAt.END
        setPadding(0, dp(MESSAGE_TOP_PADDING_DP), 0, 0)
    }

    /** The blue main button with white words; what it does is set by the caller. */
    private fun blueButton(label: String) = TextView(context).apply {
        text = label
        setTextColor(OverlayStyle.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, BUTTON_SP)
        appFont(BUTTON_WEIGHT)
        gravity = Gravity.CENTER
        setPadding(dp(BUTTON_PADDING_H_DP), dp(BUTTON_PADDING_V_DP), dp(BUTTON_PADDING_H_DP), dp(BUTTON_PADDING_V_DP))
        background = context.buttonBackground(OverlayStyle.BUTTON)
    }

    private val figtree: Typeface? by lazy { runCatching { ResourcesCompat.getFont(context, UiR.font.figtree) }.getOrNull() }

    /** The app's own typeface at [weight], as on the full page; the phone's bold one if it can't be read. */
    private fun TextView.appFont(weight: Int) {
        val font = figtree
        if (font == null) {
            typeface = Typeface.DEFAULT_BOLD
        } else {
            typeface = font
            fontVariationSettings = "'wght' $weight"
        }
    }

    private fun askButton(cover: Cover, askLabel: String) = blueButton(askLabel).apply {
        setOnClickListener {
            isEnabled = false
            text = str(R.string.kw_cover_ask_sent)
            onAsk(cover)
        }
    }

    private companion object {
        const val TITLE_WEIGHT = 800
        const val MESSAGE_WEIGHT = 500
        const val BUTTON_WEIGHT = 700
        /** Below this size the window is a PiP: show only the title. */
        const val COMPACT_MAX_HEIGHT_DP = 160
        const val COMPACT_MAX_WIDTH_DP = 180

        /** The "Ask…" button only fits from this window height. */
        const val ASK_MIN_HEIGHT_DP = 220

        /** "Go to home screen" under the blue button only fits from this window height. */
        const val HOME_MIN_HEIGHT_DP = 280
        const val HOME_TOP_MARGIN_DP = 4

        const val PADDING_H_DP = 16
        const val PADDING_V_DP = 12
        const val MESSAGE_TOP_PADDING_DP = 6
        const val ASK_TOP_MARGIN_DP = 14
        const val BUTTON_PADDING_H_DP = 18
        const val BUTTON_PADDING_V_DP = 12

        const val TITLE_SP = 18f
        const val COMPACT_TITLE_SP = 13f
        const val MESSAGE_SP = 13f
        const val BUTTON_SP = 14f

        const val TITLE_LINES = 3
        const val COMPACT_TITLE_LINES = 2
        const val MESSAGE_LINES = 4
    }
}
