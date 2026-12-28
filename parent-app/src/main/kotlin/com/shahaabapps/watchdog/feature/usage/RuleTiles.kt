package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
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

/** One tile: what it's called, its value in a word or two, and what a tap does. */
private class TileSpec(
    val title: String,
    val value: String,
    val icon: ImageVector,
    val help: RuleHelp,
    /** On / off for a tile that switches in one tap; null for one that opens a box. */
    val checked: Boolean? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    /** The walk-through's name for it. */
    val tourId: String? = null,
    val onClick: () -> Unit,
)

/**
 * The small tiles under the daily limit, two to a row: Times and Check
 * pictures open a small box; No floating player and Private browsing switch in one
 * tap; Remove rule asks first. While the app is closed the first four are dimmed:
 * they're kept, but nothing applies to an app that can't be opened.
 */
/** How faded a tile that can't be used is. Less so on dark, where faded text is harder to read. */
private const val DISABLED_ALPHA = 0.58f
private const val DISABLED_ALPHA_DARK = 0.62f

@Composable
internal fun RuleTiles(
    draft: RuleDraft,
    /** There is a saved rule to remove. */
    hasRule: Boolean,
    onOpen: (RuleBoxKind) -> Unit,
    onChange: (RuleDraft) -> Unit,
    onHelp: (RuleHelp) -> Unit,
) {
    val usable = draft.access != Access.BLOCKED
    val tiles = listOf(
        TileSpec(
            str(R.string.p_times), timesTileValue(draft.windows, draft.scheduleBlocks), Icons.Filled.Bedtime, RuleHelp.TIMES,
            enabled = usable, tourId = "rule.hours", onClick = { onOpen(RuleBoxKind.TIMES) },
        ),
        TileSpec(
            str(
                R.string.p_check_pictures,
            ), picturesTileValue(draft.checkPictures, draft.pictureHold), Icons.Filled.Image, RuleHelp.PICTURES,
            enabled = usable, onClick = { onOpen(RuleBoxKind.PICTURES) },
        ),
        TileSpec(
            str(R.string.p_no_floating_player),
            if (draft.noFloating) str(R.string.p_on) else str(R.string.p_off),
            Icons.Filled.PictureInPictureAlt,
            RuleHelp.FLOATING,
            checked = draft.noFloating, enabled = usable, onClick = { onChange(draft.copy(noFloating = !draft.noFloating)) },
        ),
        TileSpec(
            // "On" would read as private browsing being on: say what the child can do.
            str(R.string.p_private_browsing),
            if (draft.closeWhenHidden) str(R.string.p_not_allowed) else str(R.string.p_allowed),
            Icons.Filled.VisibilityOff,
            RuleHelp.PRIVATE,
            checked = draft.closeWhenHidden, enabled = usable,
            onClick = { onChange(draft.copy(closeWhenHidden = !draft.closeWhenHidden)) },
        ),
        TileSpec(
            str(R.string.p_remove_rule), if (hasRule) str(
                R.string.p_back_to_no_rules_2,
            ) else str(R.string.p_no_rule_yet), Icons.Outlined.Delete, RuleHelp.REMOVE,
            enabled = hasRule, destructive = true, onClick = { onOpen(RuleBoxKind.REMOVE) },
        ),
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.height(IntrinsicSize.Min)) {
                pair.forEach { tile ->
                    RuleTile(
                        tile = tile,
                        onHelp = { onHelp(tile.help) },
                        modifier = Modifier.weight(1f).fillMaxHeight().then(tile.tourId?.let { Modifier.tourTarget(it) } ?: Modifier),
                        wide = pair.size == 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RuleTile(tile: TileSpec, onHelp: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false) {
    val shape = RoundedCornerShape(18.dp)
    val on = tile.checked == true
    val tint = if (tile.destructive) AppTheme.colors.destructive else AppTheme.colors.accent
    Surface(
        shape = shape,
        color = AppTheme.colors.soft,
        modifier = modifier
            .alpha(if (tile.enabled) 1f else if (AppTheme.colors.dark) DISABLED_ALPHA_DARK else DISABLED_ALPHA)
            .clip(shape)
            .combinedClickable(
                enabled = tile.enabled,
                role = if (tile.checked != null) Role.Switch else Role.Button,
                onLongClickLabel = str(R.string.p_what_is_this),
                onLongClick = onHelp,
                onClick = tile.onClick,
            )
            .semantics {
                tile.checked?.let {
                    toggleableState = ToggleableState(it)
                    stateDescription = if (it) "On" else str(R.string.p_off)
                }
            },
    ) {
        // A tile alone on its row lies flat, so the page keeps to one screen.
        if (wide) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(tile.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Text(
                    tile.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (tile.destructive) AppTheme.colors.destructive else MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    tile.value,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
            return@Surface
        }
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(28.dp)) {
                Icon(tile.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.weight(1f))
                when {
                    tile.checked != null -> TileSwitch(tile.checked)
                    !tile.destructive ->
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
                }
            }
            Text(
                tile.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (tile.destructive) AppTheme.colors.destructive else MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                tile.value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                color = if (on) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The tile's own small switch: it only shows the state, the whole tile is the control. */
@Composable
private fun TileSwitch(checked: Boolean) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.width(42.dp).height(28.dp)) {
        CupertinoSwitch(checked = checked, onCheckedChange = null, modifier = Modifier.requiredSize(52.dp, 32.dp).scale(0.8f))
    }
}
