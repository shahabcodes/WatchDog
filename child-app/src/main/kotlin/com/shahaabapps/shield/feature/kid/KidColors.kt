package com.shahaabapps.shield.feature.kid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.shahaabapps.shield.ui.isAppDark

/** The kid tabs' colours, in a light and a dark set that follow Shield's Appearance setting. */
@Immutable
internal data class KidColors(
    val bg: Color,
    val card: Color,
    /** Titles and main text. */
    val ink: Color,
    /** Links, icons, selected tab, week bars. */
    val accent: Color,
    val muted: Color,
    val chip: Color,
    val track: Color,
    /** The selected segment of a Today / This week style switch: lighter than [track] in both themes. */
    val segment: Color,
    /** The "You're protected" card. */
    val hero: Color,
    val heroSub: Color,
)

internal val LightKidColors = KidColors(
    bg = Color(0xFFF4F6FB),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF00133F),
    accent = Color(0xFF012169),
    muted = Color(0xFF4A5878),
    chip = Color(0xFFDCE6FF),
    track = Color(0xFFDDE3EF),
    segment = Color(0xFFFFFFFF),
    hero = Color(0xFF00133F),
    heroSub = Color(0xFFC7D3F0),
)

internal val DarkKidColors = KidColors(
    bg = Color(0xFF0B0D12),
    card = Color(0xFF171B24),
    ink = Color(0xFFF1F3F8),
    accent = Color(0xFF7EA6FF),
    muted = Color(0xFF9AA3B5),
    chip = Color(0xFF1E2C52),
    track = Color(0xFF232936),
    segment = Color(0xFF39414F),
    hero = Color(0xFF12265E),
    heroSub = Color(0xFFC7D3F0),
)

internal val kidColors: KidColors
    @Composable get() = if (isAppDark) DarkKidColors else LightKidColors

internal val KidGold = Color(0xFFF5B83D)
