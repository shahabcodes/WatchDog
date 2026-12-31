package com.shahaabapps.watchdog.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.TileTone

// Home's own colours where the design draws them apart from the rest of the app, above all in the dark theme.

/** The design's darkest blue: words on anything that stays light in the dark theme. */
internal val HOME_INK = Color(0xFF14213D)

/** The square under a quick action's icon. */
internal fun ChildColor.tileFill(dark: Boolean): Color = tone()?.fill(dark) ?: from(dark)

/** A quick action's icon. */
internal fun ChildColor.tileInk(dark: Boolean): Color = tone()?.ink(dark) ?: ink(dark)

private fun ChildColor.tone(): TileTone? = when (this) {
    ChildColor.BLUE -> TileTone.BLUE
    ChildColor.CORAL -> TileTone.CORAL
    ChildColor.VIOLET -> TileTone.VIOLET
    ChildColor.GREEN -> TileTone.GREEN
    ChildColor.YELLOW -> TileTone.YELLOW
    ChildColor.PINK -> null
}

/** A child's card, top to bottom: their pale colour, and in the dark theme their strong one sunk into the navy sheet. */
internal fun ChildColor.cardFill(dark: Boolean): List<Color> = if (dark) {
    listOf(lerp(SHEET_NAVY, ink(dark = false), CARD_TOP_DARK), lerp(SHEET_NAVY, ink(dark = false), CARD_FOOT_DARK))
} else {
    listOf(from(dark = false), lerp(from(dark = false), to(dark = false), CARD_FOOT))
}

/** The number on a child's card: their colour, pale on the dark card. */
internal fun ChildColor.cardInk(dark: Boolean): Color = if (dark) to(dark = false) else ink(dark = false)

/** The greeting over the map. */
internal val greetingInk: Color
    @Composable get() = if (AppTheme.colors.dark) Color(0xFFC3D6FF) else AppTheme.colors.secondaryLabel

/** "See all". */
internal val seeAllInk: Color
    @Composable get() = if (AppTheme.colors.dark) Color(0xFF9CC1FF) else AppTheme.colors.accent

/** A person or an app chosen in one of Home's sheets. */
internal val chosenFill: Color
    @Composable get() = if (AppTheme.colors.dark) Color(0xFF1D3566) else AppTheme.colors.selected

private val SHEET_NAVY = Color(0xFF17223F)
private const val CARD_TOP_DARK = 0.58f
private const val CARD_FOOT_DARK = 0.30f
private const val CARD_FOOT = 0.72f
