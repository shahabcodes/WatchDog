package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.isLongName

/*
 * "Who these rules are for" at the top of Rules: "Both" (two faces) or
 * "Everyone" first, then a face and a name for each child. Not drawn for a
 * single child.
 */

/** The first tile is this much wider than a child's, as the design has it. */
private const val ALL_SHARE = 1.32f

/** Up to this many tiles stand side by side with the name beside the face. */
private const val BESIDE_MOST = 3

/** With this many tiles they stand in two rows of three, names still beside the faces. */
private const val TWO_ROWS_OF_THREE = 6

/** Most tiles in one row once the names stand under the faces. */
private const val UNDER_MOST = 5

/** Names up to this long, on a phone at least this wide, are set in the design's full size beside a full face. */
private const val SHORT_NAME = 5
private const val ROOMY_WIDTH = 380

private val WHO_PICKED_DARK = Color(0xFF2F56B8)
private val EVERYONE_GROUND = Color(0xFF2F56B8)

/** How many tiles share a row, for [tiles] tiles in all ("Both" or "Everyone" counted). */
internal fun whoTilesPerRow(tiles: Int): Int = when {
    tiles <= BESIDE_MOST -> tiles
    tiles == TWO_ROWS_OF_THREE -> BESIDE_MOST
    tiles <= UNDER_MOST -> tiles
    else -> UNDER_MOST - 1
}

/** True when the names stand under the faces: from four tiles, except the two rows of three. */
internal fun whoNamesUnder(tiles: Int): Boolean = tiles > BESIDE_MOST && tiles != TWO_ROWS_OF_THREE

@Composable
internal fun RulesWhoRow(
    children: List<ChildChoice>,
    selectedId: String,
    /** True when the rules of every child are shown at once. */
    all: Boolean,
    onAll: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (children.size < BOTH) return
    val tiles = children.size + 1
    val under = whoNamesUnder(tiles)
    val between = if (under) 4.dp else 6.dp
    val roomy = !under && LocalConfiguration.current.screenWidthDp >= ROOMY_WIDTH && children.all { it.name.length <= SHORT_NAME }
    val face = when {
        under -> 42.dp
        roomy -> 36.dp
        else -> 34.dp
    }
    // Null stands for the first tile, every child at once.
    val rows = (listOf<ChildChoice?>(null) + children).chunked(whoTilesPerRow(tiles))
    Column(
        verticalArrangement = Arrangement.spacedBy(between),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (under) 28.dp else 24.dp))
            .background(AppTheme.colors.soft)
            .padding(5.dp)
            .selectableGroup()
            .semantics { contentDescription = str(R.string.pr_who_these_rules_are_for) },
    ) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(between)) {
                row.forEach { child ->
                    val picked = if (child == null) all else !all && child.id == selectedId
                    val share = if (child == null && (tiles == BESIDE_MOST || tiles == UNDER_MOST)) ALL_SHARE else 1f
                    WhoTile(
                        name = child?.name ?: str(if (children.size == BOTH) R.string.px_both else R.string.p_everyone),
                        selected = picked,
                        under = under,
                        roomy = roomy,
                        onClick = { if (child == null) onAll() else onSelect(child.id) },
                        modifier = Modifier.weight(share),
                    ) {
                        when {
                            child != null -> ChildFace(child.name, child.key, size = face)
                            children.size == BOTH -> TwoFaces(children, roomy)
                            else -> EveryoneMark()
                        }
                    }
                }
                // A last row that is not full keeps its tiles the width of the others.
                repeat(rows.first().size - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One tile: a face (or the mark for every child) and a name, picked out when it is the one shown. */
@Composable
private fun WhoTile(
    name: String,
    selected: Boolean,
    under: Boolean,
    roomy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    face: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(if (under) 22.dp else 19.dp)
    val dark = AppTheme.colors.dark
    val tile = modifier
        .fillMaxHeight()
        .heightIn(min = if (under) 80.dp else 52.dp)
        .then(if (selected) Modifier.softShadow(4.dp, shape) else Modifier)
        .clip(shape)
        .background(if (selected) (if (dark) WHO_PICKED_DARK else AppTheme.colors.card) else Color.Transparent)
        .selectable(selected = selected, role = Role.Tab) { if (!selected) onClick() }
        .padding(horizontal = 3.dp, vertical = 6.dp)
    val words = @Composable {
        val ink = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
        // A name is never cut: a long one is set smaller and may take a second line.
        val size = when {
            roomy -> 16.sp
            isLongName(name) -> 13.sp
            else -> 14.5.sp
        }
        val style = OkType.label.copy(fontSize = size, lineHeight = 18.sp)
        Text(name, style = style, color = if (selected) ink else AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center)
    }
    if (under) {
        val middle = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
        Column(tile, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = middle) {
            face()
            words()
        }
    } else {
        val middle = Arrangement.spacedBy(if (roomy) 8.dp else 5.dp, Alignment.CenterHorizontally)
        Row(tile, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = middle) {
            face()
            words()
        }
    }
}

/** "Both": the two children's faces, the second half over the first. */
@Composable
private fun TwoFaces(children: List<ChildChoice>, roomy: Boolean) {
    val face = if (roomy) 28.dp else 24.dp
    val step = if (roomy) 18.dp else 12.dp
    Box(Modifier.width(face + step).height(face)) {
        children.take(BOTH).forEachIndexed { at, child ->
            ChildFace(child.name, child.key, modifier = Modifier.offset(x = step * at), size = face)
        }
    }
}

/** "Everyone": people, white on a blue disc. */
@Composable
private fun EveryoneMark() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(34.dp).clip(CircleShape).background(EVERYONE_GROUND)) {
        Icon(OkIcons.Users, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}
