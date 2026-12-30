package com.shahaabapps.core.ui.tour

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme

/** Places the bubble below the target (or above, whichever has room), clamped to the screen, with its arrow. */
@Composable
internal fun TourBubbleLayout(hole: Rect, content: @Composable () -> Unit) {
    val insets = WindowInsets.safeDrawing
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val margin = 16.dp.roundToPx()
        val room = BubbleRoom(
            width = w,
            top = insets.getTop(this) + margin,
            bottom = h - insets.getBottom(this) - margin,
            margin = margin,
            gap = 6.dp.roundToPx(),
            arrowInset = 22.dp.roundToPx(),
        )
        val bubble = measurables[0].measure(
            Constraints(maxWidth = (w - 2 * margin).coerceAtMost(360.dp.roundToPx()).coerceAtLeast(0)),
        )
        val arrow = measurables[1].measure(Constraints())
        val placement = placeBubble(hole, room, IntSize(bubble.width, bubble.height), IntSize(arrow.width, arrow.height))
        layout(w, h) {
            bubble.place(placement.x, placement.y)
            if (placement.showArrow) {
                arrow.placeWithLayer(placement.arrowX, placement.arrowY) { rotationZ = if (placement.below) 180f else 0f }
            }
        }
    }
}

/** A small triangle pointing down (rotated to point up when the bubble sits below). */
@Composable
internal fun BubbleArrow() {
    val color = AppTheme.colors.card
    Canvas(modifier = Modifier.size(width = 20.dp, height = 10.dp)) {
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width / 2, size.height)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
internal fun TourBubble(tour: TourController, step: TourStep) {
    val last = tour.index == tour.steps.lastIndex
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AppTheme.colors.card,
        shadowElevation = 8.dp,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp)) {
            Row {
                Text(
                    step.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${tour.index + 1}/${tour.steps.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(start = 8.dp, top = 2.dp),
                )
            }
            Text(
                step.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                if (!last) BubbleTextButton(str(R.string.ui_skip_tour), AppTheme.colors.secondaryLabel) { tour.skip() }
                Spacer(Modifier.weight(1f))
                if (tour.index > 0) BubbleTextButton(str(R.string.ui_back), AppTheme.colors.accent) { tour.back() }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AppTheme.colors.primary)
                        .clickable { tour.next() }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        if (last) str(R.string.ui_done) else str(R.string.ui_next),
                        color = AppTheme.colors.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            val link = tour.finalLink
            if (last && link != null) {
                BubbleTextButton(link, AppTheme.colors.accent, Modifier.padding(top = 2.dp)) { tour.end(TourExit.FinalLink) }
            }
        }
    }
}

@Composable
private fun BubbleTextButton(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    )
}
