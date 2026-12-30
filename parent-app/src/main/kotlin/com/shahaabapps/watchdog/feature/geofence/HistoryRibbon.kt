package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.SettleEasing
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.travel.TravelStopItem
import kotlin.math.roundToInt

/** The colours the day strip is drawn with. */
private class RibbonInk(val track: Color, val way: Color, val stay: Color, val ink: Color, val edge: Color)

/**
 * The day as one strip (prototype "Replay the day"): a block for every stay, in
 * the colour of its saved place ([placeTone]) with that place's picture on it, a
 * thin line for the way between two stays, and a handle at the playback moment:
 * the child's face ([faceKey]), or a plain knob until the child is known.
 * Tap or drag the strip to go to that moment, or take the face itself and drag it
 * along the day: it stays under the finger and is left where it is let go. Time
 * always runs left to right, also in right-to-left languages, like a clock's day.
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
    /** The moment the handle stands at, in words ("3:02 PM"): what TalkBack says for the face being dragged. */
    timeLabel: () -> String = { "" },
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
            when {
                face == null -> Unit
                still -> HandleFace(face, constraints.maxWidth, progress)
                else -> FaceThumb(face, constraints.maxWidth, progress, timeLabel) { scrub(it) }
            }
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
 * The child's face on a strip that only shows the day. It only moves when [progress] does, and
 * takes no touches.
 */
@Composable
private fun HandleFace(childKey: String, widthPx: Int, progress: () -> Float) {
    FaceDisc(
        childKey,
        Modifier.offset {
            val half = FaceSize.toPx() / 2f
            val x = handleX(progress().coerceIn(0f, 1f), widthPx.toFloat(), half)
            IntOffset((x - half).roundToInt(), 0)
        },
    )
}

/**
 * The child's face as the strip's thumb (prototype "Replay the day"): taken hold of and dragged
 * along the day, it stays under the finger, the replay follows it ([onScrub], 0..1), and it is
 * left where it is let go. 48 dp to the touch around the 44 dp face; it grows a little while
 * held. TalkBack reads it as a slider at [time].
 */
@Composable
private fun FaceThumb(childKey: String, widthPx: Int, progress: () -> Float, time: () -> String, onScrub: (Float) -> Unit) {
    var held by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(
        targetValue = if (held) HELD_SCALE else 1f,
        animationSpec = tween(if (rememberReducedMotion()) 0 else HELD_MS, easing = SettleEasing),
        label = "faceHeld",
    )
    val at by rememberUpdatedState(progress)
    val says = str(R.string.qb_drag_to_move_through_the_day)
    val moment = time()
    val value = progress().coerceIn(0f, 1f)
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .offset {
                val x = handleX(at().coerceIn(0f, 1f), widthPx.toFloat(), FaceSize.toPx() / 2f)
                IntOffset((x - ThumbTouch.toPx() / 2f).roundToInt(), 0)
            }
            .size(ThumbTouch)
            .dragFace(widthPx, at = { at() }, onHeld = { held = it }, onScrub = onScrub)
            .semantics {
                contentDescription = says
                stateDescription = moment
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { to ->
                    onScrub(to.coerceIn(0f, 1f))
                    true
                }
            },
    ) {
        FaceDisc(
            childKey,
            Modifier.graphicsLayer {
                scaleX = grow
                scaleY = grow
            },
        )
    }
}

/** The face in a ring of the card's colour, with a soft shadow. */
@Composable
private fun FaceDisc(childKey: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(FaceSize)
            .softShadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(AppTheme.colors.card)
            .padding(FaceRing),
    ) {
        ChildFace(name = "", childKey = childKey, size = FaceSize - FaceRing * 2)
    }
}

/**
 * The face is taken hold of the moment a finger is on it (no waiting for it to move first) and
 * followed until the finger lifts: [onScrub] gets where the replay now stands, worked out from
 * where it stood ([at]) when the drag began, so the face never jumps to the finger.
 */
private fun Modifier.dragFace(widthPx: Int, at: () -> Float, onHeld: (Boolean) -> Unit, onScrub: (Float) -> Unit): Modifier =
    pointerInput(widthPx) {
        awaitEachGesture {
            val down = awaitFirstDown()
            // The strip under the face has its own tap and drag: this touch is the face's alone.
            down.consume()
            val from = at().coerceIn(0f, 1f)
            var dragged = 0f
            onHeld(true)
            try {
                drag(down.id) { change ->
                    dragged += change.positionChange().x
                    change.consume()
                    onScrub(draggedProgress(from, dragged, widthPx.toFloat()))
                }
            } finally {
                onHeld(false)
            }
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

/** The room the face takes a finger in, and how it grows while it is held. */
private val ThumbTouch = 48.dp
private const val HELD_SCALE = 1.1f
private const val HELD_MS = 160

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
