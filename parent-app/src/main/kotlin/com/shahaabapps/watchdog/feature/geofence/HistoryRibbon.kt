package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import kotlin.math.roundToInt

/** The colours the day strip is drawn with. */
private class RibbonInk(val track: Color, val way: Color, val stay: Color, val ink: Color, val edge: Color)

/**
 * The day as one strip (prototype "Replay the day"): a block for every stay, in
 * the colour of its saved place ([placeTone]) with that place's picture on it, a
 * thin line for the way between two stays, and a handle at the playback moment:
 * the child's face ([faceKey]), or a plain knob until the child is known.
 * Tap or drag it to go to that moment. Time always runs left to right, also in
 * right-to-left languages, like a clock's day.
 */
@Composable
internal fun DayRibbon(
    stops: List<TravelStopItem>,
    startMs: Long,
    rangeMs: Long,
    /** Read while drawing, so playing redraws the strip without rebuilding the sheet. */
    progress: () -> Float,
    accent: Color,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** The child whose day this is; null while they are not loaded. */
    faceKey: String? = null,
    /** The strip only shows the day: the handle marks a moment, and nothing is dragged. */
    still: Boolean = false,
    /** What the strip lies on: the card's colour on the map's sheet, a soft fill on a white page. */
    track: Color = AppTheme.colors.card,
    /** A saved place's picture on its stay, where the stay is wide enough to hold it. */
    icons: Boolean = false,
) {
    val spans = remember(stops, startMs, rangeMs) { stopSpans(stops, startMs, rangeMs) }
    val scrub by rememberUpdatedState(onScrub)
    val ink = RibbonInk(
        track = track,
        way = AppTheme.colors.strongLine,
        stay = accent,
        ink = MaterialTheme.colorScheme.onSurface,
        edge = AppTheme.colors.card,
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .height(67.dp)
                .then(if (enabled && !still) Modifier.scrubFraction { scrub(it) } else Modifier),
        ) {
            val face = faceKey.takeIf { enabled }
            Canvas(Modifier.fillMaxSize()) {
                drawTrack(spans, ink)
                if (enabled) drawHandle(progress().coerceIn(0f, 1f), ink, knob = face == null)
            }
            if (icons) StayIcons(spans, maxWidth)
            if (face != null) HandleFace(face, constraints.maxWidth, progress)
        }
    }
}

/** The picture of each saved place, in the middle of its stay, on the stays wide enough for one. */
@Composable
private fun StayIcons(spans: List<StopSpan>, width: Dp) {
    spans.filter { it.saved && it.to - it.from > ICON_MIN_SHARE }.forEach { span ->
        Icon(
            PlaceIcons.forKey(span.icon),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .offset(x = width * ((span.from + span.to) / 2f) - StayIcon / 2, y = HandleRoom + (TrackHeight - StayIcon) / 2)
                .size(StayIcon),
        )
    }
}

/**
 * The child's face on the handle, in a ring of the card's colour. It only moves when [progress]
 * does, and takes no touches: the strip under it is what is dragged.
 */
@Composable
private fun HandleFace(childKey: String, widthPx: Int, progress: () -> Float) {
    Box(
        Modifier
            .offset {
                val half = FaceSize.toPx() / 2f
                val x = handleX(progress().coerceIn(0f, 1f), widthPx.toFloat(), half)
                IntOffset((x - half).roundToInt(), 0)
            }
            .size(FaceSize)
            .softShadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(AppTheme.colors.card)
            .padding(FaceRing),
    ) {
        ChildFace(name = "", childKey = childKey, size = FaceSize - FaceRing * 2)
    }
}

/** The handle's middle along the strip, kept [half] its width inside both ends. */
private fun handleX(at: Float, width: Float, half: Float): Float = (at * width).coerceIn(half, (width - half).coerceAtLeast(half))

