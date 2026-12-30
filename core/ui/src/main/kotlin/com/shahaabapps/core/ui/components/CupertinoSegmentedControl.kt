package com.shahaabapps.core.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Palette

/**
 * A switch between two or three views: a soft track with a raised thumb that
 * slides under the chosen name. The chosen name is in the page's ink, the others quieter.
 */
@Composable
fun CupertinoSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
) {
    val count = options.size.coerceAtLeast(1)
    val dark = AppTheme.colors.dark
    val track = RoundedCornerShape(18.dp)
    val thumb = RoundedCornerShape(14.dp)
    val still = rememberReducedMotion()

    Box(
        modifier = modifier
            .height(height)
            .clip(track)
            .background(if (dark) AppTheme.colors.soft else Palette.SegmentTrackLight),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val segWidth = maxWidth / count
            val thumbOffset by animateDpAsState(
                targetValue = segWidth * selectedIndex,
                animationSpec = if (still) snap() else tween(THUMB_MS, easing = THUMB_EASING),
                label = "segThumb",
            )

            // Sliding thumb
            Surface(
                shape = thumb,
                // White on the pale track in light; a blue lighter than the track in dark
                // (the card colour is darker than the track there, so it would read backwards).
                color = if (dark) Palette.SegmentThumbDark else AppTheme.colors.card,
                tonalElevation = 0.dp,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                    .width(segWidth)
                    .fillMaxHeight(),
            ) {}

            Row(modifier = Modifier.fillMaxSize().selectableGroup()) {
                options.forEachIndexed { i, label ->
                    val selected = i == selectedIndex
                    Box(
                        modifier = Modifier
                            .width(segWidth)
                            .fillMaxHeight()
                            .clip(thumb)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(i) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            textAlign = TextAlign.Center,
                            style = OkType.small.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = if (selected) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
                        )
                    }
                }
            }
        }
    }
}

/** The thumb slides to the chosen name in 260 ms and lands a little past it, as the design's does. */
private const val THUMB_MS = 260
private val THUMB_EASING = CubicBezierEasing(0.3f, 1.2f, 0.4f, 1f)
