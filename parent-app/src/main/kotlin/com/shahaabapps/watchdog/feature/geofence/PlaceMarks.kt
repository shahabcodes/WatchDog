package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.OpenFreeMapController
import com.shahaabapps.watchdog.util.drawGeoPolygon
import kotlin.math.abs
import kotlin.math.cos

// The flat marks of the map as the design draws them: a saved place's white label, a stop's
// numbered square, a drawn corner's diamond and the pale ground a place covers.

private val MARK_INK = Color(0xFF14213D)
private val MARK_BLUE = Color(0xFF2468EE)
internal val ZONE_FILL = Color(0x332F7BFF)
internal val ZONE_EDGE = Color(0xF2FFFFFF)
internal val ZONE_EDGE_WIDTH = 2.dp

/** The label (prototype `.pp`): 44 dp tall, its icon 21, standing 8 dp above the place's middle. */
private val LABEL_HEIGHT = 44.dp
private val LABEL_CORNER = 12.dp
private val LABEL_START = 7.dp
private val LABEL_END = 12.dp
private val LABEL_GAP = 6.dp
private val LABEL_ICON = 21.dp
private val LABEL_LIFT = 8.dp
private val LABEL_TEXT_MAX = 170.dp

/** The soft shadow under a label: a few faint plates, each a little wider, 3 dp down. */
private const val SHADOW_STEPS = 3
private val SHADOW_STEP = 2.dp
private val SHADOW_DROP = 3.dp
private val SHADOW_INK = Color(0x0F14213D)

/** A stop's square (prototype `.stn`): 38 dp in a 3 dp white ring, 6 dp more to the touch. */
private val STOP_SIZE = 38.dp
private val STOP_CORNER = 12.dp
private val STOP_RING = 3.dp
private val STOP_DROP = 2.dp
private val STOP_TOUCH = 25.dp

/** A drawn corner (prototype `.dotp`): an 18 dp white square in a 5 dp blue ring, stood on its point. */
private val CORNER_SIZE = 18.dp
private val CORNER_ROUND = 3.dp
private val CORNER_RING = 5.dp
private const val DIAMOND_DEGREES = 45f

/** A saved place's label, with its name already laid out. */
internal class PlaceMark(val place: Geofence, val name: TextLayoutResult, val icon: Painter, val ink: Color)

/** The label of every saved place, laid out again only when the places change. */
@Composable
internal fun rememberPlaceMarks(places: List<Geofence>, palette: MapPalette): List<PlaceMark> {
    val density = LocalDensity.current
    return remember(places, density, palette.measurer) {
        val widest = with(density) { LABEL_TEXT_MAX.roundToPx() }
        places.map { place ->
            PlaceMark(
                place = place,
                name = palette.measurer.measure(
                    text = place.name.ifBlank { str(R.string.p_new_place) },
                    style = OkType.label.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = widest),
                ),
                icon = palette.painterFor(place.icon),
                // The label is white on every map, so its icon keeps the light colours.
                ink = PlaceIcons.hueFor(place.icon).ink(dark = false),
            )
        }
    }
}

/** Where [mark] lies on the screen: above the place's middle; null when the map can't place it. */
private fun Density.markPlate(controller: OpenFreeMapController, mark: PlaceMark): Rect? {
    val at = controller.toScreen(mark.place.latitude, mark.place.longitude) ?: return null
    val width = (LABEL_START + LABEL_ICON + LABEL_GAP + LABEL_END).toPx() + mark.name.size.width
    val bottom = at.y - LABEL_LIFT.toPx()
    return Rect(at.x - width / 2f, bottom - LABEL_HEIGHT.toPx(), at.x + width / 2f, bottom)
}

/** The saved place whose label a tap at [tapLat], [tapLng] landed on, if any; the one drawn last (on top) wins. */
internal fun Density.markTapped(
    controller: OpenFreeMapController,
    marks: List<PlaceMark>,
    hidden: Set<String>,
    tapLat: Double,
    tapLng: Double,
): Geofence? {
    val tap = controller.toScreen(tapLat, tapLng) ?: return null
    return marks.lastOrNull { it.place.id !in hidden && markPlate(controller, it)?.contains(tap) == true }?.place
}

/** Every saved place's label, but for the [hidden] ones: where a child stands, their own pin says it. */
internal fun DrawScope.drawPlaceMarks(controller: OpenFreeMapController, marks: List<PlaceMark>, hidden: Set<String>) {
    marks.forEach { mark ->
        if (mark.place.id !in hidden) markPlate(controller, mark)?.let { drawMark(mark, it) }
    }
}

