package com.shahaabapps.shield.enforcement

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.shahaabapps.shield.enforcement.WindowGuard.Cover

/** Builds the cover [WindowGuard] lays over a blocked window, and its window params. */
internal class CoverViews(
    private val context: Context,
    private val onAsk: (Cover) -> Unit,
) {
    fun dp(v: Int): Int = (v * context.resources.displayMetrics.density).toInt()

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
        val navy = 0xFF00133F.toInt()
        val gold = 0xFFF5B83D.toInt()
        val bg = if (cover.dark) navy else 0xFFF4F6FB.toInt()
        val fg = if (cover.dark) 0xFFFFFFFF.toInt() else navy
        val sub = if (cover.dark) 0xFFC7D3F0.toInt() else 0xFF4A5878.toInt()
        // A PiP window is tiny: just the title.
        val compact = bounds.height() < dp(160) || bounds.width() < dp(180)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(bg)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            // Swallow every touch so the app underneath can't be used.
            isClickable = true
        }
        root.addView(
            TextView(context).apply {
                text = cover.title
                setTextColor(fg)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (compact) 13f else 18f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = if (compact) 2 else 3
                ellipsize = TextUtils.TruncateAt.END
            },
        )
        if (compact) return root
        root.addView(
            TextView(context).apply {
                text = cover.message
                setTextColor(sub)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                gravity = Gravity.CENTER
                maxLines = 4
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(6), 0, 0)
            },
        )
        val askLabel = cover.askLabel
        if (cover.ask != null && askLabel != null && bounds.height() >= dp(220)) {
            root.addView(
                TextView(context).apply {
                    text = askLabel
                    setTextColor(if (cover.dark) navy else 0xFFFFFFFF.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(dp(18), dp(12), dp(18), dp(12))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(if (cover.dark) gold else 0xFF012169.toInt())
                    }
                    setOnClickListener {
                        isEnabled = false
                        text = "Sent to your parent. Waiting…"
                        onAsk(cover)
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(14) },
            )
        }
        return root
    }
}
