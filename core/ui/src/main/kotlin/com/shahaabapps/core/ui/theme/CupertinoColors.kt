package com.shahaabapps.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * App-specific colors beyond Material3's ColorScheme: grouped backgrounds,
 * separators, the current accent + its hero gradient, and semantic status families.
 * Exposed via [LocalCupertinoColors]; read through [AppTheme.colors].
 */
@Immutable
data class CupertinoColors(
    val groupedBackground: Color,
    val card: Color,
    val secondaryLabel: Color,
    val separator: Color,
    val accent: Color,
    /** Brand gold — the primary CTA fill (the app's signature action colour). */
    val gold: Color,
    /** Ink colour for text/icons sitting on [gold]. */
    val onGold: Color,
    val gradient: List<Color>,
    val destructive: Color,
    val success: Color,
    val blocked: Color,
    val blockedBackground: Color,
    val allowed: Color,
    val allowedBackground: Color,
    val warn: Color,
    /**
     * Text/icons on an [accent] fill (selected chips and segments, accent
     * buttons). White on the light navy accent, deep navy on the dark theme's
     * light-blue accent, where white was about 2:1.
     */
    val onAccent: Color = Color.White,
    /**
     * A surface that sits above [card], e.g. a selected segment's thumb. Lighter
     * than the track in dark mode so the selection doesn't read backwards.
     */
    val raised: Color = card,
    /**
     * The fill of an accent button, selected chip or segment, under [onAccent].
     * The [accent] itself in light mode; in dark mode a stronger blue than the
     * light-blue [accent] (which is for text and icons on dark cards).
     */
    val accentFill: Color = accent,
    /** A large accent block, such as the rule page's sentence card, under [onAccent]. */
    val accentPanel: Color = accent,
    /**
     * The hairline around a card. Dark mode has none: a card there is a lighter
     * surface than the page, and outlines on every card read as a wireframe.
     */
    val cardBorder: Color = separator,
    val dark: Boolean = false,
) {
    /** The accent hero gradient as a diagonal brush. */
    val heroBrush: Brush
        get() = Brush.linearGradient(gradient)
}

val LocalCupertinoColors = staticCompositionLocalOf {
    // Light Meadow defaults; always overridden by AppTheme.
    CupertinoColors(
        groupedBackground = Palette.BackgroundLight,
        card = Palette.SurfaceLight,
        secondaryLabel = Palette.SecondaryLabelLight,
        separator = Palette.SeparatorLight,
        accent = AccentPalette.GUARDIAN.accentLight,
        gold = Palette.Gold,
        onGold = Palette.OnGold,
        gradient = AccentPalette.GUARDIAN.gradient,
        destructive = Palette.BlockedLight,
        success = Palette.SuccessLight,
        blocked = Palette.BlockedLight,
        blockedBackground = Palette.BlockedBgLight,
        allowed = Palette.AllowedLight,
        allowedBackground = Palette.AllowedBgLight,
        warn = Palette.WarnLight,
    )
}
