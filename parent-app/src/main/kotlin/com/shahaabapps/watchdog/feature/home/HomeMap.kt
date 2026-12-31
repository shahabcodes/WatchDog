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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.liveLocationPulse
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.OpenFreeMapSnapshot
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** A child to show on Home's map; [moving] while they are on the move, when their pin pulses as on the live map. */
internal data class MapChild(val key: String, val name: String, val point: MapPoint, val moving: Boolean = false)

/**
 * The children who are on the move, by key, from the positions Home saw their devices report
 * ([fixes], by device). Looked at again every few seconds, since a child who stops may send nothing new.
 */
@Composable
internal fun rememberMovingKids(kids: List<HomeKid>, live: Map<String, HomeLive>, fixes: Map<String, List<TrailPoint>>): Set<String> {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(MOVING_CHECK_MS)
            value = System.currentTimeMillis()
        }
    }
    val shown = kids.mapNotNull { kid ->
        val state = live[kid.key] ?: return@mapNotNull null
        // A position remembered from last time is not one the device just reported.
        val location = state.location?.takeUnless { state.remembered } ?: return@mapNotNull null
        // The device whose position stands for the child, as the summary picks it.
        val phone = state.device(kid.phoneId)?.phoneId ?: state.devices.firstOrNull()?.phoneId ?: return@mapNotNull null
        kid.key to (phone to location)
    }.toMap()
    return movingKeys(shown, fixes, now)
}

/**
 * The soft ring that spreads from the pin of a child on the move, in their colour, round a face
 * of [face]: the live map's ring. It repaints by itself, so the pins around it are not drawn again.
 */
@Composable
private fun MovingRing(childKey: String, face: Dp, modifier: Modifier = Modifier) {
    val color = childColorOf(childKey).from(false)
    val pulse = liveLocationPulse(animate = true)
    Canvas(modifier.size(face)) {
        val r = size.minDimension / 2f
        drawCircle(color = color.copy(alpha = RING_ALPHA * (1f - pulse)), radius = r * RING_FROM + pulse * r * RING_SPREAD)
    }
}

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
    /** With it, a child's own face is somewhere a held quick action can be dropped. */
    drag: ActionDrag? = null,
) {
    // White over the streets in the light theme, the page's navy in the dark one.
    val dark = AppTheme.colors.dark
    val page = if (dark) AppTheme.colors.groupedBackground else AppTheme.colors.card
    // Smaller pins once there are more than two children to fit.
    val face = if (familySize > 2) FACE_SMALL else FACE
    val still = rememberReducedMotion()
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
                .height(minOf(if (familySize > 2) FADE_HEIGHT_MANY else FADE_HEIGHT, height - SHEET_OVERLAP - FADE_ENDS_ABOVE))
                .background(
                    Brush.verticalGradient(
                        (if (dark) FADE_TOP_DARK else FADE_TOP) to page,
                        FADE_MIDDLE to page.copy(alpha = if (dark) FADE_ALPHA_DARK else FADE_ALPHA),
                        1f to page.copy(alpha = 0f),
                    ),
                ),
        )
        if (camera != null) {
            val pins = remember(children, camera, wPx, hPx, facePx) {
                groupPins(children.map { it to spotOf(it.point, camera, wPx, drawnH) }, within = facePx * SAME_PLACE)
            }
            pins.forEach { (group, spot) ->
                val shown = group.take(MAX_FACES)
                // Children at one place stand together in one white pill, smaller and side by side.
                val together = group.size > 1
                val pinFace = if (together) GROUP_FACE else face
                val edge = if (together) GROUP_EDGE else 0.dp
                val more = if (group.size > MAX_FACES) GROUP_MORE else 0.dp
                val widthDp = pinFace + GROUP_STEP * (shown.size - 1) + edge * 2 + more
                val heightDp = pinFace + edge * 2
                val width = with(density) { widthDp.roundToPx() }
                val heightPx = with(density) { heightDp.roundToPx() }
                // The pin's tip, under the faces, rests on the place itself.
                Box(
                    Modifier
                        .wrapContentSize(unbounded = true)
                        .offset { IntOffset((spot.x - width / 2f).roundToInt(), (spot.y - heightPx - tipPx).roundToInt()) }
                        // Children standing together share a pin, which is no one child's.
                        .then(if (together) Modifier else Modifier.dropPin(drag, group[0].key))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (group.size == 1) str(
                                R.string.p_open_x_s_page,
                                group[0].name,
                            ) else str(R.string.p_open_the_live_map),
                        ) { if (group.size == 1) onOpenChild(group[0].key) else onOpenMap() }
                        .semantics { contentDescription = group.joinToString(", ") { it.name } },
                ) {
                    Canvas(Modifier.size(widthDp, heightDp + PIN_TIP)) {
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
                    if (together) {
                        Box(Modifier.size(widthDp, heightDp).softShadow(8.dp, CircleShape).clip(CircleShape).background(Color.White))
                    }
                    // A child on the move has the live map's ring round their face; children standing together have none.
                    if (!together && !still && group[0].moving) MovingRing(group[0].key, pinFace)
                    shown.forEachIndexed { i, child ->
                        val at = Modifier.zIndex(i + 1f).padding(start = edge + GROUP_STEP * i, top = edge)
                        ChildFace(
                            name = child.name,
                            childKey = child.key,
                            size = pinFace,
                            ring = if (!together) 4.dp else if (i > 0) 3.dp else 0.dp,
                            modifier = at,
                        )
                    }
                    if (group.size > MAX_FACES) {
                        Text(
                            "+${group.size - MAX_FACES}",
                            fontSize = 16.sp,
                            lineHeight = 18.sp,
                            fontWeight = OkWeight.Title,
                            color = PIN_COUNT,
                            modifier = Modifier
                                .zIndex(MAX_FACES + 1f)
                                .padding(start = widthDp - GROUP_MORE - edge + 5.dp, top = (heightDp - 18.dp) / 2),
                        )
                    }
                }
            }
        }
        // OpenStreetMap asks for its credit wherever its map is shown.
        Text(
            str(R.string.p_openmaptiles_openstreetmap),
            fontSize = 12.sp,
            lineHeight = 12.sp,
            color = CREDIT_INK,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = SHEET_OVERLAP + 1.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = CREDIT_ALPHA))
                .padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

