package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.liveLocationPulse
import kotlin.math.roundToInt

/**
 * The children's faces over the streets, each on the place itself. [spot] says where a place stands
 * now: it is read while the pins are being placed, so moving the map moves them without drawing
 * them again. Children closer than a face to each other share a pin.
 */
@Composable
internal fun MapPins(
    children: List<MapChild>,
    face: Dp,
    drag: ActionDrag?,
    spot: (MapPoint) -> PinSpot,
    onOpen: (List<MapChild>) -> Unit,
    openLabel: (List<MapChild>) -> String,
    /** A finger that starts on a face moves the map as well. */
    onPan: (Offset) -> Unit,
) {
    val density = LocalDensity.current
    val within = with(density) { face.toPx() } * SAME_PLACE
    val where by rememberUpdatedState(spot)
    val groups by remember(children, within) {
        derivedStateOf { groupPins(children.map { it to where(it.point) }, within).map { it.first } }
    }
    val pan by rememberUpdatedState(onPan)
    val panned = Modifier.pointerInput(Unit) {
        detectDragGestures { change, by ->
            change.consume()
            pan(by)
        }
    }
    // Places on the map are counted from the left in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize()) {
            groups.forEach { group ->
                key(group.map { it.key }) { MapPin(group, face, drag, { where(it) }, { onOpen(group) }, openLabel(group), panned) }
            }
        }
    }
}

@Composable
private fun MapPin(
    group: List<MapChild>,
    face: Dp,
    drag: ActionDrag?,
    where: (MapPoint) -> PinSpot,
    onOpen: () -> Unit,
    openLabel: String,
    panned: Modifier,
) {
    val still = rememberReducedMotion()
    val shown = group.take(MAX_FACES)
    // Children at one place stand together in one white pill, smaller and side by side.
    val together = group.size > 1
    val pinFace = if (together) GROUP_FACE else face
    val edge = if (together) GROUP_EDGE else 0.dp
    val more = if (group.size > MAX_FACES) GROUP_MORE else 0.dp
    val widthDp = pinFace + GROUP_STEP * (shown.size - 1) + edge * 2 + more
    val heightDp = pinFace + edge * 2
    Box(
        Modifier
            .wrapContentSize(unbounded = true)
            // The pin's tip, under the faces, rests on the place itself.
            .offset {
                val spots = group.map { where(it.point) }
                val x = spots.map { it.x }.average() - widthDp.toPx() / 2
                val y = spots.map { it.y }.average() - (heightDp + PIN_TIP).toPx()
                IntOffset(x.roundToInt(), y.roundToInt())
            }
            // Children standing together share a pin, which is no one child's.
            .then(if (together) Modifier else Modifier.dropPin(drag, group[0].key))
            .then(panned)
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen)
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
            ChildFace(
                name = child.name,
                childKey = child.key,
                size = pinFace,
                ring = if (!together) 4.dp else if (i > 0) 3.dp else 0.dp,
                modifier = Modifier.zIndex(i + 1f).padding(start = edge + GROUP_STEP * i, top = edge),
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

/** A round white button that brings the map back to the children, once a finger has moved it. */
@Composable
internal fun BackToThem(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier) {
        TopButton(str(R.string.sm_back_to_where_they_are), onClick) {
            Icon(OkIcons.FullScreen, contentDescription = null, tint = HOME_INK, modifier = Modifier.size(22.dp))
        }
    }
}

/** OpenStreetMap asks for its credit wherever its map is shown. */
@Composable
internal fun MapCredit(modifier: Modifier = Modifier) {
    Text(
        str(R.string.p_openmaptiles_openstreetmap),
        fontSize = 12.sp,
        lineHeight = 12.sp,
        color = CREDIT_INK,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = CREDIT_ALPHA))
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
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

private val GROUP_FACE = 50.dp
private val GROUP_STEP = 35.dp
private val GROUP_EDGE = 4.dp
private val GROUP_MORE = 34.dp
private val PIN_TIP = 12.dp
private val CREDIT_INK = Color(0xFF394A66)
private val PIN_COUNT = Color(0xFF14213D)
private const val RING_ALPHA = 0.32f
private const val RING_FROM = 1.05f
private const val RING_SPREAD = 1.6f
private const val MAX_FACES = 3
private const val SAME_PLACE = 0.8f
private const val TIP_WIDTH = 0.75f
private const val CREDIT_ALPHA = 0.86f
