package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R

/** One row: what it's called, what is set in a word or two, and what a tap does. */
private class TileSpec(
    val title: String,
    val value: String,
    val help: RuleHelp,
    /** The fold-out a tap opens under the row; null for one that switches in one tap. */
    val fold: RuleBoxKind? = null,
    /** On / off for a row that switches in one tap; null for one that folds open. */
    val checked: Boolean? = null,
    /** The walk-through's name for it. */
    val tourId: String? = null,
    val onClick: () -> Unit,
)

/** The fold-outs that open among these rows. */
private val FOLDS = setOf(RuleBoxKind.TIMES, RuleBoxKind.PICTURES)

/** How faded a row that can't be used is. Less so on dark, where faded text is harder to read. */
private const val DISABLED_ALPHA = 0.58f
private const val DISABLED_ALPHA_DARK = 0.62f

private val TILE_SHAPE = RoundedCornerShape(18.dp)

/** Every row is this tall when shut, so the page keeps to one screen. */
private val ROW_HEIGHT = 48.dp

/**
 * The switch at the end of a row that switches, drawn smaller: at full size it
 * would wrap the title or make the row taller, and the page must keep to one screen.
 */
private const val SWITCH_SCALE = 0.6f

/** The room the small switch is given: as tall as the line of words it sits on, so the row stays as it was. */
private val SWITCH_WIDTH = 32.dp
private val SWITCH_HEIGHT = 16.dp

/**
 * The rest of the rule, under the daily limit, as short rows two abreast: Times and
 * Check pictures are shut, saying what is set, and fold open in place under their
 * row (one at a time); No floating player and Private browsing switch in one tap;
 * Remove rule asks first. While the app is closed the first four are dimmed:
 * they're kept, but nothing applies to an app that can't be opened.
 */
@Composable
internal fun RuleTiles(
    draft: RuleDraft,
    /** There is a saved rule to remove. */
    hasRule: Boolean,
    /** What is open on the page now, if anything. */
    open: RuleBoxKind?,
    onOpen: (RuleBoxKind) -> Unit,
    onChange: (RuleDraft) -> Unit,
    onHelp: (RuleHelp) -> Unit,
    /** Draws the open fold-out, in place. */
    fold: @Composable (RuleBoxKind) -> Unit,
) {
    val usable = draft.access != Access.BLOCKED
    val shown = open?.takeIf { usable && it in FOLDS }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        TilePair(foldTiles(draft, onOpen), usable, shown, onHelp)
        shown?.let { fold(it) }
        TilePair(switchTiles(draft, onChange), usable, null, onHelp)
        RemoveTile(hasRule = hasRule, onClick = { onOpen(RuleBoxKind.REMOVE) }, onHelp = { onHelp(RuleHelp.REMOVE) })
    }
}

/** The rows that fold open. */
private fun foldTiles(draft: RuleDraft, onOpen: (RuleBoxKind) -> Unit) = listOf(
    TileSpec(
        title = str(R.string.p_times),
        value = timesTileValue(draft.windows, draft.scheduleBlocks),
        help = RuleHelp.TIMES,
        fold = RuleBoxKind.TIMES,
        tourId = "rule.hours",
        onClick = { onOpen(RuleBoxKind.TIMES) },
    ),
    TileSpec(
        title = str(R.string.p_check_pictures),
        value = picturesTileValue(draft.checkPictures, draft.pictureHold),
        help = RuleHelp.PICTURES,
        fold = RuleBoxKind.PICTURES,
        onClick = { onOpen(RuleBoxKind.PICTURES) },
    ),
)

/** The rows that switch in one tap. */
private fun switchTiles(draft: RuleDraft, onChange: (RuleDraft) -> Unit) = listOf(
    TileSpec(
        title = str(R.string.p_no_floating_player),
        value = if (draft.noFloating) str(R.string.p_on) else str(R.string.p_off),
        help = RuleHelp.FLOATING,
        checked = draft.noFloating,
        onClick = { onChange(draft.copy(noFloating = !draft.noFloating)) },
    ),
    TileSpec(
        // "On" would read as private browsing being on: say what the child can do.
        title = str(R.string.p_private_browsing),
        value = if (draft.closeWhenHidden) str(R.string.p_not_allowed) else str(R.string.p_allowed),
        help = RuleHelp.PRIVATE,
        checked = draft.closeWhenHidden,
        onClick = { onChange(draft.copy(closeWhenHidden = !draft.closeWhenHidden)) },
    ),
)