/** The rounded track with the day's stays and the ways between them. */
private fun DrawScope.drawTrack(spans: List<StopSpan>, ink: RibbonInk) {
    val top = HandleRoom.toPx()
    val height = size.height - top
    drawRoundRect(ink.track, topLeft = Offset(0f, top), size = Size(size.width, height), cornerRadius = CornerRadius(TrackRadius.toPx()))
    val midY = top + height / 2f
    spans.zipWithNext { a, b ->
        if (b.from > a.to) {
            drawLine(
                ink.way,
                start = Offset(a.to * size.width, midY),
                end = Offset(b.from * size.width, midY),
                strokeWidth = WayWidth.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
    val inset = StayInset.toPx()
    // A very short stay still shows, as a sliver.
    val least = WayWidth.toPx()
    spans.forEach { span ->
        val width = ((span.to - span.from) * size.width).coerceAtLeast(least)
        val left = (span.from * size.width).coerceAtMost(size.width - width)
        drawRoundRect(
            // Each saved place in its own colour; a stay anywhere else in the strip's quiet grey-blue.
            color = span.tone?.let(::toneColor) ?: UNSAVED_STAY,
            topLeft = Offset(left, top + inset),
            size = Size(width, height - inset * 2f),
            cornerRadius = CornerRadius(StayRadius.toPx()),
        )
    }
}

/** The handle: a stem down through the strip and, unless the child's face tops it, a round [knob]. */
private fun DrawScope.drawHandle(at: Float, ink: RibbonInk, knob: Boolean) {
    val radius = KnobRadius.toPx()
    val ring = KnobRing.toPx()
    // The stem stays under the middle of whatever tops it.
    val x = handleX(at, size.width, if (knob) radius + ring else FaceSize.toPx() / 2f)
    drawLine(ink.ink, start = Offset(x, radius), end = Offset(x, size.height), strokeWidth = ring)
    if (knob) {
        drawCircle(ink.edge, radius = radius + ring, center = Offset(x, radius + ring))
        drawCircle(ink.stay, radius = radius, center = Offset(x, radius + ring))
    }
}

/** Tap or drag along the strip: the fraction of its width under the finger. */
private fun Modifier.scrubFraction(onFraction: (Float) -> Unit): Modifier =
    pointerInput(Unit) {
        detectTapGestures { offset -> onFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f)) }
    }.pointerInput(Unit) {
        detectHorizontalDragGestures { change, _ ->
            onFraction((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
        }
    }

/** Room above the track for the handle's knob. */
private val HandleRoom = 21.dp
private val TrackHeight = 46.dp
private val StayIcon = 20.dp

/** A stay narrower than this share of the strip has no room for its place's picture. */
private const val ICON_MIN_SHARE = 0.09f
private val TrackRadius = 14.dp
private val WayWidth = 6.dp
private val StayInset = 6.dp
private val StayRadius = 5.dp
private val KnobRadius = 9.dp
private val KnobRing = 3.dp

/** The child's face on the handle (38 dp), with its ring. */
private val FaceSize = 44.dp
private val FaceRing = 3.dp

/** A stay somewhere that isn't a saved place (prototype `#A9BBD6`). */
private val UNSAVED_STAY = Color(0xFFA9BBD6)

/** The design's colour for each tone a saved place can have. */
private val TONE_COLORS = mapOf(
    PlaceTone.BLUE to Color(0xFF2F7BFF),
    PlaceTone.AMBER to Color(0xFFFFB01F),
    PlaceTone.GREEN to Color(0xFF19B98A),
    PlaceTone.CORAL to Color(0xFFFF6B57),
    PlaceTone.VIOLET to Color(0xFF7560EC),
    PlaceTone.PINK to Color(0xFFDC3F7E),
    PlaceTone.TEAL to Color(0xFF0FA3B1),
    PlaceTone.ORANGE to Color(0xFFF08A24),
)

private fun toneColor(tone: PlaceTone): Color = TONE_COLORS.getValue(tone)
