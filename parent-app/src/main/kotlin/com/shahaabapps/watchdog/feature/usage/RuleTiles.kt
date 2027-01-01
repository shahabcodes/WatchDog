package com.shahaabapps.watchdog.feature.usage

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.onComputer
import com.shahaabapps.watchdog.ui.shell.Hue

/** How faded a row that can't be used is. Less so on dark, where faded text is harder to read. */
private const val DISABLED_ALPHA = 0.58f
private const val DISABLED_ALPHA_DARK = 0.62f

private val ROW_SHAPE = RoundedCornerShape(22.dp)
private val TILE_SHAPE = RoundedCornerShape(24.dp)
private val SQUARE_SHAPE = RoundedCornerShape(15.dp)
private val TILE_SQUARE_SHAPE = RoundedCornerShape(14.dp)

/** A row is at least this tall, a safety tile at least this tall (its padding taken off). */
private val ROW_HEIGHT = 72.dp
private val TILE_INNER_HEIGHT = 100.dp

private val ROW_TITLE = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp)
private val ROW_LINE = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
private val TILE_TITLE = OkType.label.copy(fontSize = 16.sp, lineHeight = 19.sp, fontWeight = OkWeight.Title)
private val TILE_LINE = OkType.small.copy(fontSize = 15.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Normal)
private val LABEL = OkType.label.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title)

/** The square behind a tile's icon once the tile is on: white, mostly see-through. */
private val SQUARE_ON = Color(0xB8FFFFFF)
private val SQUARE_ON_DARK = Color(0x1FFFFFFF)
private val LINE_ON = Color(0xFF46526B)

/** The icon of a tile that is off. */
private val ICON_OFF = Color(0xFF8A95AB)

/** A row's arrow turning over and a tile filling with its colour take this long. */
private const val FADE_MS = 200

/** The arrow of an open row points up. */
private const val HALF_TURN = 180f

/** The 200 ms of a tile or an arrow changing; at once when the phone has animations turned off. */
@Composable
private fun <T> fade(): AnimationSpec<T> = if (rememberReducedMotion()) snap() else tween(FADE_MS)

@Composable
internal fun fadedAlpha(enabled: Boolean): Float = when {
    enabled -> 1f
    AppTheme.colors.dark -> DISABLED_ALPHA_DARK
    else -> DISABLED_ALPHA
}

/**
 * A full-width row that folds open under itself: an icon in a white square, the
 * row's name over what is set (two lines at most), and an arrow that turns over
 * when it is open. 72 tall. Held, it explains itself.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FoldRow(
    icon: ImageVector,
    hue: Hue,
    title: String,
    value: String,
    open: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = AppTheme.colors.dark
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .alpha(fadedAlpha(enabled))
            .clip(ROW_SHAPE)
            .background(AppTheme.colors.soft)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = str(R.string.p_what_is_this),
                onLongClick = onHelp,
                onClick = onClick,
            )
            // Read out as shut or open.
            .semantics {
                if (enabled) {
                    val flip = {
                        onClick()
                        true
                    }
                    if (open) collapse(action = flip) else expand(action = flip)
                }
            }
            .heightIn(min = ROW_HEIGHT)
            .padding(start = 21.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(SQUARE_SHAPE).background(AppTheme.colors.card),
        ) {
            Icon(icon, contentDescription = null, tint = hue.ink(dark), modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f).padding(start = 21.dp, end = 14.dp)) {
            Text(title, style = ROW_TITLE, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                value,
                style = ROW_LINE,
                color = AppTheme.colors.secondaryLabel,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        // One arrow that turns over, rather than two swapped.
        val turn by animateFloatAsState(if (open) HALF_TURN else 0f, fade(), label = "fold")
        Icon(
            Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(24.dp).rotate(turn),
        )
    }
}

/** What the "Screenshots and safety" row says is on: "Screenshots, pictures checked, no private tabs", or "Nothing on". */
internal fun safetyValue(draft: RuleDraft): String {
    val on = buildList {
        if (draft.access == Access.WATCHED) add(str(R.string.py_screenshots_lc))
        if (draft.checkPictures) add(str(R.string.pa_pictures_checked))
        if (draft.noFloating) add(str(R.string.py_no_floating_video_lc))
        if (draft.closeWhenHidden) add(str(R.string.py_no_private_tabs_lc))
    }
    return if (on.isEmpty()) str(R.string.py_nothing_on) else on.commaJoined().replaceFirstChar { it.uppercase() }
}

/** One of the four tiles: what it's called, what it says off and on, and what a tap does. */
private class TileSpec(
    val icon: ImageVector,
    val hue: Hue,
    val title: String,
    val off: String,
    val on: String,
    val checked: Boolean,
    val help: RuleHelp,
    val onClick: () -> Unit,
)

/**
 * Under "Screenshots and safety", folded open: four tiles two abreast (Screenshots,
 * Check pictures, No floating video, No private tabs), each one a switch that saves in
 * one tap; with screenshots on, how often one is taken; with pictures checked, the
 * way to how strict the check is.
 */