@Composable
private fun TilePair(tiles: List<TileSpec>, enabled: Boolean, open: RuleBoxKind?, onHelp: (RuleHelp) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.height(IntrinsicSize.Min)) {
        tiles.forEach { tile ->
            RuleTile(
                tile = tile,
                enabled = enabled,
                open = tile.fold != null && tile.fold == open,
                onHelp = { onHelp(tile.help) },
                modifier = Modifier.weight(1f).fillMaxHeight().then(tile.tourId?.let { Modifier.tourTarget(it) } ?: Modifier),
            )
        }
    }
}

@Composable
private fun tileAlpha(enabled: Boolean): Float = when {
    enabled -> 1f
    AppTheme.colors.dark -> DISABLED_ALPHA_DARK
    else -> DISABLED_ALPHA
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RuleTile(tile: TileSpec, enabled: Boolean, open: Boolean, onHelp: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = TILE_SHAPE,
        color = AppTheme.colors.soft,
        modifier = modifier
            .alpha(tileAlpha(enabled))
            .clip(TILE_SHAPE)
            .combinedClickable(
                enabled = enabled,
                role = if (tile.checked != null) Role.Switch else Role.Button,
                onLongClickLabel = str(R.string.p_what_is_this),
                onLongClick = onHelp,
                onClick = tile.onClick,
            )
            .semantics {
                tile.checked?.let {
                    toggleableState = ToggleableState(it)
                    stateDescription = if (it) str(R.string.p_on) else str(R.string.p_off)
                }
                // Read out as shut or open, for a row that folds.
                if (tile.fold != null && enabled) {
                    val flip = {
                        tile.onClick()
                        true
                    }
                    if (open) collapse(action = flip) else expand(action = flip)
                }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            TileWords(tile, Modifier.weight(1f))
            if (tile.fold != null) {
                Icon(
                    if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** The row's name over what is set; a row that switches ends in a small switch. */
@Composable
private fun TileWords(tile: TileSpec, modifier: Modifier = Modifier) {
    val on = tile.checked == true
    Column(modifier) {
        Text(
            tile.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            // A row that folds keeps to one line, so its arrow never pushes the page longer.
            maxLines = if (tile.fold != null) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tile.value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                color = if (on) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (tile.checked != null) TileSwitch(on)
        }
    }
}

/**
 * The app's switch, small. It only shows the state: the whole row is the switch
 * (a tap anywhere flips it, and it is read out once), so this takes no taps of its own.
 */
@Composable
private fun TileSwitch(on: Boolean) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(start = 6.dp).requiredSize(SWITCH_WIDTH, SWITCH_HEIGHT)) {
        // Measured at its own size, then drawn smaller around its middle, so it may sit in less room than it asks for.
        CupertinoSwitch(
            checked = on,
            onCheckedChange = null,
            modifier = Modifier.wrapContentSize(unbounded = true).scale(SWITCH_SCALE),
        )
    }
}

/** Remove rule, alone on the last row: it asks first. Dimmed while there is no rule to remove. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RemoveTile(hasRule: Boolean, onClick: () -> Unit, onHelp: () -> Unit) {
    Surface(
        shape = TILE_SHAPE,
        color = AppTheme.colors.soft,
        modifier = Modifier
            .alpha(tileAlpha(hasRule))
            .clip(TILE_SHAPE)
            .combinedClickable(
                enabled = hasRule,
                role = Role.Button,
                onLongClickLabel = str(R.string.p_what_is_this),
                onLongClick = onHelp,
                onClick = onClick,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null, tint = AppTheme.colors.destructive, modifier = Modifier.size(22.dp))
            Text(
                str(R.string.p_remove_rule),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.destructive,
            )
            Text(
                if (hasRule) str(R.string.p_back_to_no_rules_2) else str(R.string.p_no_rule_yet),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
