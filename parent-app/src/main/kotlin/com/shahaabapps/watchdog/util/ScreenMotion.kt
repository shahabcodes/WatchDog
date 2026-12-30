package com.shahaabapps.watchdog.util

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

// How one screen gives way to another. Going deeper, the new screen slides in over
// the old one from the right, the whole width, while the old one slips a little to
// the left and dims; going back runs it the other way. Tabs sit side by side, so
// they only cross-fade, briefly: two heavy screens (the live map) never overlap for
// long. The old tab shrinks a touch as it goes. With animations turned off in the
// phone's settings every one of these lands at once.
private const val MOVE_MS = 340
private const val TAB_IN_MS = 180
private const val TAB_OUT_MS = 90
private const val TAB_SHRINK_MS = 190

/** The design's page move: quick off the mark, a long soft landing. */
private val MoveEasing = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)

/** How far the screen underneath slips aside, as a share of its width. */
private const val UNDER_SLIP = 0.28f

/** How strongly the screen underneath still shows once it has slipped aside. */
private const val UNDER_ALPHA = 0.75f

/** How small the tab being left gets. */
private const val TAB_SMALL = 0.985f

/** The screen going back lies under the one leaving. */
private const val UNDER = -1f

private fun <T> move() = tween<T>(MOVE_MS, easing = MoveEasing)

/** A deeper screen arriving: the whole width, over the screen it covers. */
fun forwardEnter(): EnterTransition = slideInHorizontally(move()) { it }

/** The screen it covers. */
fun forwardExit(): ExitTransition =
    slideOutHorizontally(move()) { -(it * UNDER_SLIP).toInt() } + fadeOut(move(), targetAlpha = UNDER_ALPHA)

/** The screen underneath, coming back. */
fun backEnter(): EnterTransition =
    slideInHorizontally(move()) { -(it * UNDER_SLIP).toInt() } + fadeIn(move(), initialAlpha = UNDER_ALPHA)

/** The deeper screen leaving: the whole width, over the screen coming back. */
fun backExit(): ExitTransition = slideOutHorizontally(move()) { it }

/** Going deeper where the two screens are not a navigation graph's: the new one is drawn on top by itself. */
fun forwardMove(): ContentTransform = forwardEnter() togetherWith forwardExit()

/** Going back there: the screen coming back is put under the one leaving. */
fun backMove(): ContentTransform = (backEnter() togetherWith backExit()).apply { targetContentZIndex = UNDER }

fun tabEnter(): EnterTransition = fadeIn(tween(TAB_IN_MS, delayMillis = TAB_OUT_MS))

fun tabExit(): ExitTransition = fadeOut(tween(TAB_OUT_MS)) + scaleOut(tween(TAB_SHRINK_MS), targetScale = TAB_SMALL)
