package com.shahaabapps.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.icons.Chevron
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing

/**
 * A grouped, inset-rounded list section in the iOS Settings style, with an
 * optional uppercase header and footer caption.
 */
@Composable
fun CupertinoListSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                text = header,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(
                    start = Spacing.listHorizontal,
                    end = Spacing.listHorizontal,
                    bottom = Spacing.sm,
                ),
            )
        }
        Column(
            modifier = Modifier
                .padding(horizontal = Spacing.listHorizontal)
                .clip(Shapes.card)
                .background(AppTheme.colors.card),
            content = { content() },
        )
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(
                    start = Spacing.listHorizontal,
                    end = Spacing.listHorizontal,
                    top = Spacing.sm,
                ),
            )
        }
    }
}

/**
 * A single row within a [CupertinoListSection]. Supports a leading icon, title,
 * optional subtitle/value, and a trailing slot (e.g. chevron or switch).
 */
@Composable
fun CupertinoListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
            modifier = modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = ROW_HEIGHT)
                .padding(horizontal = Spacing.md, vertical = 10.dp),
        ) {
            if (leadingIcon != null) {
                // The design's row icon: a line icon on a pale blue square.
                // It stands 7 dp in from the row's start, with 7 dp more before the gap, as the design's does.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(horizontal = ICON_MARGIN)
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(AppTheme.colors.selected),
                ) {
                    Icon(leadingIcon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    // Two lines: one cut "Apps from outside the Play Store" to
                    // "Apps from outside the Pl…" at the default font size.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.colors.secondaryLabel,
                    )
                }
            }
            trailing?.invoke()
        }
        if (showDivider) {
            HorizontalDivider(
                color = AppTheme.colors.separator,
                // The design's line: from under the words (past the icon's square) to the card's inner edge.
                modifier = Modifier.padding(start = Spacing.md + if (leadingIcon != null) LINE_START else 0.dp, end = Spacing.md),
            )
        }
    }
}

/** A row in a card is 66 dp or more, as the design's rows are. */
private val ROW_HEIGHT = 66.dp

/** Between a row's icon, its words and what ends it. */
private val ROW_GAP = 14.dp

/** On each side of a row's icon square. */
private val ICON_MARGIN = 7.dp

/** Where the line between two rows starts, from the row's own start: past the 44 dp icon and its gap. */
private val LINE_START = 60.dp

/** The chevron ending a row that opens something: 18 dp, in the second-text colour, turned round in right-to-left. */
@Composable
fun CupertinoDisclosure(modifier: Modifier = Modifier) {
    Icon(
        imageVector = OkIcons.Chevron,
        contentDescription = null,
        tint = AppTheme.colors.secondaryLabel,
        modifier = modifier.size(18.dp),
    )
}
