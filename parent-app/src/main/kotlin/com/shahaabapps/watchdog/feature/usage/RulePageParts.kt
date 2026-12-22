package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.ui.PawLoading
import kotlinx.coroutines.delay

/** How long the loader runs before it says the rules are slow to come. */
private const val SLOW_AFTER_MS = 8_000L

/** Back, then "YouTube on Emma's phone": rules are per child, so the header says whose. */
@Composable
internal fun RuleHeader(app: InstalledApp?, childPhone: String, minutesToday: Int?, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.offset(x = (-12).dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        if (app == null) return@Row
        AppIcon(base64 = app.icon, label = app.label, size = 40.dp, modifier = Modifier.padding(end = Spacing.md))
        Column(modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            Text(
                app.label.ifBlank { app.packageName },
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "on $childPhone",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.accent,
            )
            Text(
                // Today's use, so a limit can be set against it ("–" until it arrives).
                minutesToday?.let(::usedTodayLabel) ?: "–",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

/** Shown instead of the controls until the app's rule has really loaded. */
@Composable
internal fun RuleLoading() {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SLOW_AFTER_MS)
        slow = true
    }
    PawLoading(label = "Loading this app's rule…")
    if (slow) {
        Text(
            "This is taking a while. Check your connection; the rule can be changed once it has loaded.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** "Right now — YouTube: 1 hour a day, not from 9 pm to 7 am." */
@Composable
internal fun RuleSentenceCard(sentence: String) {
    Surface(shape = RoundedCornerShape(22.dp), color = AppTheme.colors.accentPanel, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = Spacing.md, vertical = 12.dp)) {
            Text(
                "RIGHT NOW",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onAccent.copy(alpha = 0.75f),
            )
            Text(sentence, style = MaterialTheme.typography.titleMedium, color = AppTheme.colors.onAccent)
        }
    }
}

private val accessChoices: List<Triple<Access, String, ImageVector>> = listOf(
    Triple(Access.ALLOWED, "Allowed", Icons.Filled.Check),
    Triple(Access.WATCHED, "Supervised", Icons.Filled.Visibility),
    Triple(Access.BLOCKED, "Blocked", Icons.Filled.Block),
)

/** "Access ?" over one row: Allowed / Supervised / Blocked. */
@Composable
internal fun AccessSection(access: Access, onPick: (Access) -> Unit, onHelp: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Access", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            HelpMark(onClick = onHelp, about = "Access")
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = AppTheme.colors.card,
            border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min).selectableGroup()) {
                accessChoices.forEachIndexed { index, (option, label, icon) ->
                    if (index > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(AppTheme.colors.separator))
                    AccessSegment(
                        label = label,
                        icon = icon,
                        selected = option == access,
                        onClick = { onPick(option) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessSegment(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = if (selected) AppTheme.colors.onAccent else MaterialTheme.colorScheme.onBackground
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .background(if (selected) AppTheme.colors.accentFill else AppTheme.colors.card)
            // Read out as a radio choice with its selected state.
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 2.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Under Access while Supervised: how often a screenshot is taken, and the way to see them. */
@Composable
internal fun ScreenshotsRow(value: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 12.dp),
        ) {
            Icon(Icons.Filled.Visibility, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(20.dp))
            Text("Screenshots", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
        }
    }
}

/** A small "?" that opens the longer explanation of [about]. */
@Composable
internal fun HelpMark(onClick: () -> Unit, about: String, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.semantics { contentDescription = "What is $about?" }) {
        Icon(
            Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = null,
            tint = AppTheme.colors.secondaryLabel,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Under the tiles: that changes save as they're made, or (for a moment after one)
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
                "Changes save as you tap. Hold a tile for a short “what is this?”.",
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
                    Text("Undo", color = AppTheme.colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
