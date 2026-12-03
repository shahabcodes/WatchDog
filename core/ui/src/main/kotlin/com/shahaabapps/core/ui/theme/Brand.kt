package com.shahaabapps.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Brand gradients. The accent gradient follows the current [AccentPalette]
 * (Meadow / Blossom / Ocean); avatar gradients add per-name variety.
 */
object Brand {
    val accentGradient: Brush
        @Composable get() = AppTheme.colors.heroBrush

    private val avatarPalettes = listOf(
        listOf(Color(0xFF14B8A6), Color(0xFF1E8E5A)),
        listOf(Color(0xFF3B6FF6), Color(0xFF7C4DFF)),
        listOf(Color(0xFFFF8FB6), Color(0xFFC13C72)),
        listOf(Color(0xFFFF9500), Color(0xFFFF375F)),
        listOf(Color(0xFFBF5AF2), Color(0xFF0A84FF)),
    )

    @Composable
    fun avatarGradient(seed: Int): Brush = Brush.linearGradient(avatarPalette(seed))

    /**
     * A child's avatar colours (two-stop gradient), the same on every screen,
     * widget and in Shield. Seed with the child's kid key (ChildAccount.kidKey: the kid id, or the
     * phone id for a one-phone child), never the name, so the
     * colour doesn't change when the child is renamed.
     */
    fun avatarColors(childId: String): List<Color> = avatarPalette(childId.hashCode())

    private fun avatarPalette(seed: Int): List<Color> =
        avatarPalettes[(seed % avatarPalettes.size + avatarPalettes.size) % avatarPalettes.size]
}
