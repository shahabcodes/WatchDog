package com.shahaabapps.core.ui.tour

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * The room the tour bubble may use, in pixels: the overlay's [width], the safe
 * [top] and [bottom] edges (insets and margin already applied), the side [margin],
 * the [gap] between target and arrow, and how far the arrow keeps from the bubble's
 * corners ([arrowInset]).
 */
internal data class BubbleRoom(
    val width: Int,
    val top: Int,
    val bottom: Int,
    val margin: Int,
    val gap: Int,
    val arrowInset: Int,
)

/**
 * Where the bubble ([x], [y]) and its arrow ([arrowX], [arrowY]) go. [below] says
 * the bubble sits under the target (the arrow points up); [showArrow] is false
 * when the bubble fits neither side and floats instead.
 */
internal data class BubblePlacement(
    val x: Int,
    val y: Int,
    val arrowX: Int,
    val arrowY: Int,
    val below: Boolean,
    val showArrow: Boolean,
)

/**
 * Places the bubble below the target [hole] (or above, whichever has room),
 * clamped to [room], with its arrow pointing at the target's centre.
 */
internal fun placeBubble(hole: Rect, room: BubbleRoom, bubble: IntSize, arrow: IntSize): BubblePlacement {
    val top = room.top
    val bottom = room.bottom
    val need = bubble.height + arrow.height + room.gap
    val fitsBelow = bottom - hole.bottom >= need
    val fitsAbove = hole.top - top >= need
    val below = fitsBelow || (!fitsAbove && bottom - hole.bottom >= hole.top - top)
    val y = when {
        fitsBelow && below -> hole.bottom.roundToInt() + room.gap + arrow.height
        fitsAbove -> hole.top.roundToInt() - room.gap - arrow.height - bubble.height
        // A target taller than the room left: float the bubble near the bottom.
        else -> bottom - bubble.height
    }.coerceIn(top, (bottom - bubble.height).coerceAtLeast(top))
    val x = (hole.center.x.roundToInt() - bubble.width / 2)
        .coerceIn(room.margin, (room.width - room.margin - bubble.width).coerceAtLeast(room.margin))
    val inset = room.arrowInset
    val arrowX = hole.center.x.roundToInt()
        .coerceIn(x + inset, (x + bubble.width - inset).coerceAtLeast(x + inset)) - arrow.width / 2
    val arrowY = if (below) y - arrow.height else y + bubble.height
    return BubblePlacement(x = x, y = y, arrowX = arrowX, arrowY = arrowY, below = below, showArrow = fitsBelow || fitsAbove)
}
