package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R

/** Bottom-sheet child switcher: switch between children or add another. */
@Composable
internal fun ChildSwitcherSheet(
    childNames: List<Pair<String, String>>,
    kidKeyOf: (String) -> String = { it },
    pendingCounts: Map<String, Int> = emptyMap(),
    selectedId: String,
    onSelectChild: (String) -> Unit,
    onAddChild: () -> Unit,
    onManage: () -> Unit,
    onOpenGuide: () -> Unit,
    onSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            str(R.string.px_which_child_q),
            style = OkType.sheetTitle.copy(letterSpacing = (-0.03).em),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = Spacing.sm).semantics { heading() },
        )
        // Two to a row; with an odd number the last child takes the whole row.
        childNames.withIndex().chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { (index, child) ->
                    val (id, name) = child
                    ChildTile(
                        name = name.ifBlank { str(R.string.p_child) },
                        childKey = kidKeyOf(id),
                        asks = pendingCounts[id] ?: 0,
                        selected = id == selectedId,
                        onClick = { onSelectChild(id) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (index == 0) Modifier.tourTarget("sheet.child") else Modifier),
                    )
                }
            }
        }
        // Add child
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = AppTheme.colors.card,
            border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
            modifier = Modifier.fillMaxWidth().tourTarget("sheet.add").clickable(onClick = onAddChild),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).clip(CircleShape)
                        .background(AppTheme.colors.accent.copy(alpha = 0.16f)),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = AppTheme.colors.accent)
                }
                Spacer(Modifier.width(12.dp))
                Text(str(R.string.p_add_child), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        // Manage children: parents, restore a reinstalled phone, remove
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget("sheet.manage")
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onManage)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.Group, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.width(12.dp))
            Text(str(R.string.p_manage_children), style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.secondaryLabel)
        }
        // App guide: the walk-through of every control
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget("sheet.guide")
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenGuide)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.width(12.dp))
            Text(str(R.string.p_app_guide), style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.secondaryLabel)
        }
        // Settings
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .tourTarget("sheet.settings")
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onSettings)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.Settings, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.width(12.dp))
            Text(str(R.string.p_settings), style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.secondaryLabel)
        }
        // Sign out lives in Settings: it sat a thumb away from the child list here.
    }
}

/** One child to switch to: their face and name on their own colour, with a blue ring round the one shown now. */
@Composable
private fun ChildTile(
    name: String,
    childKey: String,
    asks: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = AppTheme.colors.dark
    val color = childColorOf(childKey)
    val from = color.from(dark)
    val ring = AppTheme.colors.primary
    val shape = RoundedCornerShape(24.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = modifier
            .heightIn(min = 76.dp)
            .drawBehind {
                if (selected) {
                    // The ring stands off the tile, with the sheet's own colour between them.
                    val out = RING_OUT.toPx()
                    drawRoundRect(
                        color = ring,
                        topLeft = Offset(-out, -out),
                        size = Size(size.width + 2 * out, size.height + 2 * out),
                        cornerRadius = CornerRadius(24.dp.toPx() + out),
                        style = Stroke(3.dp.toPx()),
                    )
                }
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(from, lerp(from, color.to(dark), GRADIENT_END))))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(9.dp),
    ) {
        ChildFace(name, childKey, size = 50.dp, ground = Color.White.copy(alpha = if (dark) FACE_GROUND_DARK else FACE_GROUND))
        Text(
            name,
            style = OkType.sheetTitle.copy(fontSize = 17.5.sp, lineHeight = 21.sp, letterSpacing = (-0.02).em),
            color = if (dark) Color.White else TILE_INK,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (asks > 0) {
            Text(
                if (asks == 1) str(R.string.pa_t_1_ask) else str(R.string.pa_x_asks, asks),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AppTheme.colors.destructive)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

private val RING_OUT = 4.5.dp
private val TILE_INK = Color(0xFF14213D)
private const val GRADIENT_END = 0.6f
private const val FACE_GROUND = 0.62f
private const val FACE_GROUND_DARK = 0.14f
