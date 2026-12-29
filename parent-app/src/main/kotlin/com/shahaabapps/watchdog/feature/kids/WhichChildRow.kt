package com.shahaabapps.watchdog.feature.kids

import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R

/** A child a page can be about: the phone it opens, their key (colour, face) and name. */
data class ChildChoice(val id: String, val key: String, val name: String)

/**
 * "Which child?" at the top of a page about one child: a face and a name for
 * each, the one shown picked out. Not drawn for a single child. With four or
 * more the name goes under the face, so names keep their room.
 */
@Composable
fun WhichChildRow(
    children: List<ChildChoice>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Asks waiting for each child (by id): a dot on their face. */
    waiting: Map<String, Int> = emptyMap(),
) {
    if (children.size < 2) return
    val rows = fullRows(children, tilesPerRow(children.map { it.name }))
    // Beside the face while there is room; under it once a row is full or a name is long.
    val anyStacked = rows.any { row -> row.size > SIDE_BY_SIDE || (row.size == SIDE_BY_SIDE && row.any { isLongName(it.name) }) }
    val between = if (anyStacked) 4.dp else 6.dp
    Column(
        verticalArrangement = Arrangement.spacedBy(between),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (anyStacked) 28.dp else 24.dp))
            .background(if (AppTheme.colors.dark) AppTheme.colors.soft else GROUND)
            .padding(5.dp)
            .selectableGroup()
            .semantics { contentDescription = str(R.string.p_which_child) },
    ) {
        rows.forEach { row ->
            val stacked = row.size > SIDE_BY_SIDE || (row.size == SIDE_BY_SIDE && row.any { isLongName(it.name) })
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(between)) {
                row.forEach { child ->
                    ChildTile(child, child.id == selectedId, stacked, waiting[child.id] ?: 0, onSelect, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ChildTile(child: ChildChoice, selected: Boolean, stacked: Boolean, asks: Int, onSelect: (String) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(if (stacked) 22.dp else 19.dp)
    val dark = AppTheme.colors.dark
    val picked = if (dark) PICKED_DARK else AppTheme.colors.card
    val tile = modifier
        .fillMaxHeight()
        .heightIn(min = if (stacked) 80.dp else 52.dp)
        .then(if (selected) Modifier.softShadow(4.dp, shape) else Modifier)
        .clip(shape)
        .background(if (selected) picked else Color.Transparent)
        .selectable(selected = selected, role = Role.Tab) { if (!selected) onSelect(child.id) }
        .padding(horizontal = 4.dp, vertical = 6.dp)
    val face = @Composable { faceModifier: Modifier ->
        Box(faceModifier) {
            ChildFace(child.name, child.key, size = if (stacked) 42.dp else 36.dp)
            if (asks > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(WAITING)
                        .semantics { contentDescription = str(R.string.pb_x_waiting, asks) },
                )
            }
        }
    }
    val name = @Composable {
        // A name is never cut: a long one is set smaller and may take a second line.
        val style = if (stacked) OkType.label.copy(fontSize = 15.sp, lineHeight = 18.sp, letterSpacing = (-0.02).em) else OkType.label
        val ink = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
        Text(
            child.name,
            style = if (isLongName(child.name)) style.copy(fontSize = 13.sp, lineHeight = 16.sp) else style,
            color = if (selected) ink else AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
    }
    if (stacked) {
        Column(tile, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            face(Modifier.padding(bottom = 5.dp))
            name()
        }
    } else {
        Row(tile, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            face(Modifier.padding(end = 8.dp))
            name()
        }
    }
}

private const val SIDE_BY_SIDE = 3
private val WAITING = Color(0xFFE8513B)
private val GROUND = Color(0xFFE3EAF5)
private val PICKED_DARK = Color(0xFF2F56B8)
