package com.shahaabapps.shield.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

// Below this the title would wrap into a narrow column, so the action moves under it.
private val MIN_TEXT_WIDTH = 168.dp
private val ACTION_GAP = 12.dp

/**
 * A Protection setup row. Unlike the shared list row the title wraps instead of
 * being cut ("USB debugging is on. Tur…"), and when the text would be squeezed
 * (narrow phone or large font) the action drops below the text.
 */
@Composable
fun SetupRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = Spacing.rowMinHeight)
            .padding(horizontal = Spacing.md, vertical = 10.dp),
    ) {
        if (leadingIcon != null) {
            Icon(imageVector = leadingIcon, contentDescription = null, tint = AppTheme.colors.accent)
        }
        TextThenAction(
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    if (subtitle != null) {
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
                    }
                }
            },
            action = trailing,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Text beside the action when there's room for it, otherwise the action under the text. */
@Composable
internal fun TextThenAction(
    text: @Composable () -> Unit,
    action: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    minTextWidth: Dp = MIN_TEXT_WIDTH,
) {
    Layout(
        content = {
            text()
            action?.invoke()
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val actionPlaceable = measurables.getOrNull(1)?.measure(loose)
        val gap = ACTION_GAP.roundToPx()
        val full = constraints.maxWidth
        val beside = if (actionPlaceable == null) full else full - actionPlaceable.width - gap
        val stacked = actionPlaceable != null && beside < minTextWidth.roundToPx()
        val textWidth = if (stacked) full else beside.coerceAtLeast(0)
        val textPlaceable = measurables[0].measure(Constraints(maxWidth = textWidth))
        val width = if (constraints.hasBoundedWidth) full else textPlaceable.width + (actionPlaceable?.width?.plus(gap) ?: 0)
        val height = when {
            actionPlaceable == null -> textPlaceable.height
            stacked -> textPlaceable.height + gap / 2 + actionPlaceable.height
            else -> maxOf(textPlaceable.height, actionPlaceable.height)
        }
        layout(width, height.coerceAtLeast(constraints.minHeight)) {
            if (actionPlaceable == null) {
                textPlaceable.place(0, 0)
            } else if (stacked) {
                textPlaceable.place(0, 0)
                actionPlaceable.place(0, textPlaceable.height + gap / 2)
            } else {
                // Centre the shorter of the two against the taller, like a list row.
                textPlaceable.place(0, (height - textPlaceable.height) / 2)
                actionPlaceable.place(width - actionPlaceable.width, (height - actionPlaceable.height) / 2)
            }
        }
    }
}
