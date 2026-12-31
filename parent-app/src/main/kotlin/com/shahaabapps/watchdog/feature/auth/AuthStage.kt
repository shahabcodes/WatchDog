package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.OkSkyBack
import com.shahaabapps.core.ui.components.RiseEasing
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.feature.guide.NavyStatusBar
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

// The signed-out pages are one stage, as in the design: the sky at the top keeps its place from
// page to page and only grows or shrinks, the sheet under it follows its edge, and what is on the
// sheet rises in. No page slides over another.

/** How tall the sky was on the page before, so the next page's sky starts from there. */
internal class SkyMemory(var last: Dp? = null)

internal val LocalSkyMemory = staticCompositionLocalOf<SkyMemory?> { null }

/** The sky changes its height between pages in 0.8 s: slow away, fast through the middle, a long settle. */
private const val SKY_MS = 800
private val SKY_EASING = CubicBezierEasing(0.55f, 0f, 0.1f, 1f)

/**
 * How tall this page's sky is right now, on its way to [target]: it starts from where the page before
 * left it and takes 0.8 s to get there. A later change on the same page (the keyboard coming up)
 * springs. At once under reduced motion.
 */
@Composable
internal fun rememberSky(target: Dp): State<Dp> {
    val memory = LocalSkyMemory.current
    val still = rememberReducedMotion()
    val tall = remember { Animatable(memory?.last?.takeUnless { still } ?: target, Dp.VectorConverter) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(target, still) {
        val opening = first[0]
        first[0] = false
        when {
            still -> tall.snapTo(target)
            opening -> tall.animateTo(target, tween(SKY_MS, easing = SKY_EASING))
            else -> tall.animateTo(target, spring())
        }
    }
    val now = tall.value
    SideEffect { memory?.last = now }
    return tall.asState()
}

/**
 * A page of number keys: a [sheet] as tall as its keys at the bottom, and all the room above it is sky.
 * It opens as the others do: its sky starts as tall as the page before left it, and the sheet drops to
 * its place over what is [above] it, which is laid out for the full sky from the start.
 */
@Composable
internal fun KeysStage(
    modifier: Modifier = Modifier,
    page: Color = AUTH_PAGE,
    above: @Composable BoxScope.() -> Unit,
    sheet: @Composable () -> Unit,
) {
    NavyStatusBar()
    val memory = LocalSkyMemory.current
    val still = rememberReducedMotion()
    val from = remember { memory?.last?.takeUnless { still } }
    val dropped = remember { Animatable(if (from == null) 1f else 0f) }
    LaunchedEffect(still) {
        if (still) dropped.snapTo(1f) else dropped.animateTo(1f, tween(SKY_MS, easing = SKY_EASING))
    }
    val dark = AppTheme.colors.dark
    Layout(
        content = {
            Box(Modifier.authSky(dark))
            Box(content = above)
            Box { sheet() }
        },
        // What the sheet has not reached yet, below it, is the sheet's own colour.
        modifier = modifier.background(page),
    ) { (back, words, keys), room ->
        val sheetPlaced = keys.measure(room.copy(minHeight = 0))
        val overlap = SHEET_OVERLAP.roundToPx()
        val full = (room.maxHeight - sheetPlaced.height + overlap).coerceIn(0, room.maxHeight)
        val start = from?.roundToPx() ?: full
        val tall = (start + (full - start) * dropped.value).roundToInt().coerceIn(0, room.maxHeight)
        memory?.last = tall.toDp()
        val backPlaced = back.measure(Constraints.fixed(room.maxWidth, tall))
        val wordsPlaced = words.measure(Constraints.fixed(room.maxWidth, full))
        layout(room.maxWidth, room.maxHeight) {
            backPlaced.place(0, 0)
            wordsPlaced.place(0, 0)
            sheetPlaced.place(0, tall - overlap)
        }
    }
}

/** One page of the stage at a time: the page that is [page] replaces the one before in place. */
@Composable
internal fun StagePage(page: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    Box(modifier) { key(page) { content(page) } }
}

/** The sky while the keyboard is up, under the status bar: just room for the back button above the sheet's edge. */
private val SKY_TYPING = 88.dp

/** How far the sheet rides up over the sky. */
internal val SHEET_OVERLAP = 26.dp

private const val STEP_SLIDE_MS = 500
private val STEP_SLIDE = 70.dp

/**
 * A signed-out page: the sky with a round back button and whatever sits on it,
 * and the sheet that rides up over its bottom edge. The sky folds away while
 * the keyboard is up so the form has room; [typingSky] is what stays on the strip that is left.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuthStage(
    skyHeight: Dp,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    part: Int = 0,
    typingSky: (@Composable BoxScope.() -> Unit)? = null,
    sky: @Composable BoxScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    NavyStatusBar()
    val typing = WindowInsets.isImeVisible
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val tall by rememberSky(if (typing) statusBar + SKY_TYPING else skyHeight)
    Box(modifier.fillMaxSize().background(AUTH_PAGE).imePadding()) {
        Box(Modifier.fillMaxWidth().height(tall).authSky(AppTheme.colors.dark)) {
            if (!typing) sky() else typingSky?.invoke(this)
            OkSkyBack(onBack, Modifier.statusBarsPadding().padding(start = 16.dp, top = 8.dp))
        }
        // Each part of the sheet rises in turn when the page opens; a later step of the same page slides in from the side.
        val slid = remember { Animatable(0f) }
        var partShown by remember { mutableIntStateOf(part) }
        val still = rememberReducedMotion()
        LaunchedEffect(part) {
            if (part == partShown || still) return@LaunchedEffect
            val from = if (part > partShown) 1f else -1f
            partShown = part
            slid.snapTo(from)
            slid.animateTo(0f, tween(STEP_SLIDE_MS, easing = RiseEasing))
        }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        RisingPage(page = Unit) {
            Column(
                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(13.dp),
                modifier = Modifier
                    .padding(top = (tall - SHEET_OVERLAP).coerceAtLeast(0.dp))
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(AUTH_PAGE)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 26.dp)
                    .graphicsLayer {
                        translationX = slid.value * STEP_SLIDE.toPx() * if (rtl) -1 else 1
                        alpha = 1f - abs(slid.value)
                    },
                content = sheet,
            )
        }
    }
}

/** The mark fades in as its page opens. */
private const val MARK_FADE_MS = 240

/**
 * The mark on the sky, a little left of the middle, clear of the sheet's top edge. It follows its
 * [mood]; once [lifting] (what the page sent was taken) it waits a moment, then flies up and away.
 */
@Composable
internal fun BoxScope.StageMark(mood: MarkMood? = null, lifting: Boolean = false) {
    val seen = remember { Animatable(0f) }
    val still = rememberReducedMotion()
    LaunchedEffect(Unit) {
        if (still) seen.snapTo(1f) else seen.animateTo(1f, tween(MARK_FADE_MS))
    }
    val lift = liftOff(lifting)
    BrandMark(
        size = 126.dp,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .offset(x = (-5).dp)
            .padding(bottom = 36.dp)
            .graphicsLayer {
                alpha = seen.value
                lifted(lift.value)
            },
        mood = mood,
    )
}

/** The mark waits this long after the tick, then takes this long to fly off; the page goes on [PASSWORD_TICK_MS] after the tick. */
private const val LIFT_WAIT_MS = 420
private const val LIFT_MS = 860

/** How far along its flight away the mark is, 0 to 1, once it is [lifting]. It stays put under reduced motion. */
@Composable
internal fun liftOff(lifting: Boolean): State<Float> {
    val still = rememberReducedMotion()
    val lift = remember { Animatable(0f) }
    LaunchedEffect(lifting, still) {
        if (lifting && !still) lift.animateTo(1f, tween(LIFT_MS, LIFT_WAIT_MS, LinearEasing)) else lift.snapTo(0f)
    }
    return lift.asState()
}

/** The prototype's flight: across 250, a small bob, then up and out of the top, shrinking to .72 and leaning back 22 degrees. */
private val LIFT_ACROSS = 250.dp
private val LIFT_BOB = 26.dp
private val LIFT_UP = 340.dp
private const val LIFT_EASE_A = 1.6f
private const val LIFT_EASE_B = 0.6f
private const val LIFT_BOB_TURN = 3.1f
private const val LIFT_SHRINK = 0.28f
private const val LIFT_LEAN = -22f
private const val LIFT_LEAN_TURN = 2.2f

/** Draws the mark [k] of the way along its flight away (0 = where it stands). */
internal fun GraphicsLayerScope.lifted(k: Float) {
    if (k <= 0f) return
    val eased = k * k * (LIFT_EASE_A - LIFT_EASE_B * k)
    translationX += eased * LIFT_ACROSS.toPx()
    translationY += -LIFT_BOB.toPx() * sin(k * LIFT_BOB_TURN) - eased * LIFT_UP.toPx()
    rotationZ += LIFT_LEAN * sin(k * LIFT_LEAN_TURN)
    val size = 1f - LIFT_SHRINK * k
    scaleX *= size
    scaleY *= size
}
