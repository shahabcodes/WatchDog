package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/**
 * A small centred box for one choice of an app's rule, styled as the app's other
 * dialogs: its title with a "?" for the longer explanation, one short [line], an
 * optional [trailing] control beside the title, then the choice itself.
 */
@Composable
internal fun RuleBox(
    title: String,
    onDismiss: () -> Unit,
    onHelp: () -> Unit,
    line: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = AppTheme.colors.card,
            shadowElevation = 16.dp,
            modifier = Modifier.width(320.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.lg),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                    )
                    HelpMark(onClick = onHelp, about = title)
                    Spacer(Modifier.weight(1f))
                    trailing?.invoke()
                }
                if (line != null) {
                    Text(line, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                }
                content()
            }
        }
    }
}

/** A small label over a group of chips inside a box. */
@Composable
internal fun BoxLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = Spacing.xs),
    )
}

/** Daily limit: the preset times and Custom. Tapping one sets it and closes the box. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LimitBox(
    appLabel: String,
    limit: Int?,
    onPick: (Int?) -> Unit,
    onCustom: () -> Unit,
    onHelp: () -> Unit,
    onDismiss: () -> Unit,
) {
    RuleBox(title = "Daily limit", onDismiss = onDismiss, onHelp = onHelp, line = ruleHelpLine(RuleHelp.LIMIT, appLabel)) {
        val isCustom = isCustomLimit(limit)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.selectableGroup()) {
            LIMIT_OPTIONS.forEach { option ->
                RuleChip(
                    selected = limit == option,
                    onClick = { onPick(option) },
                    label = limitLabel(option),
                    modifier = Modifier.semantics { role = Role.RadioButton },
                )
            }
            RuleChip(
                selected = isCustom,
                onClick = onCustom,
                label = if (isCustom) limitLabel(limit) else "Custom…",
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}

/** Supervised: how often a screenshot is taken, and the way to the ones already taken. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScreenshotsBox(
    watchEverySeconds: Int,
    canView: Boolean,
    onPick: (Int) -> Unit,
    onView: () -> Unit,
    onHelp: () -> Unit,
    onDismiss: () -> Unit,
) {
    RuleBox(title = "Screenshots", onDismiss = onDismiss, onHelp = onHelp, line = ruleHelpLine(RuleHelp.SCREENSHOTS, "")) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.selectableGroup()) {
            WATCH_OPTIONS.forEach { (seconds, label) ->
                RuleChip(
                    selected = watchEverySeconds == seconds,
                    onClick = { onPick(seconds) },
                    label = label,
                    modifier = Modifier.semantics { role = Role.RadioButton },
                )
            }
        }
        if (canView) CupertinoTextButton(text = "View screenshots", onClick = onView)
    }
}

/** The longer explanation behind a "?" (or a held tile). */
@Composable
internal fun RuleHelpBox(help: RuleHelp, watchEverySeconds: Int, onDismiss: () -> Unit) {
    AppDialog(onDismiss = onDismiss, title = help.title, dismissText = "OK") {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
        ) {
            ruleHelpText(help, watchEverySeconds).forEach { paragraph ->
                Text(paragraph, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}
