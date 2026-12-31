package com.shahaabapps.watchdog.feature.home

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.shahaabapps.core.ui.components.softShadow
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// How a quick action looks once it is lifted off its tile, and the small bits that fly when it lands.

/**
 * The lifted action itself: Give time is a gold coin saying how much a drop gives ("+15"); the others
 * are a white square holding the tile's own icon.
 */
@Composable
internal fun HeldPicture(action: QuickAction, modifier: Modifier = Modifier) {
    if (action.sheet == HomeSheet.GIVE) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(COIN_SIZE)
                .softShadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.radialGradient(COIN_COLORS))
                .border(3.dp, Color.White.copy(alpha = COIN_RIM), CircleShape),
        ) {
            Text(
                "+$DROP_MINUTES",
                color = COIN_INK,
                fontSize = 18.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.04).em,
            )
        }
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.size(HELD_SIZE).softShadow(18.dp, HELD_SHAPE).clip(HELD_SHAPE).background(Color.White),
        ) {
            Icon(action.icon, contentDescription = null, tint = action.color.tileInk(dark = false), modifier = Modifier.size(33.dp))
        }
    }
}

/**
 * The lifted action where [drag] draws it, on a page whose top left corner is at [origin] and which is
 * [pageWidth] wide. [words] is what letting go will do, on a dark label over it; the label keeps to the
 * middle of the page, so it is never cut at an edge.
 */
@Composable
internal fun HeldMark(action: QuickAction, drag: ActionDrag, origin: Offset, pageWidth: Float, words: String?) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clearAndSetSemantics { }
            .layout { measurable, _ ->
                val side = HELD_SIZE.roundToPx()
                val box = measurable.measure(Constraints.fixed(side, side))
                // It takes no room: its middle is set where the action is drawn.
                layout(0, 0) {
                    val at = drag.shown - origin
                    box.place((at.x - side / 2f).roundToInt(), (at.y - side / 2f).roundToInt())
                }
            }
            .graphicsLayer {
                rotationZ = drag.tilt
                scaleX = drag.grow
                scaleY = drag.grow
            },
    ) {
        HeldPicture(action)
        if (words != null) {
            Text(
                words,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val label = measurable.measure(Constraints())
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val x = drag.shown.x - origin.x
                            val middle = x.coerceIn(pageWidth * LABEL_FROM, (pageWidth * LABEL_TO).coerceAtLeast(pageWidth * LABEL_FROM))
                            val shift = if (pageWidth > 0f) (middle - x).roundToInt() else 0
                            label.place((constraints.maxWidth - label.width) / 2 + shift, -label.height - LABEL_ABOVE.roundToPx())
                        }
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(HELD_LABEL)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * The bits that fly out of the point [at] and fall, [millis] after an action landed there: eleven small
 * three-cornered pieces in four colours, each a little slower than the one before.
 */
internal fun DrawScope.drawBurst(at: Offset, millis: Float) {
    val bit = Path().apply {
        moveTo(BIT_TOP, 0f)
        lineTo(1f, 1f)
        lineTo(0f, BIT_LEFT)
        close()
    }
    repeat(BITS) { i ->
        val gone = BIT_EASING.transform((millis / (BIT_MS + i * BIT_STEP_MS)).coerceIn(0f, 1f))
        if (gone >= 1f) return@repeat
        val angle = i * FULL_TURN / BITS + BIT_FIRST_ANGLE
        val far = (BIT_NEAR + i % BIT_RINGS * BIT_RING_STEP).dp.toPx()
        val side = (BIT_SMALLEST + i % BIT_SIZES * BIT_SIZE_STEP).dp.toPx()
        val to = at + Offset(cos(angle) * far, sin(angle) * far + BIT_FALL.dp.toPx()) * gone
        translate(to.x, to.y) {
            rotate((BIT_TURN + i * BIT_TURN_STEP) * gone, pivot = Offset.Zero) {
                scale((1f - BIT_SHRINK * gone) * side, pivot = Offset.Zero) {
                    translate(-HALF, -HALF) { drawPath(bit, BIT_COLORS[i % BIT_COLORS.size], alpha = 1f - gone) }
                }
            }
        }
    }
}

/**
 * What a sheet opened from Home draws over itself: the action that was tapped, still springing back to its
 * tile while the sheet rises under it. Null where a sheet is opened from anywhere else.
 */
internal val LocalHeldOverSheet = compositionLocalOf<ActionDrag?> { null }

/**
 * The lifted action drawn over a sheet, in a small window of its own above it, for the moment it takes to
 * spring back. It stands where the page under the sheet draws it, and takes that small square's touches
 * only until it is gone.
 */
@Composable
internal fun HeldOverSheet() {
    val drag = LocalHeldOverSheet.current ?: return
    val held = drag.held ?: return
    val view = LocalView.current
    val side = with(LocalDensity.current) { OVER_SHEET_BOX.roundToPx() }
    val place = remember(view, drag) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                // The sheet has a window of its own: the tile's place on the screen is turned into a place in that window.
                val onScreen = IntArray(2).also(view::getLocationOnScreen)
                val inWindow = IntArray(2).also(view::getLocationInWindow)
                val home = drag.home + drag.windowOnScreen
                return IntOffset(
                    (home.x - (onScreen[0] - inWindow[0]) - popupContentSize.width / 2f).roundToInt(),
                    (home.y - (onScreen[1] - inWindow[1]) - popupContentSize.height / 2f).roundToInt(),
                )
            }
        }
    }
    Popup(popupPositionProvider = place, properties = PopupProperties(focusable = false, clippingEnabled = false)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(OVER_SHEET_BOX).clearAndSetSemantics { },
        ) {
            HeldPicture(
                held,
                Modifier.graphicsLayer {
                    // Never drawn outside its small window.
                    val most = (side - HELD_SIZE.toPx()) / 2f
                    translationX = (drag.shown.x - drag.home.x).coerceIn(-most, most)
                    translationY = (drag.shown.y - drag.home.y).coerceIn(-most, most)
                    rotationZ = drag.tilt
                    scaleX = drag.grow
                    scaleY = drag.grow
                },
            )
        }
    }
}

