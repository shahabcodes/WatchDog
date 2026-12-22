package com.shahaabapps.watchdog.util

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

// How one screen gives way to another. Going deeper, the new screen comes in from
// the right while the old one slips a little to the left and fades; going back
// runs it the other way. Tabs sit side by side, so they only cross-fade, briefly:
// two heavy screens (the live map) never overlap for long.
private const val MOVE_MS = 260
private const val LEAVE_MS = 140
private const val TAB_IN_MS = 180
private const val TAB_OUT_MS = 90

/** How much of the screen's width a screen travels: a short slide reads as movement without a long wait. */
private const val TRAVEL = 5

private fun <T> move() = tween<T>(MOVE_MS, easing = FastOutSlowInEasing)

/** A deeper screen arriving. */
fun forwardEnter(): EnterTransition = slideInHorizontally(move()) { it / TRAVEL } + fadeIn(tween(MOVE_MS))

/** The screen it covers. */
fun forwardExit(): ExitTransition = slideOutHorizontally(move()) { -it / TRAVEL } + fadeOut(tween(LEAVE_MS))

/** The screen underneath, coming back. */
fun backEnter(): EnterTransition = slideInHorizontally(move()) { -it / TRAVEL } + fadeIn(tween(MOVE_MS))

/** The deeper screen leaving. */
fun backExit(): ExitTransition = slideOutHorizontally(move()) { it / TRAVEL } + fadeOut(tween(LEAVE_MS))

fun tabEnter(): EnterTransition = fadeIn(tween(TAB_IN_MS, delayMillis = TAB_OUT_MS))

fun tabExit(): ExitTransition = fadeOut(tween(TAB_OUT_MS))
