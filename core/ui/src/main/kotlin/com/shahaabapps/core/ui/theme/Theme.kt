package com.shahaabapps.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/** User-selectable light/dark preference. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The currently active accent palette, for UI that adapts to it (e.g. flags). */
val LocalAccentPalette = staticCompositionLocalOf { AccentPalette.NEW_ZEALAND }

// The one fixed brand palette (the selectable accent is ignored): a blue accent on
// a blue-white page in light mode, a lighter blue on navy in dark mode.
private val LhNavy = Palette.Main // accent / primary (light)
private val LhNavyOnDark = Palette.AccentOnDark // accent / primary on dark surfaces
private val LhNavyDeep = Color(0xFF0E1730)
private val LhGradient = listOf(Color(0xFF4C8BFF), Color(0xFF2468EE), Color(0xFF1B4FC4))
private val LhBackgroundLight = Palette.BackgroundLight
private val LhBackgroundDark = Palette.BackgroundDark
private val LhVariantLight = Palette.SurfaceVariantLight
private val LhVariantDark = Palette.SurfaceVariantDark
private val LhSecondaryLight = Palette.SecondaryLabelLight

/** Behind a sheet or dialog the page dims to navy, not grey. */
private val SCRIM = Color(0xFF14213D)

private fun lightColors() = lightColorScheme(
    primary = LhNavy,
    onPrimary = Color.White,
    secondary = LhNavy,
    error = Palette.BlockedLight,
    background = LhBackgroundLight,
    onBackground = Palette.LabelLight,
    surface = Palette.SurfaceLight,
    onSurface = Palette.LabelLight,
    surfaceVariant = LhVariantLight,
    outline = Palette.OutlineLight,
    // Sheets, dialogs and tracks in the page's own blue-white, not Material's
    // default grey-violet: a sheet is the page colour so its white cards stand out.
    surfaceContainerLowest = Palette.SurfaceLight,
    surfaceContainerLow = LhBackgroundLight,
    surfaceContainer = LhBackgroundLight,
    surfaceContainerHigh = Palette.SurfaceLight,
    surfaceContainerHighest = LhVariantLight,
    scrim = SCRIM,
)

private fun darkColors() = darkColorScheme(
    primary = LhNavyOnDark,
    onPrimary = LhNavyDeep,
    secondary = LhNavyOnDark,
    error = Palette.BlockedDark,
    background = LhBackgroundDark,
    onBackground = Palette.LabelDark,
    surface = Palette.SurfaceDark,
    onSurface = Palette.LabelDark,
    surfaceVariant = LhVariantDark,
    outline = Palette.OutlineDark,
    // Navy containers (sheets, dialogs, segment tracks), not Material's default
    // grey-violet, so every dark surface shares the cards' hue.
    surfaceContainerLowest = LhBackgroundDark,
    surfaceContainerLow = Palette.SurfaceDark,
    surfaceContainer = Palette.SurfaceDark,
    surfaceContainerHigh = Palette.SurfaceVariantDark,
    surfaceContainerHighest = Palette.TrackDark,
    outlineVariant = Palette.OutlineVariantDark,
    scrim = SCRIM,
)

private fun cupertinoColors(dark: Boolean): CupertinoColors {
    val base = baseCupertinoColors(dark)
    // Dark: white on a stronger blue fill (the light-blue accent is for text and
    // icons), cards with a hairline outline, and a raised surface lighter than tracks.
    // Both: the soft fill, the notice fill and the chosen-tile fill.
    return if (dark) {
        base.copy(
            raised = Palette.RaisedDark,
            accentFill = Palette.AccentFillDark,
            accentPanel = Palette.AccentPanelDark,
            cardBorder = Palette.OutlineVariantDark,
            dark = true,
            soft = Palette.SurfaceVariantDark,
            notice = Palette.NoticeDark,
            selected = Palette.SelectedDark,
            strongLine = Palette.StrongLineDark,
            wash = Palette.WashDark,
            softButton = Palette.SurfaceVariantDark,
        )
    } else base.copy(
        soft = Palette.SurfaceVariantLight,
        notice = Palette.NoticeLight,
        selected = Palette.SelectedLight,
        strongLine = Palette.StrongLineLight,
        wash = Palette.WashLight,
        softButton = Palette.SoftButtonLight,
    )
}

private fun baseCupertinoColors(dark: Boolean) = CupertinoColors(
    groupedBackground = if (dark) LhBackgroundDark else LhBackgroundLight,
    card = if (dark) Palette.SurfaceDark else Palette.SurfaceLight,
    secondaryLabel = if (dark) Palette.SecondaryLabelDark else LhSecondaryLight,
    separator = if (dark) Palette.SeparatorDark else Palette.SeparatorLight,
    accent = if (dark) LhNavyOnDark else LhNavy,
    primary = Palette.Main,
    chosen = if (dark) Palette.ChosenDark else Palette.Main,
    onPrimary = Color.White,
    gradient = LhGradient,
    destructive = if (dark) Palette.BlockedDark else Palette.BlockedLight,
    success = if (dark) Palette.SuccessDark else Palette.SuccessLight,
    blocked = if (dark) Palette.BlockedDark else Palette.BlockedLight,
    blockedBackground = if (dark) Palette.BlockedBgDark else Palette.BlockedBgLight,
    allowed = if (dark) Palette.AllowedDark else Palette.AllowedLight,
    allowedBackground = if (dark) Palette.AllowedBgDark else Palette.AllowedBgLight,
    warn = if (dark) Palette.WarnDark else Palette.WarnLight,
)

/**
 * Root theme: Material3 scheme keyed to the chosen [accentPalette], plus the
 * app's [CupertinoColors]. Both apps wrap their content in this.
 */
@Composable
fun AppTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.GUARDIAN,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    CompositionLocalProvider(
        LocalCupertinoColors provides cupertinoColors(dark),
        LocalAccentPalette provides accentPalette,
    ) {
        MaterialTheme(
            colorScheme = if (dark) darkColors() else lightColors(),
            typography = CupertinoTypography,
            // Sheets rise with 30 dp corners, dialogs and menus are as round as cards.
            shapes = androidx.compose.material3.Shapes(
                extraSmall = RoundedCornerShape(12.dp),
                small = RoundedCornerShape(14.dp),
                medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(26.dp),
                extraLarge = RoundedCornerShape(30.dp),
            ),
        ) {
            // Make Figtree the default for plain Text() that sets only size/weight
            // (they otherwise fall back to the system font).
            CompositionLocalProvider(
                LocalTextStyle provides
                    LocalTextStyle.current.merge(TextStyle(fontFamily = AppFonts.body)),
                content = content,
            )
        }
    }
}

/** Convenience accessor for the current [CupertinoColors]. */
object AppTheme {
    val colors: CupertinoColors
        @Composable get() = LocalCupertinoColors.current

    val palette: AccentPalette
        @Composable get() = LocalAccentPalette.current
}
