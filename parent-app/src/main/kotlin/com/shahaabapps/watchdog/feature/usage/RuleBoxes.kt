package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

private val FOLD_SHAPE = RoundedCornerShape(18.dp)

/**
 * One choice of an app's rule, folded open in the page under its row: one short
 * [line] with an optional [trailing] control and the "?" for the longer
 * explanation of [title], then the choice itself. The row above carries the name.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RuleBox(
    title: String,
    onHelp: () -> Unit,
    line: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val view = remember { BringIntoViewRequester() }
    var height by remember { mutableIntStateOf(0) }
    // Opened, or grown by a choice made inside it: scroll the page so all of it shows.
    LaunchedEffect(height) { if (height > 0) view.bringIntoView() }
    Surface(
        shape = FOLD_SHAPE,
        color = AppTheme.colors.soft,
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(view).onSizeChanged { height = it.height },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    line.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.weight(1f),
                )
                trailing?.invoke()
                HelpMark(onClick = onHelp, about = title)
            }
            content()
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

/** With screenshots: how often one is taken, and the way to the ones already taken. Picking a rate folds it shut. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScreenshotsBox(
    watchEverySeconds: Int,
    canView: Boolean,
    onPick: (Int) -> Unit,
    onView: () -> Unit,
    onHelp: () -> Unit,
) {
    RuleBox(title = str(R.string.p_screenshots), onHelp = onHelp, line = ruleHelpLine(RuleHelp.SCREENSHOTS, "")) {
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
        if (canView) CupertinoTextButton(text = str(R.string.p_view_screenshots), onClick = onView)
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
