package com.shahaabapps.shield.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.ui.unit.IntOffset

// How the kids app's pages change places, as the design moves them. The callers pass
// stillPages() instead when the phone asks for less motion.

/** A page opening over another, and closing again: quick at first, then settling. */
private val PageEasing = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)
private const val PAGE_MS = 340

/** The page underneath moves this share of its width the other way, and dims to this. */
private const val PAGE_UNDER_SHIFT = 0.28f
private const val PAGE_UNDER_ALPHA = 0.75f

/** One page swapped for another: the old one goes first, then the new one is there. */
private const val SWAP_OUT_MS = 190
private const val SWAP_IN_MS = 120
private const val SWAP_OUT_SCALE = 0.985f

/** No motion: the new page is simply there. */
internal fun stillPages(): ContentTransform = ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)

/**
 * A page opened on top: it slides in from the end side while the one under it moves a
 * little the other way and dims. [z] keeps the new page above the old one.
 */
internal fun <S> AnimatedContentTransitionScope<S>.pushPage(z: Float): ContentTransform {
    val move = tween<IntOffset>(PAGE_MS, easing = PageEasing)
    val under = slideOutOfContainer(SlideDirection.Start, move) { (it * PAGE_UNDER_SHIFT).toInt() } +
        fadeOut(tween(PAGE_MS, easing = PageEasing), targetAlpha = PAGE_UNDER_ALPHA)
    return ContentTransform(slideIntoContainer(SlideDirection.Start, move), under, targetContentZIndex = z, sizeTransform = null)
}

/** Going back: the top page slides away to the end side and the one under it comes back. [z] keeps it underneath. */
internal fun <S> AnimatedContentTransitionScope<S>.popPage(z: Float): ContentTransform {
    val move = tween<IntOffset>(PAGE_MS, easing = PageEasing)
    val under = slideIntoContainer(SlideDirection.End, move) { (it * PAGE_UNDER_SHIFT).toInt() } +
        fadeIn(tween(PAGE_MS, easing = PageEasing), initialAlpha = PAGE_UNDER_ALPHA)
    return ContentTransform(under, slideOutOfContainer(SlideDirection.End, move), targetContentZIndex = z, sizeTransform = null)
}

/** A tab changed: the old page fades and shrinks a touch, then the new one fades in. */
internal fun swapPages(): ContentTransform = ContentTransform(
    targetContentEnter = fadeIn(tween(SWAP_IN_MS, delayMillis = SWAP_OUT_MS)),
    initialContentExit = fadeOut(tween(SWAP_OUT_MS, easing = EaseIn)) +
        scaleOut(tween(SWAP_OUT_MS, easing = EaseIn), targetScale = SWAP_OUT_SCALE),
    sizeTransform = null,
)
