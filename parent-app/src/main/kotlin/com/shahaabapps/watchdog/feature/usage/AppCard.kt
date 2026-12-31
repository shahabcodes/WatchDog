package com.shahaabapps.watchdog.feature.usage

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkSmallButton
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.Hue

/**
 * One app in the list: icon, name, what its rule is doing and today's use, a bar
 * against its daily limit, and a switch that opens or blocks it. A new app
 * awaiting review has "Look" in place of the switch.
 */
@Composable
internal fun AppCard(
    row: AppRow,
    /** Its place in the list's shared card. */
    first: Boolean,
    last: Boolean,
    /** An approved ask lets it through until then (0 = none). */
    allowedUntilMillis: Long,
    showInstalled: Boolean,
    switchReady: Boolean,
    onClick: () -> Unit,
    onSetOpen: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = row.app.label.ifBlank { row.app.packageName }
    val shape = RoundedCornerShape(
        topStart = if (first) LIST_CORNER else 0.dp,
        topEnd = if (first) LIST_CORNER else 0.dp,
        bottomStart = if (last) LIST_CORNER else 0.dp,
        bottomEnd = if (last) LIST_CORNER else 0.dp,
    )
    Column(modifier.fillMaxWidth().clip(shape).background(AppTheme.colors.card).clickable(onClick = onClick)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                // The shared card has 6 of its own above its first row and under its last.
                .padding(top = if (first) CARD_EDGE else 0.dp, bottom = if (last) CARD_EDGE else 0.dp)
                .heightIn(min = 66.dp)
                .padding(horizontal = Spacing.md, vertical = 10.dp),
        ) {
            RowIcon(row, shut = allowedUntilMillis == 0L && (row.blocked || row.timeIsUp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = appRowLine(row, allowedUntilMillis, showInstalled).ifEmpty { "–" },
                    style = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = 2.dp),
                )
                val limit = row.rule?.dailyLimitMinutes.takeIf { !row.blocked && row.usageKnown }
                if (limit != null && limit > 0) LimitBar(row.minutes.toFloat() / limit)
            }
            if (row.supervised) {
                Icon(
                    OkIcons.Eye,
                    contentDescription = str(R.string.p_with_screenshots),
                    tint = Hue.GREEN.ink(AppTheme.colors.dark),
                    modifier = Modifier.padding(start = Spacing.sm).size(22.dp),
                )
            }
            when {
                row.reviewing -> OkSmallButton(str(R.string.p_look), onClick, Modifier.padding(start = Spacing.sm))
                switchReady -> CupertinoSwitch(
                    checked = !row.blocked,
                    onCheckedChange = onSetOpen,
                    modifier = Modifier.padding(start = Spacing.sm).semantics { contentDescription = str(R.string.pa_x_open, name) },
                )
            }
        }
        // A hairline to the next row, starting under the name.
        if (!last) {
            Box(
                Modifier
                    .padding(start = Spacing.md + 60.dp, end = Spacing.md)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(AppTheme.colors.separator),
            )
        }
    }
}

/** The corners of the list's shared card. */
private val LIST_CORNER = 26.dp
private val CARD_EDGE = 6.dp

/** The app's icon. One that can't be opened now (closed, or its time is up) has lost its colour. */
@Composable
private fun RowIcon(row: AppRow, shut: Boolean) {
    val ground = when {
        !shut -> Color.Transparent
        AppTheme.colors.dark -> SHUT_GROUND_DARK
        else -> SHUT_GROUND
    }
    Box(Modifier.padding(end = 14.dp).clip(RoundedCornerShape(14.dp)).background(ground)) {
        AppIcon(
            base64 = row.app.icon,
            label = row.app.label,
            size = 46.dp,
            modifier = Modifier.shutIcon(shut).clip(RoundedCornerShape(14.dp)),
        )
    }
}

/** Behind the faint icon of an app that is closed or has used up its time. */
private val SHUT_GROUND = Color(0xFFC2CBDA)
private val SHUT_GROUND_DARK = Color(0xFF41527E)

private val BAR_TRACK = Color(0xFFE7ECF4)
private val BAR_TRACK_DARK = Color(0xFF27365F)
private const val BAR_MS = 400

/** How much of the daily limit is used, up to all of it. It grows to a new length; at once with animations off. */
@Composable
private fun LimitBar(fraction: Float) {
    val part by animateFloatAsState(
        fraction.coerceIn(0f, 1f),
        if (rememberReducedMotion()) snap() else tween(BAR_MS),
        label = "limit",
    )
    Box(
        modifier = Modifier
            .padding(top = 7.dp)
            .widthIn(max = 170.dp)
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (AppTheme.colors.dark) BAR_TRACK_DARK else BAR_TRACK),
    ) {
        if (part > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(part)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(AppTheme.colors.accent),
            )
        }
    }
}

/** Top of the list while any app is watched: opens all its screenshots. */
@Composable
internal fun WatchedCard(apps: Int, shotsToday: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    CupertinoCard(onClick = onClick, modifier = modifier) {
        CupertinoListRow(
            title = str(R.string.p_apps_with_screenshots),
            subtitle = watchedSubtitle(apps, shotsToday),
            leadingIcon = Icons.Filled.Visibility,
            showDivider = false,
            trailing = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            },
        )
    }
}
