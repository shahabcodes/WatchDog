package com.shahaabapps.watchdog.feature.geofence

import android.graphics.PointF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.AnimatedEmpty
import com.shahaabapps.watchdog.util.OpenFreeMapController
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraUpdateFactory
import java.time.LocalDate

/**
 * The controls floating over the top of the map: a Google-Maps-style back circle,
 * Live / Today, the guide and +; then Today's day and time pickers, or (live)
 * the placing banner and how fresh the location is.
 */
@Composable
internal fun MapTopControls(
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
                            contentDescription = "Back",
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
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ModeSegment("Live", !historyMode, onLive)
            ModeSegment("Today", historyMode, onHistory)
        }
    }
}

@Composable
private fun ModeSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) AppTheme.colors.accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) Color.White else AppTheme.colors.secondaryLabel,
        )
    }
}

@Composable
private fun AddPlaceChip(mode: DrawMode, onClick: () -> Unit) {
    // Round white button with a + (prototype "Add a place"); the category
    // sheet that opens on tap keeps the current pin/area choice.
    Surface(
        shape = CircleShape,
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        shadowElevation = 3.dp,
        modifier = Modifier.size(48.dp).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                Icons.Filled.Add,
                contentDescription = if (mode == DrawMode.AREA) "Draw area" else "Add a place",
                tint = MaterialTheme.colorScheme.onSurface,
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
            color = Color.White,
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
internal fun MapRoundButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Surface(shape = CircleShape, color = AppTheme.colors.card, shadowElevation = 4.dp) {
        IconButton(onClick = onClick) {
            Icon(icon, contentDescription = contentDescription, tint = AppTheme.colors.accent)
        }
    }
}

/**
 * No location yet: a card over the map, once [show] has held for a moment, so it
 * doesn't flash while the first fix is still loading.
 */
@Composable
internal fun WaitingForFixCard(show: Boolean, modifier: Modifier = Modifier) {
    var waitedForFix by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(1_500); waitedForFix = true }
    AnimatedVisibility(
        visible = waitedForFix && show,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(shape = RoundedCornerShape(22.dp), color = AppTheme.colors.card, shadowElevation = 6.dp) {
            AnimatedEmpty(
                anim = Anim.PAW_PIN,
                title = "Waiting for a location",
                body = "It appears once your child's phone is online with location on.",
                size = 110.dp,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
        }
    }
}

/** While outlining an area: how many points, Undo, Clear and Save. */
@Composable
internal fun AreaDraftBar(
    points: Int,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AppTheme.colors.card,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.padding(Spacing.sm),
        ) {
            Text(
                pointsLabel(points),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(start = Spacing.sm),
            )
            IconButton(onClick = onUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo last point")
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear all")
            }
            ExtendedFloatingActionButton(
                onClick = onSave,
                icon = { Icon(Icons.Filled.Check, contentDescription = null) },
                text = { Text("Save area") },
                expanded = points >= 3,
            )
        }
    }
}

/** Where [showAboveSheet] puts the point: this far down the map view. */
private const val ABOVE_SHEET_FRACTION = 0.25f
private const val ABOVE_SHEET_ANIMATION_MS = 500

/**
 * Moves the camera so [lat]/[lng] sits in the upper part of the screen, above a
 * half-height sheet, keeping the zoom.
 */
internal fun showAboveSheet(controller: OpenFreeMapController, lat: Double, lng: Double) {
    val map = controller.map ?: return
    val point = controller.toScreen(lat, lng) ?: return
    // The camera target projects to the middle of the map view, giving its size.
    val target0 = map.cameraPosition.target ?: return
    val mid = controller.toScreen(target0.latitude, target0.longitude) ?: return
    val height = mid.y * 2f
    if (height <= 0f) return
    // Shift the camera so the point lands a quarter of the way down, horizontally centered.
    val target = map.projection.fromScreenLocation(
        PointF(point.x, mid.y + (point.y - height * ABOVE_SHEET_FRACTION)),
    )
    map.animateCamera(
        CameraUpdateFactory.newLatLng(target),
        ABOVE_SHEET_ANIMATION_MS,
    )
}
