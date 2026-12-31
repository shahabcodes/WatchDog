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
// the left and dims; going back runs it the other way. Main pages sit side by side, so
// the next one only fades in, briefly, over the one it replaces: two heavy screens (the
// live map) never overlap for long. In a right-to-left language ([mirrored]) the slides
// run from the other side. With animations turned off in the phone's settings every one
// of these lands at once.
private const val MOVE_MS = 340
private const val TAB_MS = 190

/** The design's page move: quick off the mark, a long soft landing. */
private val MoveEasing = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)

/** The design's change between main pages: slow at first, then quickly there. */
private val TabEasing = CubicBezierEasing(0.42f, 0f, 1f, 1f)

/** How far the screen underneath slips aside, as a share of its width. */
private const val UNDER_SLIP = 0.28f

/** How strongly the screen underneath still shows once it has slipped aside. */
private const val UNDER_ALPHA = 0.75f

/** How small a main page gets as it fades away over the one coming back. */
private const val TAB_SMALL = 0.985f

/** All but solid: the page being replaced stays in full until the new one has faded in over it. */
private const val TAB_STAYS = 0.999f

/** The screen going back lies under the one leaving. */
private const val UNDER = -1f

private fun side(mirrored: Boolean): Int = if (mirrored) -1 else 1

private fun <T> move() = tween<T>(MOVE_MS, easing = MoveEasing)

/** A deeper screen arriving: the whole width, over the screen it covers. */
fun forwardEnter(mirrored: Boolean = false): EnterTransition = slideInHorizontally(move()) { it * side(mirrored) }

/** The screen it covers. */
fun forwardExit(mirrored: Boolean = false): ExitTransition =
    slideOutHorizontally(move()) { -(it * UNDER_SLIP).toInt() * side(mirrored) } + fadeOut(move(), targetAlpha = UNDER_ALPHA)

/** The screen underneath, coming back. */
fun backEnter(mirrored: Boolean = false): EnterTransition =
    slideInHorizontally(move()) { -(it * UNDER_SLIP).toInt() * side(mirrored) } + fadeIn(move(), initialAlpha = UNDER_ALPHA)

/** The deeper screen leaving: the whole width, over the screen coming back. */
fun backExit(mirrored: Boolean = false): ExitTransition = slideOutHorizontally(move()) { it * side(mirrored) }

/** Going deeper where the two screens are not a navigation graph's: the new one is drawn on top by itself. */
fun forwardMove(): ContentTransform = forwardEnter() togetherWith forwardExit()

/** Going back there: the screen coming back is put under the one leaving. */
fun backMove(): ContentTransform = (backEnter() togetherWith backExit()).apply { targetContentZIndex = UNDER }

private fun <T> beside() = tween<T>(TAB_MS, easing = TabEasing)

/** A main page arriving over the one it replaces. */
fun tabEnter(): EnterTransition = fadeIn(beside())

/** The one it replaces: there until the new page covers it. */
fun tabExit(): ExitTransition = fadeOut(beside(), targetAlpha = TAB_STAYS)

/** Going back between main pages: the page coming back is already whole, under the one leaving. */
fun tabBackEnter(): EnterTransition = EnterTransition.None

/** The one leaving, on top: it fades off it, shrinking a touch. */
fun tabBackExit(): ExitTransition = fadeOut(beside()) + scaleOut(beside(), targetScale = TAB_SMALL)
