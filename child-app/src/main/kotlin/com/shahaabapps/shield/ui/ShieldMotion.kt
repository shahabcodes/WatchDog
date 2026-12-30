package com.shahaabapps.shield.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.SettleEasing
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion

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

/** A note landing on a kids page comes up this far, over this long. */
private val LAND_FROM = 14.dp
private const val LAND_MS = 220

/** It is fully drawn before it has landed: a share of the way in. */
private const val LAND_FADE_RATE = 2f

/**
 * A tile or card of the kids pages that is tapped: it gives a little under the finger and springs back with a
 * slight overshoot, is cut to [shape] and takes the tap. What follows it (the fill, the edge, what is inside) is
 * drawn within. The spring is still where the phone asks for less motion; the tap is the same either way.
 */
@Composable
internal fun Modifier.kidTap(shape: Shape, onClickLabel: String? = null, onClick: () -> Unit): Modifier {
    val press = remember { MutableInteractionSource() }
    return pressBounce(press)
        .clip(shape)
        .clickable(press, LocalIndication.current, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
}

/**
 * A note that has just appeared on a kids page (an ask was sent, an answer came): it comes up a little and
 * settles with a slight overshoot. Drawing only, and still where the phone asks for less motion.
 */
@Composable
internal fun Modifier.kidLand(): Modifier {
    if (rememberReducedMotion()) return this
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(LAND_MS, easing = SettleEasing)) }
    return graphicsLayer {
        translationY = (1f - shown.value) * LAND_FROM.toPx()
        alpha = (shown.value * LAND_FADE_RATE).coerceIn(0f, 1f)
    }
}