private fun DrawScope.drawMark(mark: PlaceMark, plate: Rect) {
    drawPlateShadow(plate, LABEL_CORNER.toPx())
    drawRoundRect(Color.White, plate.topLeft, plate.size, CornerRadius(LABEL_CORNER.toPx()))
    val icon = LABEL_ICON.toPx()
    val rtl = layoutDirection == LayoutDirection.Rtl
    val iconX = if (rtl) plate.right - LABEL_START.toPx() - icon else plate.left + LABEL_START.toPx()
    translate(left = iconX, top = plate.center.y - icon / 2f) {
        with(mark.icon) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(mark.ink)) }
    }
    val nameX = if (rtl) plate.left + LABEL_END.toPx() else iconX + icon + LABEL_GAP.toPx()
    drawText(mark.name, color = MARK_INK, topLeft = Offset(nameX, plate.center.y - mark.name.size.height / 2f))
}

private fun DrawScope.drawPlateShadow(plate: Rect, corner: Float) {
    for (step in 1..SHADOW_STEPS) {
        val grow = SHADOW_STEP.toPx() * step
        drawRoundRect(
            SHADOW_INK,
            topLeft = Offset(plate.left - grow, plate.top - grow + SHADOW_DROP.toPx()),
            size = Size(plate.width + grow * 2f, plate.height + grow * 2f),
            cornerRadius = CornerRadius(corner + grow),
        )
    }
}

/** A stop of the day: its number in white on a blue square, as in the day's list. */
internal fun DrawScope.drawStopMark(controller: OpenFreeMapController, lat: Double, lng: Double, number: Int, palette: MapPalette) {
    val at = controller.toScreen(lat, lng) ?: return
    val middle = Offset(at.x, at.y + STOP_DROP.toPx())
    val side = STOP_SIZE.toPx()
    val ring = STOP_RING.toPx()
    val square = Rect(middle.x - side / 2f, middle.y - side / 2f, middle.x + side / 2f, middle.y + side / 2f)
    drawPlateShadow(square, STOP_CORNER.toPx())
    drawRoundRect(
        Color.White,
        topLeft = Offset(square.left - ring, square.top - ring),
        size = Size(side + ring * 2f, side + ring * 2f),
        cornerRadius = CornerRadius((STOP_CORNER + STOP_RING).toPx()),
    )
    drawRoundRect(MARK_BLUE, square.topLeft, square.size, CornerRadius(STOP_CORNER.toPx()))
    val digits = palette.measurer.measure(number.toString(), STOP_NUMBER)
    drawText(digits, topLeft = Offset(middle.x - digits.size.width / 2f, middle.y - digits.size.height / 2f))
}

private val STOP_NUMBER: TextStyle = OkType.label.copy(
    fontSize = 16.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.Bold,
    color = Color.White,
)

/** Whether a tap at [tap] is on the square of a stop the map puts at [at]. */
internal fun Density.onStopMark(at: Offset, tap: Offset): Boolean {
    val reach = STOP_TOUCH.toPx()
    return abs(tap.x - at.x) <= reach && abs(tap.y - at.y - STOP_DROP.toPx()) <= reach
}

/** A corner of the area being drawn: a white square on its point, ringed in blue. */
internal fun DrawScope.drawCornerMark(controller: OpenFreeMapController, lat: Double, lng: Double) {
    val at = controller.toScreen(lat, lng) ?: return
    val ring = CORNER_RING.toPx()
    val side = CORNER_SIZE.toPx()
    val outer = side + ring * 2f
    rotate(DIAMOND_DEGREES, pivot = at) {
        drawRoundRect(
            MARK_BLUE,
            topLeft = Offset(at.x - outer / 2f, at.y - outer / 2f),
            size = Size(outer, outer),
            cornerRadius = CornerRadius(ring + CORNER_ROUND.toPx()),
        )
        drawRoundRect(
            Color.White,
            topLeft = Offset(at.x - side / 2f, at.y - side / 2f),
            size = Size(side, side),
            cornerRadius = CornerRadius(CORNER_ROUND.toPx()),
        )
    }
}

/** How flat the ground looks from where the camera is: 1 straight down, less when the map is tilted. */
internal fun OpenFreeMapController.groundSquash(): Float =
    cos(Math.toRadians(map?.cameraPosition?.tilt ?: 0.0)).toFloat()

/** The ground a round place covers: a pale blue wash in a thin white edge, lying flat on a tilted map. */
internal fun DrawScope.drawPlaceGround(controller: OpenFreeMapController, lat: Double, lng: Double, radiusMeters: Double) {
    val middle = controller.toScreen(lat, lng) ?: return
    val wide = controller.pixelsForMeters(lat, radiusMeters)
    if (wide <= 0f) return
    val tall = wide * controller.groundSquash()
    val topLeft = Offset(middle.x - wide, middle.y - tall)
    val size = Size(wide * 2f, tall * 2f)
    drawOval(ZONE_FILL, topLeft, size)
    drawOval(ZONE_EDGE, topLeft, size, style = Stroke(ZONE_EDGE_WIDTH.toPx()))
}

/** The ground a drawn area covers, in the same wash and edge. */
internal fun DrawScope.drawAreaGround(controller: OpenFreeMapController, corners: List<Pair<Double, Double>>) =
    drawGeoPolygon(controller, corners, ZONE_FILL, ZONE_EDGE, ZONE_EDGE_WIDTH.toPx())