private val HELD_SIZE = 62.dp
private val HELD_SHAPE = RoundedCornerShape(21.dp)
private val HELD_LABEL = Color(0xFF14213D)
private val LABEL_ABOVE = 10.dp

/** The label's middle keeps between these shares of the page's width. */
private const val LABEL_FROM = 0.34f
private const val LABEL_TO = 0.66f
private val OVER_SHEET_BOX = 132.dp

private val COIN_SIZE = 58.dp
private val COIN_INK = Color(0xFF5E3B00)
private const val COIN_RIM = 0.45f
private val COIN_COLORS = listOf(Color(0xFFFFE08A), Color(0xFFFFC22E), Color(0xFFF7A911))

/** The burst: how many bits, how long the first takes and how much longer each next one, and where they go. */
private const val BITS = 11
private const val BIT_MS = 620f
private const val BIT_STEP_MS = 16f
internal const val BURST_MS = 780
private val BIT_EASING = CubicBezierEasing(0.15f, 0.7f, 0.4f, 1f)
private val BIT_COLORS = listOf(Color(0xFFFFC23D), Color(0xFF2F7BFF), Color(0xFFFF6B57), Color(0xFF19B98A))
private const val FULL_TURN = 6.283f
private const val BIT_FIRST_ANGLE = 0.4f
private const val BIT_NEAR = 44
private const val BIT_RINGS = 3
private const val BIT_RING_STEP = 26
private const val BIT_SMALLEST = 7
private const val BIT_SIZES = 4
private const val BIT_SIZE_STEP = 3
private const val BIT_FALL = 30
private const val BIT_TURN = 200f
private const val BIT_TURN_STEP = 40f
private const val BIT_SHRINK = 0.8f
private const val BIT_TOP = 0.5f
private const val BIT_LEFT = 0.8f
private const val HALF = 0.5f
