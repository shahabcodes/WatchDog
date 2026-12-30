package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY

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

/** A closed half hour's stub, in light and in dark. */
private val STUB = Color(0xFFC4D2EA)
private val STUB_DARK = Color(0xFF455D85)

/**
 * The colour of the sky through the day, as minute of the day to colour: navy
 * at night, blue in the morning, gold and orange at sunset, violet after it.
 */
private val DAY_TINTS = listOf(
    0 to Color(0xFF1C2C5C), 230 to Color(0xFF2C4488), 320 to Color(0xFF4F6FD0), 385 to Color(0xFF6FA8FF),
    465 to Color(0xFF7CC6FF), 540 to Color(0xFF5FD3E0), 600 to Color(0xFF4CCFB0), 660 to Color(0xFF4FC3F7),
    770 to Color(0xFF2F9BFF), 900 to Color(0xFF2F7BFF), 975 to Color(0xFF4FA0FF), 1035 to Color(0xFF7CC6FF),
    1062 to Color(0xFFCFE3E6), 1080 to Color(0xFFFFE3A0), 1095 to Color(0xFFFFC23D), 1160 to Color(0xFFFF9A5C),
    1235 to Color(0xFF7F69F2), 1310 to Color(0xFF3F5BD9), MINUTES_PER_DAY to Color(0xFF1C2C5C),
)

/** [from] with [share] of [to] mixed in, each of red, green and blue on its own. */
private fun mix(from: Color, to: Color, share: Float): Color {
    val t = share.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * t,
        green = from.green + (to.green - from.green) * t,
        blue = from.blue + (to.blue - from.blue) * t,
    )
}

/** The colour a bar stands in at [minute] of the day: the sky at that time. */
internal fun dayTint(minute: Int): Color {
    val at = Math.floorMod(minute, MINUTES_PER_DAY)
    val next = DAY_TINTS.indexOfFirst { it.first >= at }.coerceAtLeast(1)
    val (from, early) = DAY_TINTS[next - 1]
    val (to, late) = DAY_TINTS[next]
    return mix(early, late, (at - from).toFloat() / (to - from))
}

/** The colours of one bar: its front, lit side and roof. */
private class BarPaint(val front: Color, val side: Color, val roof: Color)

/** The colours of the bar of [slot], taken at the middle of its half hour. */
private fun paintOf(slot: Int): BarPaint {
    return paintOf(dayTint(slot * SLOT_MINUTES + SLOT_MINUTES / 2))
}

private fun paintOf(tint: Color): BarPaint =
    BarPaint(front = tint, side = mix(tint, Color.White, SIDE_LIGHT), roof = mix(tint, Color.White, ROOF_LIGHT))

/**
 * The bars of [row] for the window [start] to [end]. Each open half hour stands in the colour of its time of day.
 * With [motion] the bars rise and sink; without it they are simply drawn as they are.
 */
@Composable
internal fun RowCanvas(row: Int, start: Int, end: Int, rtl: Boolean, motion: BarMotion? = null) {
    val idle = if (AppTheme.colors.dark) STUB_DARK else STUB
    val paints = remember(row) { List(ROW_BARS) { column -> paintOf(slotOf(cellIn(row, column))) } }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val ends = openEnds(start, end)
        for (column in 0 until ROW_BARS) {
            val cell = cellIn(row, column)
            val slot = slotOf(cell)
            val part = openPart(slot, start, end)
            val now = motion.frameOf(cell, part)
            val own = paints[column]
            val tint = now.tint(idle, own.front)
            drawBar(column, now, if (tint == own.front) own else paintOf(tint), idle, rtl)
            if (part != null && now.grips && slot == ends?.first) drawGrip(column, part, first = true, rtl = rtl)
            if (part != null && now.grips && slot == ends?.second) drawGrip(column, part, first = false, rtl = rtl)
        }
    }
}

/** One half hour: a stub on the ground, and a bar standing over the open part of it. */
private fun DrawScope.drawBar(column: Int, now: BarFrame, paint: BarPaint, idle: Color, rtl: Boolean) {
    val bar = barWidth(size.width)
    val left = barLeft(column, size.width, rtl)
    val ground = size.height - GROUND_GAP.toPx()
    val stub = STUB_HEIGHT.toPx()
    drawRoundRect(idle, Offset(left, ground - stub), Size(bar, stub), CornerRadius(STUB_ROUND.toPx()))
    val part = now.part ?: return
    // The part runs along the day, so right-to-left it is counted from the bar's right side.
    val inset = if (rtl) 1f - part.to else part.from
    drawStandingBar(left + inset * bar, (part.to - part.from) * bar, ground, paint, now.rise)
}

/**
 * A standing bar [width] wide from [left] on [ground]: its front, its lit side and its slanted roof.
 * [rise] is how far it stands, 1 being its full height.
 */
private fun DrawScope.drawStandingBar(left: Float, width: Float, ground: Float, paint: BarPaint, rise: Float) {
    if (rise <= 0f) return
    val height = BAR_HEIGHT.toPx() * rise
    val box = BarBox(Rect(Offset(left, ground - height), Size(width, height)))
    drawPath(frontPath(box), paint.front)
    drawPath(sidePath(box), paint.side)
    drawPath(roofPath(box), paint.roof)
}

/** The same bar in the colour [tint], for a page that draws its own set of open half hours. */
internal fun DrawScope.drawStandingBar(left: Float, width: Float, ground: Float, tint: Color, rise: Float = 1f) {
    drawStandingBar(left, width, ground, paintOf(tint), rise)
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
