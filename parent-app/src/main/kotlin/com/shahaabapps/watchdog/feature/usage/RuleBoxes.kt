package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing

/** What an open row of the page holds, right on the page under it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FoldedPart(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val view = remember { BringIntoViewRequester() }
    var height by remember { mutableIntStateOf(0) }
    // Kept while another page lies over this one: coming back is not opening it again.
    var seen by rememberSaveable { mutableIntStateOf(0) }
    // Opened, or grown by a choice made inside it: scroll the page so all of it shows.
    LaunchedEffect(height) {
        val grown = height > seen
        if (height > 0) seen = height
        if (grown) view.bringIntoView()
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth().bringIntoViewRequester(view).onSizeChanged { height = it.height },
        content = content,
    )
}

/** A small label over a group of chips inside a box. */
@Composable
internal fun BoxLabel(text: String) {
    Text(
        text,
        style = OkType.label,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = Spacing.xs),
    )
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
