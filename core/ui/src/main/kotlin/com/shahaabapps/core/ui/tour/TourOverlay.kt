package com.shahaabapps.core.ui.tour

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.theme.AppTheme

/**
 * Runs the tour and draws it over the whole screen (bottom bar included). Put
 * it last inside the screen's root Box. While a sheet or menu with a
 * [TourLayer] is open, that layer draws instead, since it sits in a window above.
 * System Back steps back (and leaves the tour on step 1).
 */
@Composable
fun TourHost(controller: TourController, navigator: TourNavigator, modifier: Modifier = Modifier) {
    val currentNavigator by rememberUpdatedState(navigator)
    LaunchedEffect(controller) { controller.drive { currentNavigator } }
    if (!controller.active) return
    BackHandler(enabled = controller.layers.isEmpty()) { controller.back() }
    if (controller.layers.isEmpty()) TourSpotlight(controller, modifier.fillMaxSize())
}

/**
 * Put inside a ModalBottomSheet's or DropdownMenu's content: while the tour runs,
 * it opens a full-screen popup above that window, so the spotlight isn't hidden
 * under the sheet. Back in the popup steps the tour back.
 */
@Composable
fun TourLayer() {
    val tour = LocalTour.current ?: return
    if (!tour.active) return
    val token = remember { Any() }
    DisposableEffect(tour, token) {
        tour.layers.add(token)
        onDispose { tour.layers.remove(token) }
    }
    if (tour.layers.lastOrNull() !== token) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val screen = remember(context) { screenSize(context) }
    Popup(
        popupPositionProvider = FullScreenPosition,
        onDismissRequest = { tour.back() },
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            clippingEnabled = false,
        ),
    ) {
        with(density) {
            TourSpotlight(tour, Modifier.requiredSize(screen.width.toDp(), screen.height.toDp()))
        }
    }
}

private object FullScreenPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

// The activity's full window size (a sheet's or menu's own window can be smaller).
private fun screenSize(context: Context): IntSize {
    var c: Context? = context
    while (c is ContextWrapper && c !is Activity) c = c.baseContext
    val decor = (c as? Activity)?.window?.decorView
    if (decor != null && decor.width > 0) return IntSize(decor.width, decor.height)
    val metrics = context.resources.displayMetrics
    return IntSize(metrics.widthPixels, metrics.heightPixels)
}

/**
 * The dimmed scrim with a rounded cut-out and glow ring around the current
 * target, and the explanation bubble beside it. Swallows every touch: the tour
 * is driven by its buttons only.
 */
@Composable
private fun TourSpotlight(tour: TourController, modifier: Modifier) {
    val step = tour.current ?: return
    val reduced = rememberReducedMotion()
    val view = LocalView.current
    val density = LocalDensity.current
    // This overlay's own top-left on screen; targets report screen coordinates.
    var origin by remember { mutableStateOf<Offset?>(null) }
    val pad = with(density) { 8.dp.toPx() }
    val corner = with(density) { 18.dp.toPx() }

    // The target, in this overlay's coordinates, with breathing room.
    val target = if (tour.ready) tour.bounds[step.target] else null
    val hole = origin?.let { o -> target?.translate(-o)?.inflate(pad) }

    // Slide the cut-out from the last target to the new one (snap with reduced motion).
    val rect = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(hole) {
        if (hole == null) return@LaunchedEffect
        if (!placed || reduced) rect.snapTo(hole) else rect.animateTo(hole, tween(280, easing = FastOutSlowInEasing))
        placed = true
    }
    val holeAlpha by animateFloatAsState(
        targetValue = if (hole != null && placed) 1f else 0f,
        animationSpec = if (reduced) snap() else tween(160),
        label = "tourHole",
    )

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scrim = Color.Black.copy(alpha = if (dark) 0.74f else 0.62f)
    val glow = AppTheme.colors.gold

    Box(
        modifier = modifier
            .onGloballyPositioned { origin = it.positionInWindow() + view.windowOrigin() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            drawRect(scrim)
            if (holeAlpha > 0f) {
                val r = rect.value
                val radius = CornerRadius(corner, corner)
                drawRoundRect(
                    color = Color.Black,
                    topLeft = r.topLeft,
                    size = r.size,
                    cornerRadius = radius,
                    alpha = holeAlpha,
                    blendMode = BlendMode.DstOut,
                )
                // Soft glow: a wide faint ring under a crisp one.
                val wide = 10.dp.toPx()
                drawRoundRect(
                    color = glow.copy(alpha = 0.22f * holeAlpha),
                    topLeft = r.topLeft - Offset(wide / 2, wide / 2),
                    size = Size(r.width + wide, r.height + wide),
                    cornerRadius = CornerRadius(corner + wide / 2, corner + wide / 2),
                    style = Stroke(width = wide),
                )
                drawRoundRect(
                    color = glow.copy(alpha = holeAlpha),
                    topLeft = r.topLeft,
                    size = r.size,
                    cornerRadius = radius,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        if (hole != null) {
            TourBubbleLayout(hole = hole) {
                TourBubble(tour, step)
                BubbleArrow()
            }
        }
    }
}
