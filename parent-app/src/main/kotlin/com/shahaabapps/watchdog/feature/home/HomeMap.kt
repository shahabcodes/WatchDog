package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.theme.AppTheme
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
internal fun HomeMap(children: List<MapChild>, style: MapStyle, onOpenMap: () -> Unit, modifier: Modifier = Modifier) {
    val page = AppTheme.colors.groupedBackground
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(MAP_HEIGHT)
            .background(AppTheme.colors.soft)
            .clickable(role = Role.Button, onClickLabel = "Open the live map", onClick = onOpenMap),
    ) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.roundToPx() }
        val hPx = with(density) { maxHeight.roundToPx() }
        // The picture is drawn this much taller than it is shown (see OpenFreeMapSnapshot).
        val drawnH = hPx + with(density) { SNAPSHOT_CROP.roundToPx() }
        val sidePx = with(density) { PIN_SIDE.roundToPx() }
        val topPx = with(density) { PINS_FROM.roundToPx() }
        val bottomPx = with(density) { PINS_ABOVE.roundToPx() }
        val facePx = with(density) { FACE.roundToPx() }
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
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(FADE_TOP to page, FADE_MIDDLE to page.copy(alpha = FADE_ALPHA), 1f to Color.Transparent),
                ),
        )
        if (camera != null) {
            val pins = remember(children, camera, wPx, hPx) {
                groupPins(children.map { it to spotOf(it.point, camera, wPx, drawnH) }, within = facePx * SAME_PLACE)
            }
            pins.forEach { (group, spot) ->
                val shown = group.take(MAX_FACES)
                val width = facePx + (shown.size - 1) * (facePx * OVERLAP).roundToInt()
                Row(
                    Modifier
                        .wrapContentSize(unbounded = true)
                        .offset { IntOffset((spot.x - width / 2f).roundToInt(), (spot.y - facePx / 2f).roundToInt()) }
                        // The cards name every child; here the faces would be read out twice.
                        .clearAndSetSemantics { },
                ) {
                    shown.forEachIndexed { i, child ->
                        ChildFace(
                            name = child.name,
                            childKey = child.key,
                            size = FACE,
                            ring = 3.dp,
                            modifier = Modifier
                                .zIndex((shown.size - i).toFloat())
                                .offset { IntOffset(-i * (facePx * (1 - OVERLAP)).roundToInt(), 0) },
                        )
                    }
                }
            }
        }
        // OpenStreetMap asks for its credit wherever its map is shown.
        Text(
            "© OpenMapTiles © OpenStreetMap contributors",
            fontSize = 10.sp,
            lineHeight = 12.sp,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = CREDIT_ABOVE)
                .clip(RoundedCornerShape(6.dp))
                .background(AppTheme.colors.card.copy(alpha = CREDIT_ALPHA))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

internal val MAP_HEIGHT = 330.dp

/** How far the sheet of cards rises over the bottom of the map. */
internal val SHEET_OVERLAP = 30.dp
private val SNAPSHOT_CROP = 22.dp
private val FACE = 56.dp
private val PIN_SIDE = 56.dp
private val PINS_FROM = 150.dp
private val PINS_ABOVE = 76.dp
private val CREDIT_ABOVE = SHEET_OVERLAP + 6.dp
private const val MAX_FACES = 3
private const val OVERLAP = 0.62f
private const val SAME_PLACE = 0.8f
private const val PROBE_DEGREES = 0.001
private const val FADE_TOP = 0.3f
private const val FADE_MIDDLE = 0.5f
private const val FADE_ALPHA = 0.75f
private const val CREDIT_ALPHA = 0.8f
