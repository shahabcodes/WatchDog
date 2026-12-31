package com.shahaabapps.watchdog.feature.childphoto

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import kotlin.math.max

/**
 * How close the photo is, as a chunky bar that fills from the start side. A tap or a sideways drag sets
 * it; up and down still scrolls the page. [zoom] runs from 1 (the whole picture) to [MAX_ZOOM].
 */
@Composable
internal fun ZoomBar(zoom: Float, name: String, onZoom: (Float) -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dark = AppTheme.colors.dark
    val set by rememberUpdatedState(onZoom)
    val fill = if (dark) FILL_DARK else FILL
    val mark = if (dark) MARK_DARK else MARK
    Box(
        modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .clip(RoundedCornerShape(BAR_RADIUS))
            .background(if (dark) AppTheme.colors.soft else TRACK)
            .semantics {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(zoom, 1f..MAX_ZOOM)
                setProgress { to ->
                    set(to.coerceIn(1f, MAX_ZOOM))
                    true
                }
            }
            .pointerInput(rtl) { detectTapGestures { set(zoomAt(it.x, size.width, rtl)) } }
            .pointerInput(rtl) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    set(zoomAt(change.position.x, size.width, rtl))
                }
            }
            .drawBehind {
                val part = size.width / PARTS
                for (i in 1 until PARTS) {
                    drawRect(mark, topLeft = Offset(part * i, 0f), size = Size(MARK_WIDTH.toPx(), size.height))
                }
                drawFill((zoom - 1f) / (MAX_ZOOM - 1f), rtl, fill)
            },
    )
}

/** The zoom at [x] on a bar [width] wide, counted from the start side. */
internal fun zoomAt(x: Float, width: Int, rtl: Boolean): Float {
    if (width <= 0) return 1f
    val along = ((if (rtl) width - x else x) / width).coerceIn(0f, 1f)
    return 1f + along * (MAX_ZOOM - 1f)
}

/** The filled [part] of the bar with a white grip at its end, never thinner than the grip needs. */
private fun DrawScope.drawFill(part: Float, rtl: Boolean, colours: List<Color>) {
    val width = max(MIN_FILL.toPx(), size.width * part)
    val x = if (rtl) size.width - width else 0f
    drawRoundRect(
        brush = Brush.horizontalGradient(if (rtl) colours.reversed() else colours, startX = x, endX = x + width),
        topLeft = Offset(x, 0f),
        size = Size(width, size.height),
        cornerRadius = CornerRadius(BAR_RADIUS.toPx()),
    )
    val grip = Size(GRIP_WIDTH.toPx(), GRIP_HEIGHT.toPx())
    val gripX = if (rtl) x + GRIP_INSET.toPx() else x + width - GRIP_INSET.toPx() - grip.width
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(gripX, (size.height - grip.height) / 2),
        size = grip,
        cornerRadius = CornerRadius(grip.width / 2),
    )
}

/** Where a photo will go: a face and shoulders in dashes behind the round frame, with "Your photo" on it. */
@Composable
internal fun EmptyPhotoFrame(modifier: Modifier = Modifier) {
    BoxWithConstraints(contentAlignment = Alignment.TopCenter, modifier = modifier.fillMaxSize().drawBehind { drawEmptyFrame() }) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.offset(y = maxHeight * (HEAD_Y - HEAD_HEIGHT / 2)).size(maxWidth * HEAD_WIDTH, maxHeight * HEAD_HEIGHT),
        ) {
            Text(
                str(R.string.qu_your_photo),
                style = OkType.label,
                fontWeight = OkWeight.Title,
                color = FRAME_INK,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(76.dp),
            )
        }
    }
}

private fun DrawScope.drawEmptyFrame() {
    fun oval(x: Float, y: Float, w: Float, h: Float) =
        Rect(Offset((x - w / 2) * size.width, (y - h / 2) * size.height), Size(w * size.width, h * size.height))
    val centre = Offset(size.width / 2, size.height * FRAME_Y)
    val radius = size.width * FRAME_RADIUS
    val head = oval(MIDDLE, HEAD_Y, HEAD_WIDTH, HEAD_HEIGHT)
    val body = oval(MIDDLE, BODY_Y, BODY_WIDTH, BODY_HEIGHT)
    val dashes = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx())))
    drawOval(BODY_DIM, body.topLeft, body.size)
    drawOval(FRAME_LINE, body.topLeft, body.size, style = dashes)
    val frame = Path().apply { addOval(Rect(centre, radius)) }
    clipPath(frame) {
        drawRect(FRAME_GROUND)
        listOf(body, head).forEach { drawOval(FRAME_LINE, it.topLeft, it.size, style = dashes) }
        listOf(body, head).forEach { drawOval(Color.White, it.topLeft, it.size) }
        drawOval(FRAME_LINE, head.topLeft, head.size, style = dashes)
    }
    drawCircle(Color.White, radius, centre, style = Stroke(3.dp.toPx()))
}

/** "Locked with the family key before it leaves this phone.", on a pale card with a lock. */
@Composable
internal fun LockedNote() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(OkIcons.Lock, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
        Text(
            str(R.string.pf_locked_with_the_family_key),
            style = OkType.small,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

private val BAR_HEIGHT = 48.dp
private val BAR_RADIUS = 18.dp
private val MIN_FILL = 30.dp
private val GRIP_WIDTH = 7.dp
private val GRIP_HEIGHT = 30.dp
private val GRIP_INSET = 9.dp
private val MARK_WIDTH = 2.dp

/** The bar is ruled into this many parts. */
private const val PARTS = 8
private val TRACK = Color(0xFFE3EAF5)
private val FILL = listOf(Color(0xFF8FC0FF), Color(0xFF4F95FF))
private val FILL_DARK = listOf(Color(0xFF2B57AE), Color(0xFF3F7DF4))
private val MARK = Color(0x1A14213D)
private val MARK_DARK = Color(0x1AFFFFFF)

/** The empty frame, as shares of its side: the round frame, the head and the shoulders. */
private const val MIDDLE = 0.5f
private const val FRAME_Y = 0.43f
private const val FRAME_RADIUS = 0.345f
private const val HEAD_Y = 0.4f
private const val HEAD_WIDTH = 0.38f
private const val HEAD_HEIGHT = 0.46f
private const val BODY_Y = 1.04f
private const val BODY_WIDTH = 0.68f
private const val BODY_HEIGHT = 0.76f
private val DASH = 5.dp
private val FRAME_GROUND = Color(0xFFDCEBFF)
private val FRAME_LINE = Color(0xFF6D93D6)
private val FRAME_INK = Color(0xFF1B5BE0)
private val BODY_DIM = Color(0x26FFFFFF)
