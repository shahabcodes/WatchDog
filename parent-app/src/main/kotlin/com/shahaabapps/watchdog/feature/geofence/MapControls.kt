package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R

/**
 * What the top of the map says: a quiet line over the headline (prototype "Move,
 * turn and zoom" / "Leo is home"). [headline] is read while drawing, so a replay
 * that moves it repaints the words alone. With [onPick] the whole title is a
 * button: in the replay "Emma, today" opens "Which day?".
 */
internal class MapTitle(val small: String, val onPick: (() -> Unit)? = null, val headline: () -> String)

/** Outlining an area: how many corners so far, and what Undo and Finish do. */
internal class AreaDraft(val points: Int, val onUndo: () -> Unit, val onFinish: () -> Unit)

/** Adding a place: what is being placed, and what the bar's search and x do. */
internal class PlacingBar(
    /** The outline so far, or null while dropping a pin. */
    val area: AreaDraft?,
    val near: Pair<Double, Double>?,
    val onPickAddress: (AddressHit) -> Unit,
    val onCancel: () -> Unit,
)

/**
 * The top of the map (prototype "Live" / "Replay the day"): the headline across
 * the page on a fade of the page colour ([night]: of the dark map), and under it
 * the [rail] of tools down the end edge with, beside it, [chips] (who else to
 * show) and the bar shown while a place is being added.
 */
@Composable
internal fun MapTopControls(
    title: MapTitle,
    /** The map is drawn dark: the fade and the words follow it, as in the prototype's "Dark map". */
    night: Boolean,
    /** Under the headline: the other children and, in the replay, the way back to Live. */
    chips: @Composable () -> Unit,
    /** Style, Places, Add and Fit, down the end edge. */
    rail: @Composable () -> Unit,
    showBack: Boolean,
    onBack: () -> Unit,
    /** The bar for the place being added; null when none is. */
    placing: PlacingBar?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        HeaderFade(night)
        Column(modifier = Modifier.statusBarsPadding().fillMaxWidth().padding(top = 12.dp)) {
            MapHeadline(title, night)
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.weight(1f).padding(start = 14.dp, top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (placing != null) {
                        PlacingBanner(area = placing.area, near = placing.near, onPick = placing.onPickAddress, onCancel = placing.onCancel)
                    }
                    Column(Modifier.padding(start = 4.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showBack) MapChip(str(R.string.p_back), onBack, icon = OkIcons.Back)
                        chips()
                    }
                }
                Box(Modifier.padding(start = Spacing.sm, end = 12.dp, top = 4.dp)) { rail() }
            }
        }
    }
}

/** The page colour fading out down the map, so the headline stays readable. */
@Composable
private fun HeaderFade(night: Boolean) {
    val base = if (night) FADE_DARK else Color.White
    Box(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(HEADER_FADE)
            .background(
                Brush.verticalGradient(
                    0f to base,
                    (if (night) FADE_SOLID_UNTIL_DARK else FADE_SOLID_UNTIL) to base,
                    FADE_THIN_AT to base.copy(alpha = if (night) FADE_THIN_DARK else FADE_THIN),
                    1f to base.copy(alpha = 0f),
                ),
            ),
    )
    // Behind the status bar itself the colour is whole.
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(base))
}

private val HEADER_FADE = 108.dp
private val FADE_DARK = Color(0xFF0E1730)
private const val FADE_SOLID_UNTIL = 0.55f
private const val FADE_SOLID_UNTIL_DARK = 0.5f
private const val FADE_THIN_AT = 0.74f
private const val FADE_THIN = 0.86f
private const val FADE_THIN_DARK = 0.8f

/** The headline's ink on the light fade and on the dark one (prototype `.hd8`). */
private val HEAD_INK = Color(0xFF14213D)
private val HEAD_SMALL = Color(0xFF4C5D7A)
private val HEAD_SMALL_NIGHT = Color(0xFFCFE0FD)

/** "Move, turn and zoom" over where the child is, or the child and day over what they were doing. */
@Composable
private fun MapHeadline(title: MapTitle, night: Boolean) {
    val small = if (night) HEAD_SMALL_NIGHT else HEAD_SMALL
    val pick = title.onPick
    // The child and the day are tapped to pick another day: the two lines are one target, at least 48 dp tall.
    val tap = if (pick == null) {
        Modifier
    } else {
        Modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = str(R.string.p_choose_a_date),
                role = Role.Button,
                onClick = pick,
            )
    }
    Column(Modifier.fillMaxWidth().then(tap).padding(horizontal = 22.dp).semantics(mergeDescendants = true) { heading() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.small,
                style = OkType.body.copy(fontSize = 15.5.sp, lineHeight = 20.sp),
                color = small,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            // The same small arrow as on the day's button under the map: this opens a list.
            if (pick != null) {
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = small,
                    modifier = Modifier.padding(start = 3.dp).size(18.dp),
                )
            }
        }
        Text(
            title.headline(),
            style = OkType.pageTitle.copy(fontSize = 25.sp, lineHeight = 26.sp),
            color = if (night) Color.White else HEAD_INK,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * A white chip on the map (prototype `.sib8.mp`): 44 dp tall, a child's face or
 * an icon, then a word. Under the headline it shows another child or goes back.
 */
@Composable
internal fun MapChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    faceKey: String? = null,
    icon: ImageVector? = null,
    onClickLabel: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .height(44.dp)
            .pressBounce(interaction)
            .softShadow(4.dp, CHIP_SHAPE)
            .clip(CHIP_SHAPE)
            .background(Color.White)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(start = if (faceKey != null) 5.dp else 12.dp, end = 14.dp),
    ) {
        if (faceKey != null) ChildFace(name = "", childKey = faceKey, size = 34.dp)
        if (icon != null) Icon(icon, contentDescription = null, tint = HEAD_INK, modifier = Modifier.size(20.dp))
        Text(text, style = OkType.label.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = HEAD_INK, maxLines = 1)
    }
}

private val CHIP_SHAPE = RoundedCornerShape(17.dp)

/** What the rail's buttons do. [fitDescription] says what Fit does here: fit the day, or find the child. */
internal class MapRailTools(
    val placesLabel: String,
    val fitDescription: String,
    val onStyle: () -> Unit,
    val onPlaces: () -> Unit,
    val onAdd: () -> Unit,
    val onFit: () -> Unit,
)

/**
 * The tools down the map's end edge (prototype: Style, Places, Add, Fit), each a
 * white square with its name under it.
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
        Box(if (historyMode) Modifier.tourTarget("today.fit") else Modifier) {
            MapRoundButton(OkIcons.FullScreen, tools.fitDescription, tools.onFit, label = str(R.string.p_fit))
        }
    }
}

/** The pin's red on the map's tools and beside the coordinates, as the prototype draws it. */
internal val PIN_RED = Color(0xFFE8513B)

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
    // The name under the square is part of the button.
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .pressBounce(interaction)
                .softShadow(6.dp, TOOL_SHAPE)
                .clip(TOOL_SHAPE)
                .background(AppTheme.colors.card),
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(27.dp))
        }
        if (label != null) {
            Text(
                label,
                style = OkType.label.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
                color = HEAD_INK,
                maxLines = 1,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = LABEL_PLATE))
                    .padding(horizontal = 7.dp, vertical = 1.dp)
                    .clearAndSetSemantics { },
            )
        }
    }
}

private val TOOL_SHAPE = RoundedCornerShape(18.dp)

/** The plate behind a tool's name, a little see-through. */
private const val LABEL_PLATE = 0.9f
