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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.Hero
import com.shahaabapps.core.ui.components.HeroIconButton
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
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
        Hero(
            title = when {
                selecting -> "${selected.size} selected"
                else -> state.selectedApp?.let(::labelOf) ?: "Apps with screenshots"
            },
            subtitle = if (selecting) "Tap screenshots, or a visit's box, to select more" else "Screenshots at random moments",
            actions = { Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (selecting) {
                    HeroIconButton(onClick = { selected = emptySet() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel selection", tint = Color.White)
                    }
                    HeroIconButton(onClick = { selected = allEntries.mapTo(HashSet(), ::keyOf) }) {
                        Icon(Icons.Filled.SelectAll, contentDescription = "Select all", tint = Color.White)
                    }
                    HeroIconButton(onClick = { confirm = DeleteAsk.Selected(allEntries.filter { keyOf(it) in selected }) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete selected", tint = Color.White)
                    }
                } else {
                    HeroIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    if (allEntries.isNotEmpty()) {
                        HeroIconButton(onClick = { confirm = DeleteAsk.All(allEntries, state.selectedApp?.let(::labelOf)) }) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Delete all screenshots", tint = Color.White)
                        }
                    }
                }
            } },
        )
        if (!selecting && showAppFilter(state.apps.size, state.selectedApp != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                AppChip("All apps", state.selectedApp == null) { viewModel.select(null) }
                state.apps.forEach { pkg -> AppChip(labelOf(pkg), state.selectedApp == pkg) { viewModel.select(pkg) } }
            }
        }
        if (state.sessions.isEmpty()) {
            CupertinoCard(modifier = Modifier.padding(Spacing.lg)) {
                AnimatedEmpty(
                    anim = Anim.CAMERA,
                    title = "No screenshots yet",
                    body = "They arrive while your child uses an app with screenshots on and Okiddo Kids is up to date. " +
                        "Each one stays on the server for 3 days, so open Okiddo at least that often.",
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
                "${labelOf(packages[shot.file].orEmpty())} · ${dayOf(shot.capturedAtMillis)}, ${timeOf(shot.capturedAtMillis)}"
            },
        )
    }

    confirm?.let { ask ->
        val n = ask.entries.size
        val what = if (n == 1) "1 screenshot" else "$n screenshots"
        ConfirmDialog(
            title = when (ask) {
                is DeleteAsk.All -> if (ask.app != null) "Delete all ${ask.app} screenshots?" else "Delete all screenshots?"
                is DeleteAsk.Visit -> "Delete this visit?"
                is DeleteAsk.Selected -> "Delete $what?"
            },
            message = (if (ask is DeleteAsk.Selected) "" else "$what will be deleted. ") +
                "They're removed from this phone and won't download again. This can't be undone.",
            confirmText = "Delete",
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
