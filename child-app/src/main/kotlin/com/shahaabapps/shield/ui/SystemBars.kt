package com.shahaabapps.shield.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** True when the current app theme (Shield's Appearance setting) is dark. */
val isAppDark: Boolean
    @Composable get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * Makes the status and navigation bar icons readable on the screen behind them:
 * dark icons on a light screen, light icons on a dark one. Without this the
 * icons follow the phone's dark mode, not the screen, and can vanish.
 * [lightNavigation] is for a page whose bottom is not the colour of its top (a sky over a light card).
 */
@Composable
fun SystemBarIcons(lightBackground: Boolean, lightNavigation: Boolean = lightBackground) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightBackground
            isAppearanceLightNavigationBars = lightNavigation
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
