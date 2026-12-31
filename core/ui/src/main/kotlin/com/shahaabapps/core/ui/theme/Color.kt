package com.shahaabapps.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The Okiddo palette: a blue-white page, white cards, one blue for the main
 * action, and semantic status families with tinted backgrounds.
 */
internal object Palette {
    // Neutral surfaces (light)
    val BackgroundLight = Color(0xFFF5F8FD)
    val SurfaceLight = Color(0xFFFFFFFF)
    val SurfaceVariantLight = Color(0xFFEDF2F9)
    val OutlineLight = Color(0x22000000)
    val LabelLight = Color(0xFF14213D)
    val SecondaryLabelLight = Color(0xFF5B6780)
    val SeparatorLight = Color(0xFFE7ECF4)

    /** The firmer line: a field's edge, a sheet's handle, a switch that is off. */
    val StrongLineLight = Color(0xFFCBD5E4)
    val StrongLineDark = Color(0xFF4A5E92)

    /** The pale blue behind an inner page's header, fading into the page under it. */
    val WashLight = Color(0xFFE6F0FF)
    val WashDark = Color(0xFF1B2A52)

    /** A segmented control's track in light mode, and its thumb in dark mode. */
    val SegmentTrackLight = Color(0xFFE3EAF5)
    val SegmentThumbDark = Color(0xFF2F56B8)

    /** The second, quieter full-width button in light mode. */
    val SoftButtonLight = Color(0xFFE9EFF8)

    // Neutral surfaces (dark): near-black with cool grey cards, each level a step
    // lighter than the one under it, so cards need no outline. Shield's kid screens
    // (KidColors) use the same values.

    /** Filled buttons, selected chips and segments in dark mode: white text reads on it at 4.8:1. */
    val AccentFillDark = Color(0xFF2C5BD2)

    /** A large accent block in dark mode (the rule page's sentence): deep navy under white text. */
    val AccentPanelDark = Color(0xFF16244A)
    val BackgroundDark = Color(0xFF0E1730)
    val SurfaceDark = Color(0xFF17223F)
    val SurfaceVariantDark = Color(0xFF22305A)
    val OutlineDark = Color(0x33FFFFFF)
    val LabelDark = Color(0xFFF3F7FF)
    val SecondaryLabelDark = Color(0xFFB4C0DA)
    val SeparatorDark = Color(0xFF27365F)

    /** Segment tracks and other recessed fills on a dark card. */
    val TrackDark = Color(0xFF22305A)

    /** A selected thumb: lighter than [TrackDark], so the selection reads as raised. */
    val RaisedDark = Color(0xFF34457A)
    val OutlineVariantDark = Color(0xFF27365F)

    // The gold and navy of the sign-in screens, until they are redrawn.
    val Gold = Color(0xFFF5B83D)
    val OnGold = Color(0xFF00133F)

    // The main button: one blue for the action a screen is for. White text reads
    // on it at 4.9:1, in both themes.
    val Main = Color(0xFF2468EE)

    // What is chosen, on a dark card: edges and rings, and pills under large bold
    // text (3.9:1); small text sits on [AccentFillDark].
    val ChosenDark = Color(0xFF3F7DF4)

    /** Text and icons in the accent colour on a dark card. */
    val AccentOnDark = Color(0xFF8FB4FF)

    // A notice that isn't an alarm (an ask, a tip), and a chosen tile with its edge.
    val NoticeLight = Color(0xFFFFF0D2)
    val NoticeDark = Color(0xFF37405E)
    val SelectedLight = Color(0xFFE3EEFF)
    val SelectedDark = Color(0xFF233A75)

    // Semantic (palette-independent). The light red and green are also drawn as
    // text on their own tint (StatusChip at 14%, the "Protection incomplete" card at
    // 12%), on white and on the page: they keep that text at 4.5:1 or better there.
    // The design's danger red (#C4321F), a shade darker so it still reads on a tint of itself.
    val BlockedLight = Color(0xFFB02A19)
    val BlockedBgLight = Color(0xFFFFE6E1)
    val BlockedDark = Color(0xFFFFA99C)
    val BlockedBgDark = Color(0xFF4A2230)

    val AllowedLight = Color(0xFF146C44)
    val AllowedBgLight = Color(0xFFE4F1EA)
    val AllowedDark = Color(0xFF7FD1A3)
    val AllowedBgDark = Color(0xFF17301F)

    val WarnLight = Color(0xFFB34A19)
    val WarnDark = Color(0xFFFBC02D)

    val SuccessLight = Color(0xFF146C44)
    val SuccessDark = Color(0xFF7FD1A3)
}

/**
 * A selectable accent palette (brand color + hero gradient), independent of
 * light/dark mode — mirrors Browse Safe's Meadow / Blossom / Ocean themes.
 */
