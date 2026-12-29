package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** How many apps sit side by side in the picker. */
private const val APP_COLUMNS = 3

/** How many apps sit side by side on a page. */
private const val TILE_COLUMNS = 4

/** An app that stays closed is drawn faint. */
private const val SHUT_ALPHA = 0.4f

/** The apps to keep open during a focus window: tap an app's tile to switch it. */
@Composable
internal fun AllowedAppsDialog(
    title: String,
    apps: List<InstalledApp>,
    selected: Set<String>,
    tint: Color,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var picked by remember { mutableStateOf(selected) }
    AppDialog(
        onDismiss = onDismiss,
        title = title,
        confirmText = str(R.string.p_done),
        onConfirm = { onConfirm(picked) },
        dismissText = str(R.string.p_cancel),
    ) {
        Text(
            if (apps.isEmpty()) str(R.string.p_no_apps_yet_open_okiddo_kids_on) else str(R.string.pe_tap_the_apps_that_stay_open),
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        if (apps.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(APP_COLUMNS),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).heightIn(max = 360.dp),
            ) {
                items(apps, key = { it.packageName }) { app ->
                    AppChoice(app = app, on = app.packageName in picked, tint = tint) {
                        picked = picked.toMutableSet().apply { if (!add(app.packageName)) remove(app.packageName) }
                    }
                }
            }
        }
    }
}

/**
 * The apps as tiles on the page, four side by side: tap one to keep it open
 * during the window. The same list the dialog edits; nothing is saved here.
 */
@Composable
internal fun AppTiles(apps: List<InstalledApp>, selected: Set<String>, tint: Color, onToggle: (String) -> Unit) {
    if (apps.isEmpty()) {
        Text(
            str(R.string.p_no_apps_yet_open_okiddo_kids_on),
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        apps.chunked(TILE_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { app ->
                    AppChoice(app, app.packageName in selected, tint, Modifier.weight(1f), large = true) { onToggle(app.packageName) }
                }
                // A short last row keeps its tiles the width of the others.
                repeat(TILE_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One app's tile: bright when it stays open, faint when it closes. [large] is the tile on a page. */
@Composable
private fun AppChoice(
    app: InstalledApp,
    on: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    onToggle: () -> Unit,
) {
    val name = app.label.ifBlank { app.packageName }
    val small = OkType.small
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 2.dp, vertical = 6.dp),
    ) {
        Box {
            AppIcon(
                base64 = app.icon,
                label = app.label,
                size = if (large) 60.dp else 48.dp,
                modifier = Modifier.alpha(if (on) 1f else SHUT_ALPHA),
            )
            // On a page a tile that stays open is simply bright, as the design has it; the dialog adds a tick.
            if (on && !large) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(tint),
                ) {
                    Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
        Text(
            name,
            style = if (large) OkType.small.copy(fontSize = 14.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold) else small,
            color = if (on) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = if (large) 7.dp else 6.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(
        initialHour = (initialMinute / 60) % 24,
        initialMinute = initialMinute % 60,
        is24Hour = false,
    )
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_pick_a_time),
        confirmText = "OK",
        onConfirm = { onConfirm(state.hour * 60 + state.minute) },
        dismissText = str(R.string.p_cancel),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TimePicker(state = state)
        }
    }
}
