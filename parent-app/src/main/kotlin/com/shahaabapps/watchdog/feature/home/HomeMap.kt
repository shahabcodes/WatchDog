package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.OpenFreeMapSnapshot
import kotlin.math.roundToInt

/** A child to show on Home's map. */
internal data class MapChild(val key: String, val name: String, val point: MapPoint)

/**
 * The top of Home: a still picture of the streets with each child's face where
 * they are. It is drawn again only when a child has moved some twenty metres;
 * a tap opens the live map. Children at one place share a pin.
 */
@Composable
internal fun HomeMap(
    children: List<MapChild>,
    familySize: Int,
    style: MapStyle,
    height: Dp,
    onOpenMap: () -> Unit,
    onOpenChild: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // White over the streets in the light theme, the page's navy in the dark one.
    val page = if (AppTheme.colors.dark) AppTheme.colors.groupedBackground else AppTheme.colors.card
    // Smaller pins once there are more than two children to fit.
    val face = if (familySize > 2) FACE_SMALL else FACE
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(AppTheme.colors.soft)
            .clickable(role = Role.Button, onClickLabel = str(R.string.p_open_the_live_map), onClick = onOpenMap),
    ) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.roundToPx() }
        val hPx = with(density) { maxHeight.roundToPx() }
        // The picture is drawn this much taller than it is shown (see OpenFreeMapSnapshot).
        val drawnH = hPx + with(density) { SNAPSHOT_CROP.roundToPx() }
        val sidePx = with(density) { PIN_SIDE.roundToPx() }
        val topPx = with(density) { PINS_FROM.roundToPx() }
        val bottomPx = with(density) { PINS_ABOVE.roundToPx() }
        val facePx = with(density) { face.roundToPx() }
        val tipPx = with(density) { PIN_TIP.roundToPx() }
        val points = children.map { it.point }
        val camera = remember(points, wPx, hPx) {
            fitCamera(points, wPx - 2 * sidePx, hPx - topPx - bottomPx)?.let { fit ->
                // The faces belong in the band under the headline, so the camera looks a little north of them.
                val bandMiddle = (topPx + hPx - bottomPx) / 2f
                val probe = spotOf(MapPoint(fit.lat + PROBE_DEGREES, fit.lng), fit, wPx, drawnH)
                val pxPerDegree = (drawnH / 2f - probe.y) / PROBE_DEGREES
                fit.copy(lat = fit.lat + (bandMiddle - drawnH / 2f) / pxPerDegree)
            }
        }
        if (camera != null) {
            OpenFreeMapSnapshot(
                lat = camera.lat,
                lng = camera.lng,
                zoom = camera.zoom,
                style = style,
                showDot = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // The page colour fades in from the top, so the greeting reads over the streets.
        Box(
            Modifier
                .fillMaxWidth()
                .height(FADE_HEIGHT)
                .background(
                    Brush.verticalGradient(FADE_TOP to page, FADE_MIDDLE to page.copy(alpha = FADE_ALPHA), 1f to Color.Transparent),
                ),
        )
        if (camera != null) {
            val pins = remember(children, camera, wPx, hPx, facePx) {
                groupPins(children.map { it to spotOf(it.point, camera, wPx, drawnH) }, within = facePx * SAME_PLACE)
            }
            pins.forEach { (group, spot) ->
                val shown = group.take(MAX_FACES)
                val step = (facePx * OVERLAP).roundToInt()
                val width = facePx + (shown.size - 1) * step
                // The pin's tip, under the faces, rests on the place itself.
                Box(
                    Modifier
                        .wrapContentSize(unbounded = true)
                        .offset { IntOffset((spot.x - width / 2f).roundToInt(), (spot.y - facePx - tipPx).roundToInt()) }
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (group.size == 1) str(
                                R.string.p_open_x_s_page,
                                group[0].name,
                            ) else str(R.string.p_open_the_live_map),
                        ) { if (group.size == 1) onOpenChild(group[0].key) else onOpenMap() }
                        .semantics { contentDescription = group.joinToString(", ") { it.name } },
                ) {
                    Canvas(Modifier.size(with(density) { width.toDp() }, face + PIN_TIP)) {
                        val middle = size.width / 2
                        val top = size.height - PIN_TIP.toPx() - 2.dp.toPx()
                        val half = PIN_TIP.toPx() * TIP_WIDTH
                        drawPath(
                            Path().apply {
                                moveTo(middle - half, top)
                                lineTo(middle + half, top)
                                lineTo(middle, size.height)
                                close()
                            },
                            Color.White,
                        )
                    }
                    shown.forEachIndexed { i, child ->
                        ChildFace(
                            name = child.name,
                            childKey = child.key,
                            size = face,
                            ring = 4.dp,
                            modifier = Modifier.zIndex((shown.size - i).toFloat()).offset { IntOffset(i * step, 0) },
                        )
                    }
                    if (group.size > MAX_FACES) {
                        Text(
                            "+${group.size - MAX_FACES}",
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = OkWeight.Title,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .zIndex(MAX_FACES + 1f)
                                .clip(CircleShape)
                                .background(PIN_COUNT)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
        // OpenStreetMap asks for its credit wherever its map is shown.
        Text(
            str(R.string.p_openmaptiles_openstreetmap),
            fontSize = 11.sp,
            lineHeight = 12.sp,
            color = CREDIT_INK,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = SHEET_OVERLAP + 6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = CREDIT_ALPHA))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/**
 * How tall the map stands above the sheet of cards: nearly half the screen,
 * less on a short phone so the cards and the first notice still fit.
 */
internal fun mapHeight(screenHeight: Dp): Dp = maxOf(MIN_MAP, minOf(screenHeight * MAP_SHARE, screenHeight - BELOW_MAP))

/** How far the sheet's rounded top rises over the bottom of the map. */
internal val SHEET_OVERLAP = 34.dp
private val MIN_MAP = 200.dp
private val BELOW_MAP = 512.dp
private val SNAPSHOT_CROP = 22.dp
private val FACE = 72.dp
private val FACE_SMALL = 56.dp
private val PIN_TIP = 12.dp
private val PIN_SIDE = 56.dp
private val PINS_FROM = 205.dp
private val PINS_ABOVE = 46.dp
private val FADE_HEIGHT = 250.dp
private val CREDIT_INK = Color(0xFF394A66)
private val PIN_COUNT = Color(0xFF14213D)
private const val MAP_SHARE = 0.455f
private const val MAX_FACES = 3
private const val OVERLAP = 0.62f
private const val SAME_PLACE = 0.8f
private const val TIP_WIDTH = 0.75f
private const val PROBE_DEGREES = 0.001
private const val FADE_TOP = 0.48f
private const val FADE_MIDDLE = 0.66f
private const val FADE_ALPHA = 0.84f
private const val CREDIT_ALPHA = 0.86f
