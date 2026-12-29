package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.LocalDeviceSwitch
import com.shahaabapps.watchdog.ui.PawLoading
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

/**
 * Under the Open card while screenshots are on: how often one is taken. A tap folds
 * the choice open under it ([open]), with the way to see the screenshots.
 */
@Composable
internal fun ScreenshotsRow(value: String, open: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onClick)
                // Read out as shut or open.
                .semantics {
                    val flip = {
                        onClick()
                        true
                    }
                    if (open) collapse(action = flip) else expand(action = flip)
                }
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
        ) {
            Icon(Icons.Filled.Visibility, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(20.dp))
            Text(str(R.string.p_screenshots), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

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
                // A child with several devices: the rule is shared, the minutes are not.
                if (LocalDeviceSwitch.current != null) {
                    str(R.string.p_changes_save_as_you_tap_for_every)
                } else {
                    str(R.string.p_changes_save_as_you_tap_hold_a)
                },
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
