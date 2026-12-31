package com.shahaabapps.core.ui.tour

import androidx.compose.ui.geometry.Rect

/** The room the tour's card may use, in pixels: its highest [top] and its lowest [bottom] edge. */
internal data class BubbleRoom(val top: Int, val bottom: Int)

/**
 * The top of the tour's card, [height] tall: at the bottom of the screen, and at the top
 * when it would cover more of the target [hole] down there than up here. A card taller
 * than the [room] starts at its top.
 */
internal fun placeBubble(hole: Rect, room: BubbleRoom, height: Int): Int {
    val low = (room.bottom - height).coerceAtLeast(room.top)
    return if (covered(hole, room.top, height) < covered(hole, low, height)) room.top else low
}

/** How much of [hole]'s height a card from [y] down covers. */
private fun covered(hole: Rect, y: Int, height: Int): Float =
    (minOf(hole.bottom, (y + height).toFloat()) - maxOf(hole.top, y.toFloat())).coerceAtLeast(0f)
