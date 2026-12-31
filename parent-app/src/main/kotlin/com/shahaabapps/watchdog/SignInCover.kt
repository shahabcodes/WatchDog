package com.shahaabapps.watchdog

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.watchdog.ui.ParentAppState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// From sign-in to the app, as in the design: the page that signed in (its button a tick, the mark
// flown off) stays until what comes next can draw itself, and then the two change places. No
// empty page in between.

/** The opening page stays this long when nobody is signed in, unless it is tapped. */
private const val OPENING_MS = 2700L

/** How long the opening page has been up, and whether a tap has cut it short. */
internal class Opening {
    private val began = SystemClock.uptimeMillis()
    var skipped by mutableStateOf(false)

    /** What is left of the opening's time, in milliseconds. */
    fun left(): Int = (OPENING_MS - (SystemClock.uptimeMillis() - began)).coerceIn(1L, OPENING_MS).toInt()
}

/** The signed-out pages, kept over the app that follows a sign-in: [on] while they are, [leave] how far gone they are. */
internal class SignInCover(var last: ParentAppState) {
    var on by mutableStateOf(false)
    val leave = Animatable(0f)
}

private fun ParentAppState.hasAccount(): Boolean = this is ParentAppState.Ready || this is ParentAppState.NeedsProfile

/**
 * Keeps the signed-out pages up once [shown] goes from them to an account, until [ready] says the
 * page under them can draw (never longer than [COVER_MAX_MS]); then they change places in the
 * time of a page turn. At once under reduced motion.
 */
@Composable
internal fun rememberSignInCover(shown: ParentAppState, ready: Boolean): SignInCover {
    val cover = remember { SignInCover(shown) }
    if (shown != cover.last) {
        if (cover.last == ParentAppState.SignedOut && shown.hasAccount()) cover.on = true
        if (!shown.hasAccount()) cover.on = false
        cover.last = shown
    }
    val still = rememberReducedMotion()
    val keyboard = LocalSoftwareKeyboardController.current
    val drawn by rememberUpdatedState(ready)
    LaunchedEffect(cover.on) {
        if (!cover.on) {
            cover.leave.snapTo(0f)
            return@LaunchedEffect
        }
        keyboard?.hide()
        withTimeoutOrNull(COVER_MAX_MS) { snapshotFlow { drawn }.first { it } }
        // A frame or two more, so the page under has drawn what it just got.
        repeat(SETTLE_FRAMES) { withFrameNanos { } }
        if (!still) cover.leave.animateTo(1f, tween(PAGE_MS, easing = PAGE_EASING))
        cover.on = false
    }
    return cover
}

/** If the app has nothing to draw after this long, its own waiting page shows after all. */
private const val COVER_MAX_MS = 6000L
private const val SETTLE_FRAMES = 2

/** The design's page turn: 340 ms; the page behind sits 28% aside and a quarter darker. */
private const val PAGE_MS = 340
private val PAGE_EASING = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)
private const val PAGE_ASIDE = 0.28f
private const val PAGE_DIM = 0.25f

/**
 * The page under the signed-out pages while they leave. With [push] it comes in over them from the
 * far side (the profile after a new account); otherwise it waits behind, aside and darker, and
 * comes forward as they slide off (Home).
 */
@Composable
internal fun Modifier.underSignIn(cover: SignInCover, push: Boolean): Modifier {
    if (!cover.on) return this
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    return zIndex(if (push) 1f else 0f)
        .graphicsLayer {
            val left = 1f - cover.leave.value
            translationX = side * size.width * if (push) left else -PAGE_ASIDE * left
        }
        .drawWithContent {
            drawContent()
            if (!push) drawRect(Color.Black, alpha = PAGE_DIM * (1f - cover.leave.value))
        }
}

/** The signed-out pages as they leave: off to the far side, or with [push] a little aside and darker under the new page. */
@Composable
internal fun Modifier.signInLeaving(cover: SignInCover, push: Boolean): Modifier {
    if (!cover.on) return this
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    return graphicsLayer {
        val gone = cover.leave.value
        translationX = side * size.width * if (push) -PAGE_ASIDE * gone else gone
    }.drawWithContent {
        drawContent()
        if (push) drawRect(Color.Black, alpha = PAGE_DIM * cover.leave.value)
    }
}