@Composable
internal fun SafetyFold(
    draft: RuleDraft,
    onChange: (RuleDraft) -> Unit,
    onHelp: (RuleHelp) -> Unit,
    onPictures: () -> Unit,
) {
    // A computer has neither pop-ups nor a picture check: only its screenshots are left.
    val computer = onComputer
    val tiles = safetyTiles(draft, onChange, onPictures).let { if (computer) it.take(1) else it }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                pair.forEach { tile -> SafetyTile(tile, onHelp = { onHelp(tile.help) }, modifier = Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        if (draft.access == Access.WATCHED) {
            Text(
                str(R.string.py_a_screenshot_every),
                style = LABEL,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 11.dp, bottom = 3.dp).semantics { heading() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
                WATCH_OPTIONS.forEach { (seconds, _) ->
                    RuleChip(
                        selected = draft.watchEvery == seconds,
                        onClick = { onChange(draft.copy(watchEvery = seconds)) },
                        label = watchChipLabel(seconds),
                        tight = true,
                        modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                    )
                }
            }
        }
        if (draft.checkPictures && !computer) {
            OkSoftButton(
                text = str(R.string.py_change_how_strict_pictures_are),
                onClick = onPictures,
                modifier = Modifier.padding(top = 5.dp),
            )
        }
    }
}

private const val FIVE_MINUTES = 300
internal const val ONE_MINUTE = 60
private const val HALF_MINUTE = 30

/** A rate chip under "A screenshot every": "5 min", "1 min", "30 sec", "15 sec". */
internal fun watchChipLabel(seconds: Int): String = when (seconds) {
    FIVE_MINUTES -> str(R.string.py_5_min)
    ONE_MINUTE -> str(R.string.py_1_min)
    HALF_MINUTE -> str(R.string.py_30_sec)
    else -> str(R.string.py_15_sec)
}

private fun safetyTiles(draft: RuleDraft, onChange: (RuleDraft) -> Unit, onPictures: () -> Unit): List<TileSpec> {
    val watched = draft.access == Access.WATCHED
    return listOf(
        TileSpec(
            icon = OkIcons.Eye,
            hue = Hue.GREEN,
            title = str(R.string.p_screenshots),
            off = str(R.string.py_no_pictures_taken),
            on = screenshotsValue(draft.watchEvery),
            checked = watched,
            help = RuleHelp.SCREENSHOTS,
            onClick = { onChange(draft.copy(access = if (watched) Access.ALLOWED else Access.WATCHED)) },
        ),
        TileSpec(
            icon = OkIcons.Picture,
            hue = Hue.CORAL,
            title = str(R.string.p_check_pictures),
            off = str(R.string.py_not_checked),
            on = str(
                R.string.py_x_closed_x,
                LockWords.level(PictureCheck.level(draft.pictureLevel)).first,
                LockWords.minutes(draft.pictureHold),
            ),
            checked = draft.checkPictures,
            help = RuleHelp.PICTURES,
            onClick = {
                onChange(draft.copy(checkPictures = !draft.checkPictures))
                // Just switched on: how strict, and how long closed, are asked at once.
                if (!draft.checkPictures) onPictures()
            },
        ),
        TileSpec(
            icon = OkIcons.Float,
            hue = Hue.BLUE,
            title = str(R.string.py_no_floating_video),
            off = str(R.string.py_it_may_float),
            on = str(R.string.py_small_video_closes),
            checked = draft.noFloating,
            help = RuleHelp.FLOATING,
            onClick = { onChange(draft.copy(noFloating = !draft.noFloating)) },
        ),
        TileSpec(
            icon = OkIcons.Mask,
            hue = Hue.VIOLET,
            title = str(R.string.py_no_private_tabs),
            off = str(R.string.p_allowed),
            on = str(R.string.py_closes_when_hidden),
            checked = draft.closeWhenHidden,
            help = RuleHelp.PRIVATE,
            onClick = { onChange(draft.copy(closeWhenHidden = !draft.closeWhenHidden)) },
        ),
    )
}

/**
 * A tile that is a switch: its icon in a square at the top, the app's switch at the
 * top end, then its name and one line saying what it does now. White with a thin
 * edge when off, filled in its own tint when on. Held, it explains itself.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SafetyTile(tile: TileSpec, onHelp: () -> Unit, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val on = tile.checked
    val hue = tile.hue
    val onWord = str(R.string.p_on)
    val offWord = str(R.string.p_off)
    // The tile's colour comes and goes; its thin edge goes with it.
    val fill by animateColorAsState(if (on) hue.fill(dark) else AppTheme.colors.card, fade(), label = "tile")
    val edge by animateColorAsState(if (on) Color.Transparent else AppTheme.colors.separator, fade(), label = "edge")
    Box(
        modifier
            .clip(TILE_SHAPE)
            .background(fill)
            .border(1.5.dp, edge, TILE_SHAPE)
            .combinedClickable(
                role = Role.Switch,
                onLongClickLabel = str(R.string.p_what_is_this),
                onLongClick = onHelp,
                onClick = tile.onClick,
            )
            .semantics {
                toggleableState = ToggleableState(on)
                stateDescription = if (on) onWord else offWord
            }
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().heightIn(min = TILE_INNER_HEIGHT)) {
            val square by animateColorAsState(
                when {
                    !on -> hue.fill(dark)
                    dark -> SQUARE_ON_DARK
                    else -> SQUARE_ON
                },
                fade(),
                label = "square",
            )
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp).clip(TILE_SQUARE_SHAPE).background(square)) {
                Icon(tile.icon, contentDescription = null, tint = if (on) hue.ink(dark) else ICON_OFF, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(top = 12.dp)) {
                Text(tile.title, style = TILE_TITLE, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    if (on) tile.on else tile.off,
                    style = TILE_LINE,
                    color = if (on && !dark) LINE_ON else AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        // It only shows the state: the whole tile is the switch, read out once.
        CupertinoSwitch(checked = on, onCheckedChange = null, modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp))
    }
}
