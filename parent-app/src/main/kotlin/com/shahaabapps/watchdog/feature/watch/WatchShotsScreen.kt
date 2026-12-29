package com.shahaabapps.watchdog.feature.watch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.screenshot.LocalShot
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotViewer
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.AnimatedEmpty
import java.io.File

internal fun keyOf(e: WatchEntry) = "${e.packageName}/${e.capturedAtMillis}"

/** What the delete dialog is asking about. */
private sealed class DeleteAsk(val entries: List<WatchEntry>) {
    class Selected(entries: List<WatchEntry>) : DeleteAsk(entries)
    class Visit(entries: List<WatchEntry>) : DeleteAsk(entries)
    class All(entries: List<WatchEntry>, val app: String?) : DeleteAsk(entries)
}

/**
 * Screenshots of supervised apps, grouped by visit, newest first. Long-press a
 * screenshot to select it; then tap others (in any visit) or a visit's checkbox.
 */
@Composable
fun WatchShotsScreen(
    onBack: () -> Unit,
    viewModel: WatchShotsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    /** The shot open in the viewer, by its file. */
    var viewing by remember { mutableStateOf<File?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf<DeleteAsk?>(null) }
    fun labelOf(pkg: String) = state.appsByPackage[pkg]?.label?.ifBlank { null } ?: pkg

    val allEntries = remember(state.sessions) { state.sessions.flatMap { it.entries } }
    // Drop selections of shots no longer shown (deleted, or another app picked).
    LaunchedEffect(allEntries) {
        val keys = allEntries.mapTo(HashSet(), ::keyOf)
        selected = selected.filterTo(HashSet()) { it in keys }
    }
    val selecting = selected.isNotEmpty()
    BackHandler(enabled = selecting) { selected = emptySet() }
    fun toggle(e: WatchEntry) {
        val k = keyOf(e)
        selected = if (k in selected) selected - k else selected + k
    }

    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(
            title = when {
                selecting -> str(R.string.pa_x_selected, selected.size)
                else -> state.selectedApp?.let(::labelOf) ?: str(R.string.p_screenshots)
            },
            onBack = if (selecting) null else onBack,
        ) {
            val ink = MaterialTheme.colorScheme.onBackground
            if (selecting) {
                IconButton(onClick = { selected = emptySet() }) {
                    Icon(Icons.Filled.Close, contentDescription = str(R.string.p_cancel_selection), tint = ink)
                }
                IconButton(onClick = { selected = allEntries.mapTo(HashSet(), ::keyOf) }) {
                    Icon(Icons.Filled.SelectAll, contentDescription = str(R.string.p_select_all), tint = ink)
                }
                IconButton(onClick = { confirm = DeleteAsk.Selected(allEntries.filter { keyOf(it) in selected }) }) {
                    Icon(Icons.Filled.Delete, contentDescription = str(R.string.p_delete_selected), tint = AppTheme.colors.destructive)
                }
            } else if (allEntries.isNotEmpty()) {
                IconButton(onClick = { confirm = DeleteAsk.All(allEntries, state.selectedApp?.let(::labelOf)) }) {
                    Icon(OkIcons.Trash, contentDescription = str(R.string.p_delete_all_screenshots_2), tint = AppTheme.colors.destructive)
                }
            }
        }
        Text(
            if (selecting) str(R.string.p_tap_screenshots_or_a_visits_box_to) else str(R.string.p_taken_at_random_moments),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(horizontal = Spacing.lg),
        )
        if (!selecting && showAppFilter(state.apps.size, state.selectedApp != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                AppChip(str(R.string.p_all_apps), state.selectedApp == null) { viewModel.select(null) }
                state.apps.forEach { pkg -> AppChip(labelOf(pkg), state.selectedApp == pkg) { viewModel.select(pkg) } }
            }
        }
        if (state.sessions.isEmpty()) {
            CupertinoCard(modifier = Modifier.padding(Spacing.lg)) {
                AnimatedEmpty(
                    anim = Anim.CAMERA,
                    title = str(R.string.p_no_screenshots_yet),
                    body = str(R.string.p_they_arrive_while_your_child_uses),
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(state.sessions, key = { "${it.packageName}/${it.endMillis}" }) { session ->
                    SessionCard(
                        session = session,
                        label = labelOf(session.packageName),
                        icon = state.appsByPackage[session.packageName]?.icon,
                        selecting = selecting,
                        selected = selected,
                        onTap = { e -> if (selecting) toggle(e) else if (e.file != null) viewing = e.file },
                        onLongPress = ::toggle,
                        onToggleVisit = {
                            val keys = session.entries.map(::keyOf)
                            selected = if (keys.all { it in selected }) selected - keys.toSet() else selected + keys
                        },
                        onDeleteVisit = { confirm = DeleteAsk.Visit(session.entries) },
                    )
                }
                item(key = "kept") { KeptNote(Modifier.fillMaxWidth()) }
            }
        }
    }

    viewing?.let { file ->
        // Every shot on screen, in screen order (visits top to bottom, each visit's
        // shots left to right), so swiping carries on into the next visit.
        val ordered = state.sessions.flatMap { it.entries.asReversed() }.filter { it.file != null }
        val shots = ordered.map { LocalShot(it.file!!, it.capturedAtMillis) }
        val packages = ordered.associate { it.file!! to it.packageName }
        ScreenshotViewer(
            shots = shots,
            startIndex = ordered.indexOfFirst { it.file == file }.coerceAtLeast(0),
            onClose = { viewing = null },
            onDelete = { shot ->
                // Stay in the viewer, on the next shot (the previous one at the end).
                val i = ordered.indexOfFirst { it.file == shot.file }
                if (i >= 0) {
                    viewing = (ordered.getOrNull(i + 1) ?: ordered.getOrNull(i - 1))?.file
                    viewModel.delete(ordered[i])
                }
            },
            caption = { shot ->
                val day = dayOf(shot.capturedAtMillis).takeIf { it != str(R.string.p_today) }
                listOfNotNull(labelOf(packages[shot.file].orEmpty()), day, timeOf(shot.capturedAtMillis)).joinToString(", ")
            },
        )
    }

    confirm?.let { ask ->
        val n = ask.entries.size
        val what = if (n == 1) str(R.string.pa_t_1_screenshot) else str(R.string.pa_x_screenshots, n)
        ConfirmDialog(
            title = when (ask) {
                is DeleteAsk.All -> if (ask.app != null) str(
                    R.string.p_delete_all_x_screenshots,
                    ask.app,
                ) else str(R.string.p_delete_all_screenshots)
                is DeleteAsk.Visit -> str(R.string.p_delete_this_visit_2)
                is DeleteAsk.Selected -> str(R.string.p_delete_x_2, what)
            },
            message = (if (ask is DeleteAsk.Selected) "" else str(R.string.p_x_will_be_deleted, what)) +
                str(R.string.p_theyre_removed_from_this_phone_and),
            confirmText = str(R.string.p_delete),
            destructive = true,
            onConfirm = {
                viewModel.delete(ask.entries)
                selected = emptySet()
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
}
