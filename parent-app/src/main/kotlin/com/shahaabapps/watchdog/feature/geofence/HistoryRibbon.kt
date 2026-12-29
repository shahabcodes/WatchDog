package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.feature.travel.TravelStopItem

/** The colours the day strip is drawn with. */
private class RibbonInk(val track: Color, val way: Color, val stay: Color, val ink: Color, val edge: Color)

/**
 * The day as one strip (prototype "Replay the day"): a block for every stay, a
 * thin line for the way between two stays, and a handle at the playback moment.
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
) {
    val spans = remember(stops, startMs, rangeMs) { stopSpans(stops, startMs, rangeMs) }
    val scrub by rememberUpdatedState(onScrub)
    val ink = RibbonInk(
        track = AppTheme.colors.card,
        way = AppTheme.colors.separator,
        stay = accent,
        ink = MaterialTheme.colorScheme.onSurface,
        edge = AppTheme.colors.card,
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(
            modifier = modifier
                .fillMaxWidth()
                .height(64.dp)
                .then(if (enabled) Modifier.scrubFraction { scrub(it) } else Modifier),
        ) {
            drawTrack(spans, ink)
            if (enabled) drawHandle(progress().coerceIn(0f, 1f), ink)
        }
    }
}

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
            color = if (span.saved) ink.stay else ink.stay.copy(alpha = UNSAVED_ALPHA),
            topLeft = Offset(left, top + inset),
            size = Size(width, height - inset * 2f),
            cornerRadius = CornerRadius(StayRadius.toPx()),
        )
    }
}

/** The handle: a round knob above the strip and a stem down through it. */
private fun DrawScope.drawHandle(at: Float, ink: RibbonInk) {
    val knob = KnobRadius.toPx()
    val ring = KnobRing.toPx()
    val x = (at * size.width).coerceIn(knob + ring, size.width - knob - ring)
    drawLine(ink.ink, start = Offset(x, knob), end = Offset(x, size.height), strokeWidth = ring, cap = StrokeCap.Round)
    drawCircle(ink.edge, radius = knob + ring, center = Offset(x, knob + ring))
    drawCircle(ink.stay, radius = knob, center = Offset(x, knob + ring))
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
private val HandleRoom = 18.dp
private val TrackRadius = 14.dp
private val WayWidth = 4.dp
private val StayInset = 6.dp
private val StayRadius = 5.dp
private val KnobRadius = 9.dp
private val KnobRing = 3.dp

/** A stay somewhere that isn't a saved place is drawn fainter. */
private const val UNSAVED_ALPHA = 0.45f
