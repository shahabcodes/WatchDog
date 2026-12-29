package com.shahaabapps.watchdog.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Height of the floating tab bar (and phone switcher) over the bottom of a tab
 * screen. Lists scroll on behind the bar, so they add this to their bottom
 * padding to let the last item scroll clear of it; 0 on screens without the bar.
 */
val LocalBottomBarInset = compositionLocalOf { 0.dp }

/**
 * Added to the Menu button's own height in [LocalBottomBarInset], so the last
 * control of a page scrolls well clear of the button (the prototype's pages end
 * 128 dp from the bottom, 48 dp above the button).
 */
internal val MENU_CLEAR = 22.dp

/** What the shell keeps for the pages drawn inside it: how many of them cover a main page as a full page now. */
class ShellChrome {
    internal var fullPages by mutableIntStateOf(0)
}

val LocalShellChrome = staticCompositionLocalOf { ShellChrome() }

/**
 * Call from a full page that is drawn in place of a main page (Bedtime or
 * School inside Rules, Tell me when, Quick setup): the floating Menu button and
 * its fade are hidden while the page shows, and [LocalBottomBarInset] is 0.
 */
@Composable
fun HideMenu() {
    val chrome = LocalShellChrome.current
    DisposableEffect(chrome) {
        chrome.fullPages++
        onDispose { chrome.fullPages-- }
    }
}

/**
 * Where any page inside the shell can lead, for the child now shown. A page
 * reads [LocalShellNav] instead of taking one more callback through the graph.
 */
class ShellNav(
    /** Bedtime as a page of its own, with no Menu button. */
    val openBedtime: () -> Unit = {},
    /** School time as a page of its own, with no Menu button. */
    val openSchool: () -> Unit = {},
    /** The child's Map, where their saved places are. */
    val openPlaces: () -> Unit = {},
    /** The child's Apps. */
    val openApps: () -> Unit = {},
    /** The readable guide. */
    val openGuide: () -> Unit = {},
    /** The walk-through over the real screens. */
    val startTour: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val openFamily: () -> Unit = {},
)

val LocalShellNav = compositionLocalOf { ShellNav() }

/** The key of the child now shown (the one colours, characters and photos go by); "" outside the shell. */
val LocalCurrentKidKey = compositionLocalOf { "" }
