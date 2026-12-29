package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.PawLoading
import com.shahaabapps.watchdog.ui.shell.hueOf
import kotlinx.coroutines.delay

/** How long the loader runs before it says the rules are slow to come. */
private const val SLOW_AFTER_MS = 8_000L

/** Shown instead of the controls until the app's rule has really loaded. */
@Composable
internal fun RuleLoading() {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SLOW_AFTER_MS)
        slow = true
    }
    PawLoading(label = str(R.string.p_loading_this_apps_rule))
    if (slow) {
        Text(
            str(R.string.p_this_is_taking_a_while_check_your),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A quiet note: an icon and a sentence on soft grey. */
@Composable
internal fun PageNote(text: String, icon: ImageVector = OkIcons.Phone) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppTheme.colors.soft).padding(16.dp, 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = hueOf(icon).ink(AppTheme.colors.dark), modifier = Modifier.size(26.dp))
        Text(text, style = NOTE_WORDS, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
    }
}

/** One row of the list at the foot of an app's page. */
internal class MoreRow(val icon: ImageVector, val title: String, val line: String, val onClick: () -> Unit)

/**
 * The plain rows at the foot of an app's page ("15 minutes now", "Screenshots of
 * this app"): an icon in a tinted square, a name over one line, and an arrow. At
 * least 68 tall, with a hairline between them that starts after the icon.
 */
@Composable
internal fun MoreRows(rows: List<MoreRow>) {
    val dark = AppTheme.colors.dark
    Column {
        rows.forEachIndexed { index, row ->
            if (index > 0) Box(Modifier.padding(start = 60.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = row.onClick)
                    .heightIn(min = 68.dp)
                    .padding(start = 7.dp, top = 10.dp, bottom = 10.dp),
            ) {
                val hue = hueOf(row.icon)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(hue.fill(dark)),
                ) {
                    Icon(row.icon, contentDescription = null, tint = hue.ink(dark), modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).padding(start = 21.dp, end = 14.dp)) {
                    Text(row.title, style = ROW_TITLE, color = MaterialTheme.colorScheme.onBackground)
                    if (row.line.isNotBlank()) {
                        Text(row.line, style = ROW_LINE, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** "Remove every rule for this app": a quiet line of words, centred. It asks first. */
@Composable
internal fun RemoveLink(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            str(R.string.py_remove_every_rule_for_this_app),
            style = OkType.label,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
    }
}

private val NOTE_WORDS = OkType.small.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
private val ROW_TITLE = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp)
private val ROW_LINE = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)

/** A small "?" that opens the longer explanation of [about]. */
@Composable
internal fun HelpMark(onClick: () -> Unit, about: String, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.semantics { contentDescription = str(R.string.p_what_is_x, about) }) {
        Icon(
            Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = null,
            tint = AppTheme.colors.secondaryLabel,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Under the rows: that changes save as they're made, or (for a moment after one)
 * what was just saved, with Undo.
 */
@Composable
internal fun RuleFooter(notice: RuleNotice?, onUndo: (RuleNotice) -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        if (notice == null) {
            Text(
                str(R.string.p_changes_save_as_you_tap_hold_a),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        } else {
            if (notice.undo != null) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AppTheme.colors.success, modifier = Modifier.size(18.dp))
            }
            Text(
                notice.message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                // Read out when it appears: it is the only word that the change went through.
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (notice.undo != null) {
                TextButton(onClick = { onUndo(notice) }) {
                    Text(str(R.string.p_undo), color = AppTheme.colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
