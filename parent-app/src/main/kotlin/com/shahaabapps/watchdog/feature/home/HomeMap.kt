package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.TrailPoint
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.MovableStreets
import com.shahaabapps.watchdog.util.SNAPSHOT_CROP
import com.shahaabapps.watchdog.util.StreetCamera
import com.shahaabapps.watchdog.util.StreetMap
import com.shahaabapps.watchdog.util.rememberStreetMap
import kotlinx.coroutines.delay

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
 * The top of Home: the streets, with each child's face where they are. A finger moves the
 * map about, two zoom it, and a small button brings the children back; a tap opens the live
 * map. It follows a child who has moved some twenty metres. Children at one place share a pin.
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
    val streets = rememberStreetMap(onOpenMap)
    val openMap = str(R.string.p_open_the_live_map)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .background(AppTheme.colors.soft)
            .streetTap(streets, openMap, onOpenMap),
    ) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.roundToPx() }
        val hPx = with(density) { maxHeight.roundToPx() }
        // The picture is drawn this much taller than it is shown (see OpenFreeMapSnapshot).
        val drawnH = hPx + with(density) { SNAPSHOT_CROP.roundToPx() }
        val sidePx = with(density) { PIN_SIDE.roundToPx() }
        val topPx = with(density) { PINS_FROM.roundToPx() }
        val bottomPx = with(density) { PINS_ABOVE.roundToPx() }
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
            MovableStreets(streets, StreetCamera(camera.lat, camera.lng, camera.zoom), style, Modifier.fillMaxSize())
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
            MapPins(
                children = children,
                face = face,
                drag = drag,
                spot = { at -> streets.spotOf(at.lat, at.lng)?.let { PinSpot(it.x, it.y) } ?: spotOf(at, camera, wPx, drawnH) },
                onOpen = { group -> if (group.size == 1) onOpenChild(group[0].key) else onOpenMap() },
                openLabel = { group -> if (group.size == 1) str(R.string.p_open_x_s_page, group[0].name) else openMap },
                onPan = streets::pan,
            )
        }
        if (streets.moved) {
            BackToThem(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = SHEET_OVERLAP + 8.dp)) { streets.comeBack() }
        }
        MapCredit(Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = SHEET_OVERLAP + 1.dp))
    }
}

/**
 * A tap on the streets does [does]. The map hears its own taps, since a finger also moves it: this is
 * the tap until the map has been made, and the same action for a screen reader afterwards.
 */
internal fun Modifier.streetTap(streets: StreetMap, does: String, onTap: () -> Unit): Modifier =
    if (streets.made) {
        semantics { onClick(does) { onTap(); true } }
    } else {
        clickable(role = Role.Button, onClickLabel = does, onClick = onTap)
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

/** The room for the greeting when there is no map under it. */
internal val NO_MAP = 140.dp
private val MIN_MAP = 200.dp
private val BELOW_MAP = 512.dp
private val THIRD_ROW = 86.dp
private val NOTICE_ROOM = 56.dp
private val THREE_ROWS = 5..6

/** A pin's face on Home and on a child's own page. */
internal val FACE = 72.dp
private val FACE_SMALL = 60.dp
private val PIN_SIDE = 56.dp
private val PINS_FROM = 205.dp
private val PINS_ABOVE = 46.dp
private val FADE_HEIGHT = 250.dp
private val FADE_HEIGHT_MANY = 196.dp
private val FADE_ENDS_ABOVE = 64.dp
private const val MAP_SHARE = 0.455f
private const val MOVING_CHECK_MS = 20_000L
private const val PROBE_DEGREES = 0.001
private const val FADE_TOP = 0.48f
private const val FADE_MIDDLE = 0.66f
private const val FADE_ALPHA = 0.84f
private const val FADE_TOP_DARK = 0.44f
private const val FADE_ALPHA_DARK = 0.78f
