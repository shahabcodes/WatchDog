package com.shahaabapps.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val NAVY_INK = Color(0xFF00133F)

/**
 * Text colour for a filled [background]: white or navy, whichever reads better.
 * Status colours are lighter in dark mode (a pale red, an amber), where white text
 * on them fell to 1.7–2.4:1; navy on them is over 7:1.
 */
fun inkOn(background: Color): Color {
    val bg = background.luminance()
    val onWhite = (1f + 0.05f) / (bg + 0.05f)
    val onNavy = (bg + 0.05f) / (NAVY_INK.luminance() + 0.05f)
    return if (onWhite >= onNavy) Color.White else NAVY_INK
}
