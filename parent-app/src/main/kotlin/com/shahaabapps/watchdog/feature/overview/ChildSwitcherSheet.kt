package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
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
            str(R.string.p_your_children),
            fontFamily = AppFonts.display,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = Spacing.xs),
        )
        childNames.forEachIndexed { index, (id, name) ->
            val selected = id == selectedId
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (selected) AppTheme.colors.accent.copy(alpha = 0.10f) else AppTheme.colors.card,
                border = BorderStroke(
                    1.dp,
                    if (selected) AppTheme.colors.accent else AppTheme.colors.separator,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (index == 0) Modifier.tourTarget("sheet.child") else Modifier)
                    .clickable { onSelectChild(id) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Avatar(name = name.ifBlank { str(R.string.p_child) }, photoUrl = null, size = 40.dp, childId = kidKeyOf(id))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        name.ifBlank { str(R.string.p_child) },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val asks = pendingCounts[id] ?: 0
                    if (asks > 0) {
                        Text(
                            if (asks == 1) str(R.string.pa_t_1_ask) else str(R.string.pa_x_asks, asks),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50))
                                .background(AppTheme.colors.destructive).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (selected) {
                        Icon(Icons.Filled.Check, contentDescription = str(R.string.p_current), tint = AppTheme.colors.accent)
                    }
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
