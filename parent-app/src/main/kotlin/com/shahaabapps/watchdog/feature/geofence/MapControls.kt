package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.inkOn
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import java.time.LocalDate

/**
 * The controls floating over the top of the map: a Google-Maps-style back circle,
 * Live / Today, the guide and +; then Today's day and time pickers, or (live)
 * the placing banner and how fresh the location is.
 */
@Composable
internal fun MapTopControls(
    /** The row that picks whose map this is (nothing for one child). */
    whichChild: @Composable () -> Unit,
    showBack: Boolean,
    onBack: () -> Unit,
    historyMode: Boolean,
    onLive: () -> Unit,
    onHistory: () -> Unit,
    mode: DrawMode,
    selectedIcon: String,
    onAdd: () -> Unit,
    date: LocalDate,
    fromMinute: Int,
    toMinute: Int,
    onPickDate: () -> Unit,
    onPickFrom: () -> Unit,
    onPickTo: () -> Unit,
    placing: Boolean,
    near: Pair<Double, Double>?,
    onPickAddress: (AddressHit) -> Unit,
    onCancelPlacing: () -> Unit,
    locationAgeMs: Long?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .statusBarsPadding()
            .fillMaxWidth()
            .padding(top = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (showBack) {
                Surface(shape = CircleShape, color = AppTheme.colors.card, shadowElevation = 4.dp) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = str(R.string.p_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Box(Modifier.tourTarget("map.mode")) {
                ModeToggle(
                    historyMode = historyMode,
                    onLive = onLive,
                    onHistory = onHistory,
                )
            }
            Spacer(Modifier.weight(1f))
            ShowMeHowButton(if (historyMode) FeatureGuides.TODAY else FeatureGuides.MAP, onMap = true)
            Spacer(Modifier.width(Spacing.sm))
            // Round + button in both modes; tap to pick what to add.
            Box(Modifier.tourTarget("map.add")) {
                AddPlaceChip(
                    mode = mode,
                    onClick = onAdd,
                )
            }
        }

        Box(Modifier.padding(horizontal = Spacing.md)) { whichChild() }

        if (historyMode) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md).tourTarget("today.pickers"),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                SelectorPill(Icons.Filled.CalendarMonth, dateLabel(date), onPickDate, Modifier.weight(1f))
                SelectorPill(Icons.Filled.Schedule, minuteLabel(fromMinute), onPickFrom, Modifier.weight(1f))
                SelectorPill(Icons.Filled.Schedule, minuteLabel(toMinute), onPickTo, Modifier.weight(1f))
            }
        } else {
            if (placing) {
                PlacingBanner(
                    text = placingHint(area = mode != DrawMode.PIN, selectedIcon = selectedIcon),
                    showSearch = mode == DrawMode.PIN,
                    near = near,
                    onPick = onPickAddress,
                    onCancel = onCancelPlacing,
                )
            }
            if (locationAgeMs != null) {
                // An old fix is called out (amber) so it isn't mistaken for where they are now.
                Box(Modifier.tourTarget("map.fresh")) {
                    if (locationAgeMs > OUTDATED_FIX_MS) {
                        HintPill(
                            text = freshnessLabel(locationAgeMs),
                            color = AppTheme.colors.warn,
                        )
                    } else {
                        HintPill(text = freshnessLabel(locationAgeMs))
                    }
                }
            }
        }
    }
}

/** Live / Today, as a two-part pill. */
@Composable
private fun ModeToggle(historyMode: Boolean, onLive: () -> Unit, onHistory: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ModeSegment(str(R.string.p_live), !historyMode, onLive)
            ModeSegment(str(R.string.p_today), historyMode, onHistory)
        }
    }
}

@Composable
private fun ModeSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) AppTheme.colors.accentFill else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) AppTheme.colors.onAccent else AppTheme.colors.secondaryLabel,
        )
    }
}

@Composable
private fun AddPlaceChip(mode: DrawMode, onClick: () -> Unit) {
    // Round white button with a + (prototype "Add a place"); the category
    // sheet that opens on tap keeps the current pin/area choice.
    Surface(
        shape = TOOL_SHAPE,
        color = AppTheme.colors.card,
        shadowElevation = 4.dp,
        modifier = Modifier.size(48.dp).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.Add,
                contentDescription = if (mode == DrawMode.AREA) str(R.string.p_draw_area) else str(R.string.p_add_a_place),
                tint = AppTheme.colors.accent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun HintPill(text: String, color: Color = Color.Black.copy(alpha = 0.55f)) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color,
        modifier = Modifier.padding(horizontal = Spacing.lg),
    ) {
        Text(
            text = text,
            // The default pill is translucent black: white. The amber one is light in
            // dark mode, where white text on it was unreadable.
            color = if (color.alpha < 1f) Color.White else inkOn(color),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = 6.dp),
        )
    }
}

@Composable
private fun SelectorPill(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AppTheme.colors.card,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        // At a large font the icon goes and the text may wrap, so "12:00 AM" is never cut to "12:00".
        val large = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = if (large) 6.dp else 10.dp, vertical = 10.dp),
        ) {
            if (!large) {
                Icon(icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(16.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = if (large) 0.dp else 6.dp),
            )
        }
    }
}

/** From this font scale the Today pickers drop their icons to fit the times. */
private const val LARGE_FONT_SCALE = 1.3f

/**
 * A tool on the map: a white rounded square with a blue icon and, under it, its
 * name in a word ([label]), so the icon is never the only clue.
 */
@Composable
internal fun MapRoundButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, label: String? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = TOOL_SHAPE, color = AppTheme.colors.card, shadowElevation = 4.dp) {
            IconButton(onClick = onClick) {
                Icon(icon, contentDescription = contentDescription, tint = AppTheme.colors.accent)
            }
        }
        if (label != null) {
            Text(
                label,
                style = OkType.small.copy(fontSize = 12.sp, fontWeight = OkWeight.Title),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(AppTheme.colors.card.copy(alpha = 0.85f))
                    .padding(horizontal = 5.dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}

private val TOOL_SHAPE = RoundedCornerShape(15.dp)