/**
 * How tall the map stands above the sheet of cards: nearly half the screen,
 * less on a short phone so the cards and the first notice still fit, and less
 * again for five or six [children], whose cards take a third row.
 */
internal fun mapHeight(screenHeight: Dp, children: Int = 1, notice: Boolean = false): Dp {
    val below = if (children in THREE_ROWS) BELOW_MAP + THIRD_ROW else BELOW_MAP
    // A notice stands between the cards and the four actions: the map gives way, so the actions stay above the Menu button.
    val room = if (notice) NOTICE_ROOM else 0.dp
    return maxOf(MIN_MAP, minOf(screenHeight * MAP_SHARE, screenHeight - below) - room)
}

/** How far the sheet's rounded top rises over the bottom of the map. */
internal val SHEET_OVERLAP = 34.dp
private val MIN_MAP = 200.dp
private val BELOW_MAP = 512.dp
private val THIRD_ROW = 86.dp
private val NOTICE_ROOM = 56.dp
private val THREE_ROWS = 5..6
private val SNAPSHOT_CROP = 22.dp
private val FACE = 72.dp
private val FACE_SMALL = 60.dp
private val GROUP_FACE = 50.dp
private val GROUP_STEP = 35.dp
private val GROUP_EDGE = 4.dp
private val GROUP_MORE = 34.dp
private val PIN_TIP = 12.dp
private val PIN_SIDE = 56.dp
private val PINS_FROM = 205.dp
private val PINS_ABOVE = 46.dp
private val FADE_HEIGHT = 250.dp
private val FADE_HEIGHT_MANY = 196.dp
private val FADE_ENDS_ABOVE = 64.dp
private val CREDIT_INK = Color(0xFF394A66)
private val PIN_COUNT = Color(0xFF14213D)
private const val MAP_SHARE = 0.455f

/** The ring of a child on the move, as the live map draws it: how strong it starts, where it starts and how far it spreads, in radii. */
private const val RING_ALPHA = 0.32f
private const val RING_FROM = 1.05f
private const val RING_SPREAD = 1.6f
private const val MOVING_CHECK_MS = 20_000L
private const val MAX_FACES = 3
private const val SAME_PLACE = 0.8f
private const val TIP_WIDTH = 0.75f
private const val PROBE_DEGREES = 0.001
private const val FADE_TOP = 0.48f
private const val FADE_MIDDLE = 0.66f
private const val FADE_ALPHA = 0.84f
private const val FADE_TOP_DARK = 0.44f
private const val FADE_ALPHA_DARK = 0.78f
private const val CREDIT_ALPHA = 0.86f
