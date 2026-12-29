package com.shahaabapps.shield.feature.kid

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R

/** Room the floating Menu pill takes at the bottom of each page, so the last card clears it. */
internal val LocalKidMenuInset = compositionLocalOf { 0.dp }

internal val KID_MENU_INSET = 96.dp

/** One place the Menu goes to. */
internal data class KidMenuEntry(val label: String, val line: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

private val PILL = Color(0xFF14213D)
private val SCRIM = Color(0x66000B24)
private const val PER_ROW = 2

/**
 * The floating "Menu" pill at the bottom of Shield, and the card of pages it
 * opens. Tapping outside the card, or the pill again, closes it.
 */
@Composable
internal fun KidMenu(open: Boolean, entries: List<KidMenuEntry>, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(SCRIM)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = str(R.string.k_close_menu),
                        onClick = onToggle,
                    ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .softShadow(16.dp, Shapes.tile)
                        .clip(Shapes.tile)
                        .background(kidColors.card)
                        .padding(10.dp)
                        .selectableGroup(),
                ) {
                    entries.chunked(PER_ROW).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { MenuEntry(it, Modifier.weight(1f)) }
                            repeat(PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .softShadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(PILL)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .semantics { stateDescription = if (open) str(R.string.k_open) else str(R.string.k_closed) }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 22.dp),
            ) {
                val icon = if (open) OkIcons.Close else OkIcons.Menu
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (open) str(
                    R.string.k_close,
                ) else str(R.string.k_menu), style = OkType.label, fontWeight = OkWeight.Title, color = Color.White)
            }
        }
    }
}

@Composable
private fun MenuEntry(entry: KidMenuEntry, modifier: Modifier = Modifier) {
    val ink = if (entry.selected) kidColors.accent else kidColors.ink
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(Shapes.card)
            .background(if (entry.selected) kidColors.chip else kidColors.bg)
            // A tab, so TalkBack says which one is selected.
            .selectable(selected = entry.selected, role = Role.Tab, onClick = entry.onClick)
            .semantics { contentDescription = "${entry.label}, ${entry.line}" }
            .heightIn(min = 64.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(entry.icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Text(entry.label, style = OkType.label, fontWeight = OkWeight.Label, color = ink)
            Text(entry.line, style = OkType.small, color = kidColors.muted)
        }
    }
}
