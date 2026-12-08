package com.shahaabapps.watchdog.ui.shell

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Height of the floating tab bar (and phone switcher) over the bottom of a tab
 * screen. Lists scroll on behind the bar, so they add this to their bottom
 * padding to let the last item scroll clear of it; 0 on screens without the bar.
 */
val LocalBottomBarInset = compositionLocalOf { 0.dp }
