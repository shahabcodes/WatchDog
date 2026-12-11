package com.shahaabapps.shield.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LocalCupertinoColors
import com.shahaabapps.shield.feature.kid.DarkKidColors

/** Card borders and dividers on the navy cards. */
private val NavySeparator = Color(0xFF232B3E)

/**
 * In dark mode, gives Shield's shared screens (Me's setup cards, Settings, Rules,
 * dialogs) the kid tabs' navy surfaces. Without it they used the shared green-grey
 * cards beside Home's navy ones. Light mode is unchanged.
 *
 * [content] sits at the same place in the tree in light and dark; only the colours
 * passed down change. Calling it from a different branch per theme made Compose
 * drop everything below on a theme switch (Shield jumped back to Home).
 */
@Composable
fun ShieldSurfaces(content: @Composable () -> Unit) {
    val dark = isAppDark
    val kid = DarkKidColors
    val base = MaterialTheme.colorScheme
    val scheme = if (!dark) base else base.copy(
        background = kid.bg,
        surface = kid.card,
        surfaceVariant = kid.track,
        surfaceContainerLowest = kid.bg,
        surfaceContainerLow = kid.card,
        surfaceContainer = kid.card,
        surfaceContainerHigh = kid.card,
        surfaceContainerHighest = kid.track,
    )
    val baseColors = AppTheme.colors
    val colors = if (!dark) baseColors else baseColors.copy(
        groupedBackground = kid.bg,
        card = kid.card,
        separator = NavySeparator,
        secondaryLabel = kid.muted,
    )
    // MaterialTheme resets the default text style; keep AppTheme's (its body font).
    val textStyle = LocalTextStyle.current
    CompositionLocalProvider(LocalCupertinoColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            CompositionLocalProvider(LocalTextStyle provides textStyle, content = content)
        }
    }
}
