package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme

/*
 * How one row of the hour bars is drawn: a flat stub for a closed half hour, a
 * standing bar with a slanted roof for an open one, and a grip in the first and
 * the last open bar. A bar's shape is given on a grid 24 wide and 50 tall,
 * counted from its bottom left corner.
 */

/** A bar's height at its peak. */
private const val PEAK = 50f

/** How far across the bar the peak is. */
private const val PEAK_ACROSS = 9.6f

/** The roof's height at the bar's near edge. */
private const val NEAR_EAVE = 43f

/** The roof's height at the bar's far edge. */
private const val FAR_EAVE = 42.3f

/** The rounding of a bar's two bottom corners. */
private const val CORNER = 4f

/** Where the lit side of a bar meets the ground. */
private const val SIDE_FOOT = 14.9f

/** How far across the bar the roof's front corner is. */
private const val ROOF_FRONT_ACROSS = 10.8f

/** The height of the roof's front corner. */
private const val ROOF_FRONT = 36f

/** How much white is mixed into the tint for a bar's lit side. */
private const val SIDE_LIGHT = 0.26f

/** How much white is mixed into the tint for a bar's roof. */
private const val ROOF_LIGHT = 0.46f

/** The grips are nearly white on every tint. */
private const val GRIP_ALPHA = 0.95f

/** A standing bar's height. */
private val BAR_HEIGHT = 50.dp

/** The bars stand this far above the bottom of their track. */
private val GROUND_GAP = 4.dp

/** A closed half hour's stub. */
private val STUB_HEIGHT = 9.dp

/** The rounding of a stub. */
private val STUB_ROUND = 4.dp

/** A grip's height. */
private val GRIP_HEIGHT = 16.dp

/** A grip's bottom is this far above the ground the bars stand on. */
private val GRIP_LIFT = 14.dp

/** The colours of one row: a bar's front, lit side and roof, and a stub. */
private class BarPaint(val front: Color, val side: Color, val roof: Color, val idle: Color)

/** The bars of [row] for the window [start] to [end]. Open half hours stand in [tint]. */
@Composable
internal fun RowCanvas(row: Int, start: Int, end: Int, tint: Color, rtl: Boolean) {
    val paint = BarPaint(
        front = tint,
        side = lerp(tint, Color.White, SIDE_LIGHT),
        roof = lerp(tint, Color.White, ROOF_LIGHT),
        idle = AppTheme.colors.secondaryLabel.copy(alpha = 0.3f),
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val ends = openEnds(start, end)
        for (column in 0 until ROW_BARS) {
            val slot = slotOf(cellIn(row, column))
            val part = openPart(slot, start, end)
            drawBar(column, part, paint, rtl)
            if (part != null && slot == ends?.first) drawGrip(column, part, first = true, rtl = rtl)
            if (part != null && slot == ends?.second) drawGrip(column, part, first = false, rtl = rtl)
        }
    }
}

/** One half hour: a stub on the ground, and a bar standing over the open part of it. */
private fun DrawScope.drawBar(column: Int, part: BarPart?, paint: BarPaint, rtl: Boolean) {
    val bar = barWidth(size.width)
    val left = barLeft(column, size.width, rtl)
    val ground = size.height - GROUND_GAP.toPx()
    val stub = STUB_HEIGHT.toPx()
    drawRoundRect(paint.idle, Offset(left, ground - stub), Size(bar, stub), CornerRadius(STUB_ROUND.toPx()))
    if (part == null) return
    // The part runs along the day, so right-to-left it is counted from the bar's right side.
    val inset = if (rtl) 1f - part.to else part.from
    val box = BarBox(Rect(Offset(left + inset * bar, ground - BAR_HEIGHT.toPx()), Size((part.to - part.from) * bar, BAR_HEIGHT.toPx())))
    drawPath(frontPath(box), paint.front)
    drawPath(sidePath(box), paint.side)
    drawPath(roofPath(box), paint.roof)
}

/** The grip in the first or the last open bar: the ends a parent pulls. */
private fun DrawScope.drawGrip(column: Int, part: BarPart, first: Boolean, rtl: Boolean) {
    val width = barWidth(size.width) * GRIP_UNITS / BAR_UNITS
    val height = GRIP_HEIGHT.toPx()
    val top = size.height - GROUND_GAP.toPx() - GRIP_LIFT.toPx() - height
    drawRoundRect(
        Color.White.copy(alpha = GRIP_ALPHA),
        topLeft = Offset(gripLeft(column, part, first, size.width, rtl), top),
        size = Size(width, height),
        cornerRadius = CornerRadius(width / 2),
    )
}

/** Turns a spot on a bar's own grid into a spot on screen. */
private class BarBox(private val rect: Rect) {
    fun x(across: Float): Float = rect.left + rect.width * across / BAR_UNITS
    fun y(up: Float): Float = rect.bottom - rect.height * up / PEAK
}

/** The whole bar: the slanted roof line on top, two rounded corners on the ground. */
private fun frontPath(box: BarBox): Path = Path().apply {
    moveTo(box.x(0f), box.y(NEAR_EAVE))
    lineTo(box.x(PEAK_ACROSS), box.y(PEAK))
    lineTo(box.x(BAR_UNITS), box.y(FAR_EAVE))
    lineTo(box.x(BAR_UNITS), box.y(CORNER))
    quadraticTo(box.x(BAR_UNITS), box.y(0f), box.x(BAR_UNITS - CORNER), box.y(0f))
    lineTo(box.x(CORNER), box.y(0f))
    quadraticTo(box.x(0f), box.y(0f), box.x(0f), box.y(CORNER))
    close()
}

/** The lit side, from the peak down to the ground. */
private fun sidePath(box: BarBox): Path = Path().apply {
    moveTo(box.x(0f), box.y(NEAR_EAVE))
    lineTo(box.x(PEAK_ACROSS), box.y(PEAK))
    lineTo(box.x(SIDE_FOOT), box.y(0f))
    lineTo(box.x(CORNER), box.y(0f))
    quadraticTo(box.x(0f), box.y(0f), box.x(0f), box.y(CORNER))
    close()
}

/** The roof. */
private fun roofPath(box: BarBox): Path = Path().apply {
    moveTo(box.x(0f), box.y(NEAR_EAVE))
    lineTo(box.x(PEAK_ACROSS), box.y(PEAK))
    lineTo(box.x(BAR_UNITS), box.y(FAR_EAVE))
    lineTo(box.x(ROOF_FRONT_ACROSS), box.y(ROOF_FRONT))
    close()
}
