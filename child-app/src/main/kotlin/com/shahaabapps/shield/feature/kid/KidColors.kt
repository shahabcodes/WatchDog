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
    /** The fill of a note, a chooser tile and a bar's track. */
    val soft: Color,
    /** The thin line between rows and around an outlined tile. */
    val line: Color,
    /** A stronger line: an unchosen chip's edge, a grey week bar. */
    val line2: Color,
)

// The prototype's tokens (app.css :root and its dark set), so every kid page reads the same as the parent app.
internal val LightKidColors = KidColors(
    bg = Color(0xFFF5F8FD),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF14213D),
    accent = Color(0xFF1B5BE0),
    muted = Color(0xFF5B6780),
    chip = Color(0xFFE3EEFF),
    track = Color(0xFFE3EAF5),
    segment = Color(0xFFFFFFFF),
    hero = Color(0xFF2468EE),
    heroSub = Color(0xFFE3EEFF),
    soft = Color(0xFFEDF2F9),
    line = Color(0xFFE7ECF4),
    line2 = Color(0xFFCBD5E4),
)

internal val DarkKidColors = KidColors(
    bg = Color(0xFF0E1730),
    card = Color(0xFF17223F),
    ink = Color(0xFFF3F7FF),
    accent = Color(0xFF9CC1FF),
    muted = Color(0xFFB4C0DA),
    chip = Color(0xFF1D3566),
    track = Color(0xFF22305A),
    segment = Color(0xFF2F56B8),
    hero = Color(0xFF2C5BD2),
    heroSub = Color(0xFFC3D6FF),
    soft = Color(0xFF22305A),
    line = Color(0xFF27365F),
    line2 = Color(0xFF4A5E92),
)

internal val kidColors: KidColors
    @Composable get() = if (isAppDark) DarkKidColors else LightKidColors

internal val KidGold = Color(0xFFF5B83D)

/** One of the prototype's six icon hues: the pale fill behind an icon and the icon's own colour. */
@Immutable
internal class KidHue(private val bgLight: Long, private val inkLight: Long, private val bgDark: Long, private val inkDark: Long) {
    val bg: Color @Composable get() = Color(if (isAppDark) bgDark else bgLight)
    val ink: Color @Composable get() = Color(if (isAppDark) inkDark else inkLight)
}

internal object KidHues {
    val Blue = KidHue(0xFFE3EEFF, 0xFF2468EE, 0xFF1D3566, 0xFF86B4FF)
    val Coral = KidHue(0xFFFFE9E3, 0xFFE8513B, 0xFF4A2A33, 0xFFFF9A8A)
    val Violet = KidHue(0xFFECE8FF, 0xFF6A54E8, 0xFF322F66, 0xFFB9ACFF)
    val Green = KidHue(0xFFDBF6EC, 0xFF0C8F72, 0xFF17443F, 0xFF5FD9B6)
    val Yellow = KidHue(0xFFFFF0CC, 0xFFC77700, 0xFF463A1E, 0xFFFFC75A)
    val Neutral = KidHue(0xFFEAEFF6, 0xFF5B6780, 0xFF27365F, 0xFFA9B6D2)
}
