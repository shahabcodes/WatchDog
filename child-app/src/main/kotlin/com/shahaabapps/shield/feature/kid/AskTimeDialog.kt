package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.shield.R

/** The amounts a child can ask for from Home. */
internal val ASK_MINUTE_CHOICES = listOf(15, 30, 60)
private const val DEFAULT_ASK_MINUTES = 30

/** How many apps the chooser offers besides "All apps" (the most-used limited ones). */
private const val MAX_ASK_APPS = 3

/** The apps a child can ask more time for: those with a daily limit, most used first. */
internal fun askableApps(apps: List<KidApp>): List<KidApp> =
    apps.filter { it.limitMinutes != null && !it.blocked && it.packageName.isNotBlank() }
        .sortedByDescending { it.minutes }
        .take(MAX_ASK_APPS)

/**
 * "Ask for more time": pick how long and, optionally, which app, then Send. A tap
 * on Home used to send a 30-minute ask at once, with no way to say what it was for.
 */
@Composable
internal fun AskTimeDialog(
    apps: List<KidApp>,
    onSend: (minutes: Int, app: KidApp?) -> Unit,
    onDismiss: () -> Unit,
) {
    var minutes by remember { mutableIntStateOf(DEFAULT_ASK_MINUTES) }
    var app by remember { mutableStateOf<KidApp?>(null) }
    val choices = remember(apps) { askableApps(apps) }
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.k_ask_for_more_time),
        icon = Icons.Filled.MoreTime,
        confirmText = str(R.string.k_send),
        onConfirm = { onSend(minutes, app) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Label(str(R.string.k_how_much_more))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().selectableGroup(),
            ) {
                ASK_MINUTE_CHOICES.forEach { m ->
                    Choice(str(R.string.kc_x_min, m), selected = minutes == m, modifier = Modifier.weight(1f)) { minutes = m }
                }
            }
            if (choices.isNotEmpty()) {
                Label(str(R.string.k_t_for))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
                    Choice(str(R.string.k_all_apps), selected = app == null, modifier = Modifier.fillMaxWidth()) { app = null }
                    choices.forEach { a ->
                        Choice(a.label, selected = app == a, modifier = Modifier.fillMaxWidth()) { app = a }
                    }
                }
            }
            Text(
                str(R.string.k_your_parent_gets_your_ask_and_can),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val accent = AppTheme.colors.accent
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.14f) else AppTheme.colors.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else AppTheme.colors.separator, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
