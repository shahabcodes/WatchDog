package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.inkOn
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import java.time.LocalDate

/** What the top of the map says: a quiet line over the headline (prototype "Move, turn and zoom" / "Leo is home"). */
internal class MapTitle(val small: String, val headline: String)

/** Outlining an area: how many corners so far, and what Undo and Finish do. */
internal class AreaDraft(val points: Int, val onUndo: () -> Unit, val onFinish: () -> Unit)

/**
 * The top of the map (prototype "Live" / "Replay the day"): on a fade of the page
 * colour, the headline with Live / Today and the guide under it, whose map this
 * is, then Today's day and time pickers or (live) the placing bar and how fresh
 * the location is. The [rail] of tools runs down the end edge beside it.
 */
@Composable
internal fun MapTopControls(
    title: MapTitle,
    /** The row that picks whose map this is (nothing for one child). */
    whichChild: @Composable () -> Unit,
    /** Style, Places, Add and Fit, down the end edge. */
    rail: @Composable () -> Unit,
    showBack: Boolean,
    onBack: () -> Unit,
    historyMode: Boolean,
    onLive: () -> Unit,
    onHistory: () -> Unit,
    mode: DrawMode,
    area: AreaDraft,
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
    Box(modifier = modifier.fillMaxWidth()) {
        HeaderFade()
        Row(modifier = Modifier.statusBarsPadding().fillMaxWidth().padding(top = 12.dp)) {
            Column(
                modifier = Modifier.weight(1f).padding(start = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                MapHeadline(title)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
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
                        ModeToggle(historyMode = historyMode, onLive = onLive, onHistory = onHistory)
                    }
                    Spacer(Modifier.weight(1f))
                    ShowMeHowButton(if (historyMode) FeatureGuides.TODAY else FeatureGuides.MAP, onMap = true)
                }
                whichChild()
                if (historyMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth().tourTarget("today.pickers"),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        SelectorPill(dateLabel(date), onPickDate, Modifier.weight(1f))
                        SelectorPill(minuteLabel(fromMinute), onPickFrom, Modifier.weight(1f))
                        SelectorPill(minuteLabel(toMinute), onPickTo, Modifier.weight(1f))
                    }
                } else {
                    if (placing) {
                        PlacingBanner(
                            area = area.takeIf { mode != DrawMode.PIN },
                            near = near,
                            onPick = onPickAddress,
                            onCancel = onCancelPlacing,
                        )
                    }
                    if (locationAgeMs != null) {
                        // An old fix is called out (amber) so it isn't mistaken for where they are now.
                        Box(Modifier.tourTarget("map.fresh")) {
                            if (locationAgeMs > OUTDATED_FIX_MS) {
                                HintPill(text = freshnessLabel(locationAgeMs), color = AppTheme.colors.warn)
                            } else {
                                HintPill(text = freshnessLabel(locationAgeMs))
                            }
                        }
                    }
                }
            }
            Box(Modifier.padding(start = Spacing.sm, end = 12.dp)) { rail() }
        }
    }
}

/** The page colour fading out down the map, so the headline and the clock stay readable. */
@Composable
private fun HeaderFade() {
    val base = if (AppTheme.colors.dark) FADE_DARK else Color.White
    Box(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(HEADER_FADE)
            .background(
                Brush.verticalGradient(
                    0f to base,
                    FADE_SOLID_UNTIL to base,
                    FADE_THIN_AT to base.copy(alpha = FADE_THIN),
                    1f to base.copy(alpha = 0f),
                ),
            ),
    )
    // Behind the status bar itself the colour is whole.
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(base))
}

private val HEADER_FADE = 132.dp
private val FADE_DARK = Color(0xFF0E1730)
private const val FADE_SOLID_UNTIL = 0.55f
private const val FADE_THIN_AT = 0.74f
private const val FADE_THIN = 0.86f

/** "Move, turn and zoom" over whose map it is, or the child and day over the day in a line. */
@Composable
private fun MapHeadline(title: MapTitle) {
    Column(Modifier.padding(start = 6.dp).semantics(mergeDescendants = true) { heading() }) {
        Text(
            title.small,
            style = OkType.body.copy(fontSize = 15.5.sp, lineHeight = 20.sp),
            color = AppTheme.colors.secondaryLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            title.headline,
            style = OkType.pageTitle.copy(fontSize = 25.sp, lineHeight = 27.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** What the rail's buttons do. [fitDescription] says what Fit does here: fit the day, or find the child. */
internal class MapRailTools(
    val placesLabel: String,
    val fitDescription: String,
    val onStyle: () -> Unit,
    val onPlaces: () -> Unit,
    val onAdd: () -> Unit,
    val onFit: () -> Unit,
    val onRecenter: () -> Unit,
)

/**
 * The tools down the map's end edge (prototype: Style, Places, Add, Fit), each a
 * white square with its name under it. Today also keeps "Find", which goes back
 * to the child.
 */
@Composable
internal fun MapRail(historyMode: Boolean, tools: MapRailTools, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(62.dp),
    ) {
        MapRoundButton(OkIcons.Globe, str(R.string.map_style_change), tools.onStyle, label = str(R.string.map_style))
        Box(Modifier.tourTarget("map.places")) {
            MapRoundButton(OkIcons.Pin, tools.placesLabel, tools.onPlaces, label = str(R.string.p_places), tint = PIN_RED)
        }
        Box(Modifier.tourTarget("map.add")) {
            MapRoundButton(OkIcons.Plus, str(R.string.p_add_a_place), tools.onAdd, label = str(R.string.px_add))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = if (historyMode) Modifier.tourTarget("today.fit") else Modifier,
        ) {
            MapRoundButton(OkIcons.FullScreen, tools.fitDescription, tools.onFit, label = str(R.string.p_fit))
            if (historyMode) {
                MapRoundButton(Icons.Filled.MyLocation, str(R.string.p_recenter), tools.onRecenter, label = str(R.string.p_find))
            }
        }
    }
}

/** The pin's red on the map's tools and beside the coordinates, as the prototype draws it. */
internal val PIN_RED = Color(0xFFE8513B)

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
private fun HintPill(text: String, color: Color = Color.Black.copy(alpha = 0.55f)) {
    Surface(shape = RoundedCornerShape(50), color = color) {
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

/** One of Today's pickers (the day, from, to): a small white button; the words may wrap, never cut. */
@Composable
private fun SelectorPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .softShadow(4.dp, PILL_SHAPE)
            .clip(PILL_SHAPE)
            .background(AppTheme.colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Text(
            text,
            style = OkType.label.copy(fontSize = 14.sp, lineHeight = 17.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

private val PILL_SHAPE = RoundedCornerShape(16.dp)

/**
 * A tool on the map: a white rounded square with its icon and, under it, its
 * name in a word ([label]), so the icon is never the only clue.
 */
@Composable
internal fun MapRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    label: String? = null,
    tint: Color = AppTheme.colors.accent,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .pressBounce(interaction)
                .softShadow(6.dp, TOOL_SHAPE)
                .clip(TOOL_SHAPE)
                .background(AppTheme.colors.card)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(27.dp))
        }
        if (label != null) {
            Text(
                label,
                style = OkType.label.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppTheme.colors.card.copy(alpha = LABEL_PLATE))
                    .padding(horizontal = 7.dp, vertical = 1.dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}

private val TOOL_SHAPE = RoundedCornerShape(18.dp)

/** The plate behind a tool's name, a little see-through. */
private const val LABEL_PLATE = 0.9f
