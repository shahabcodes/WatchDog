package com.shahaabapps.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The fixed colours of the full-blue pages (the App guide's chapters and their
 * pictures). These pages are always blue, in light and in dark mode, so they are
 * constants rather than theme tokens. The names are from the older navy look.
 */
object LighthouseColors {
    /** Page background of the navy screens, and the ink on gold. */
    val NavyDeep = Color(0xFF173FA8)
    /** Brand navy — the light-mode accent. */
    val Navy = Color(0xFF1E55D8)
    /** Middle stop of the hero gradient. */
    val NavyMid = Color(0xFF3F7DF4)
    /** Light navy — the dark-mode accent, and accent ink drawn on navy. */
    val NavyLight = Color(0xFFBBD3FF)
    /** 1.5dp outline of secondary buttons and back circles on navy. */
    val Outline = Color(0xFF7FA6F5)
    /** Secondary text on navy (header subtitles). */
    val Subtitle = Color(0xFFE6EEFF)
    /** Brand gold — CTA fill and eyebrow labels. */
    val Gold = Palette.Gold
    /** Night-tone surface of the Bedtime banner. */
    val Night = Color(0xFF1C2140)
    /** Lilac ink on [Night]. */
    val Lilac = Color(0xFFC9CFF5)
}
