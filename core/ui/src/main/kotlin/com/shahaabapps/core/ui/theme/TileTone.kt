package com.shahaabapps.core.ui.theme

import androidx.compose.ui.graphics.Color

/** The colours of a small icon square: the pale square and the icon on it, in light and in dark. */
enum class TileTone(
    private val fillLight: Color,
    private val inkLight: Color,
    private val fillDark: Color,
    private val inkDark: Color,
) {
    BLUE(Color(0xFFE3EEFF), Color(0xFF2468EE), Color(0xFF1D3566), Color(0xFF86B4FF)),
    CORAL(Color(0xFFFFE9E3), Color(0xFFE8513B), Color(0xFF4A2A33), Color(0xFFFF9A8A)),
    VIOLET(Color(0xFFECE8FF), Color(0xFF6A54E8), Color(0xFF322F66), Color(0xFFB9ACFF)),
    GREEN(Color(0xFFDBF6EC), Color(0xFF0C8F72), Color(0xFF17443F), Color(0xFF5FD9B6)),
    YELLOW(Color(0xFFFFF0CC), Color(0xFFC77700), Color(0xFF463A1E), Color(0xFFFFC75A)),
    GREY(Color(0xFFEAEFF6), Color(0xFF5B6780), Color(0xFF27365F), Color(0xFFA9B6D2)),
    ;

    fun fill(dark: Boolean): Color = if (dark) fillDark else fillLight
    fun ink(dark: Boolean): Color = if (dark) inkDark else inkLight
}