enum class AccentPalette(
    val label: String,
    val accentLight: Color,
    val accentDark: Color,
    val gradient: List<Color>,
    // Optional per-palette surface tints (country themes wash the background in
    // their colour). Default to the neutral palette.
    val backgroundLight: Color = Palette.BackgroundLight,
    val backgroundDark: Color = Palette.BackgroundDark,
    val variantLight: Color = Palette.SurfaceVariantLight,
    val variantDark: Color = Palette.SurfaceVariantDark,
    /** Whether this is a nationality/country theme (grouped separately in settings). */
    val isCountry: Boolean = false,
    /** Flag emoji, used only in the full-screen save/delete celebration. */
    val flag: String? = null,
) {
    GUARDIAN(
        label = "Guardian",
        accentLight = Color(0xFF0E6B5E),
        accentDark = Color(0xFF5BC9AE),
        gradient = listOf(Color(0xFF15A58C), Color(0xFF0E6B5E), Color(0xFF0B5248)),
        backgroundLight = Color(0xFFF3F4EF),
        backgroundDark = Color(0xFF121419),
        variantLight = Color(0xFFE7EDE4),
        variantDark = Color(0xFF1C1F26),
    ),
    MEADOW(
        label = "Meadow",
        accentLight = Color(0xFF1E8E5A),
        accentDark = Color(0xFF7FD1A3),
        gradient = listOf(Color(0xFF14B8A6), Color(0xFF12A57E), Color(0xFF1E8E5A)),
    ),
    BLOSSOM(
        label = "Blossom",
        accentLight = Color(0xFFE5588E),
        accentDark = Color(0xFFF48FB1),
        gradient = listOf(Color(0xFFFF8FB6), Color(0xFFE5588E), Color(0xFFC13C72)),
    ),
    OCEAN(
        label = "Ocean",
        accentLight = Color(0xFF2E6BE6),
        accentDark = Color(0xFF6FA0FF),
        gradient = listOf(Color(0xFF3B6FF6), Color(0xFF5B63F7), Color(0xFF7C4DFF)),
    ),

    // ----- Nationality themes (flag-inspired) -----
    QATAR(
        label = "Qatar",
        accentLight = Color(0xFF8A1538),
        accentDark = Color(0xFFE08BA3),
        gradient = listOf(Color(0xFFA81E47), Color(0xFF8A1538), Color(0xFF6E102C)),
        backgroundLight = Color(0xFFFBF2F5),
        backgroundDark = Color(0xFF160A0E),
        variantLight = Color(0xFFF3DFE6),
        variantDark = Color(0xFF2A141A),
        isCountry = true,
        flag = "🇶🇦",
    ),
    INDIA(
        label = "India",
        accentLight = Color(0xFFE8710A),
        accentDark = Color(0xFFFFB366),
        gradient = listOf(Color(0xFFFF9933), Color(0xFFF37335), Color(0xFF138808)),
        backgroundLight = Color(0xFFFFF6EC),
        backgroundDark = Color(0xFF15100A),
        variantLight = Color(0xFFFCE7CF),
        variantDark = Color(0xFF2A2014),
        isCountry = true,
        flag = "🇮🇳",
    ),
    PAKISTAN(
        label = "Pakistan",
        accentLight = Color(0xFF046A38),
        accentDark = Color(0xFF5FC98E),
        gradient = listOf(Color(0xFF0A8F4E), Color(0xFF046A38), Color(0xFF023D20)),
        backgroundLight = Color(0xFFEEF6F1),
        backgroundDark = Color(0xFF0A140E),
        variantLight = Color(0xFFD6EADE),
        variantDark = Color(0xFF15241B),
        isCountry = true,
        flag = "🇵🇰",
    ),
    CANADA(
        label = "Canada",
        accentLight = Color(0xFFD52B1E),
        accentDark = Color(0xFFF0877E),
        gradient = listOf(Color(0xFFE63946), Color(0xFFD52B1E), Color(0xFFA01B12)),
        backgroundLight = Color(0xFFFDF0EF),
        backgroundDark = Color(0xFF170A09),
        variantLight = Color(0xFFF7D9D6),
        variantDark = Color(0xFF2A1513),
        isCountry = true,
        flag = "🇨🇦",
    ),
    AUSTRALIA(
        label = "Australia",
        accentLight = Color(0xFF00247D),
        accentDark = Color(0xFF8FB0EA),
        gradient = listOf(Color(0xFF1E4FB0), Color(0xFF00247D), Color(0xFF012169)),
        backgroundLight = Color(0xFFEEF1F8),
        backgroundDark = Color(0xFF0A0D16),
        variantLight = Color(0xFFD6DEF0),
        variantDark = Color(0xFF141A28),
        isCountry = true,
        flag = "🇦🇺",
    ),
    IRELAND(
        label = "Ireland",
        accentLight = Color(0xFF169B62),
        accentDark = Color(0xFF6FD3A3),
        gradient = listOf(Color(0xFF169B62), Color(0xFF3FB07A), Color(0xFFFF883E)),
        backgroundLight = Color(0xFFEFF7F2),
        backgroundDark = Color(0xFF0A140E),
        variantLight = Color(0xFFD7EEE0),
        variantDark = Color(0xFF15241B),
        isCountry = true,
        flag = "🇮🇪",
    ),
    NEW_ZEALAND(
        label = "New Zealand",
        accentLight = Color(0xFF012169),
        accentDark = Color(0xFF86A6E8),
        gradient = listOf(Color(0xFF1E4FB0), Color(0xFF012169), Color(0xFF00133F)),
        backgroundLight = Color(0xFFEEF1F8),
        backgroundDark = Color(0xFF080B14),
        variantLight = Color(0xFFD4DDF0),
        variantDark = Color(0xFF121826),
        isCountry = true,
        flag = "🇳🇿",
    ),
}
