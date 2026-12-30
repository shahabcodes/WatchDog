package com.shahaabapps.watchdog.feature.watch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkEmpty
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.screenshot.CaptureState
import com.shahaabapps.watchdog.feature.screenshot.LocalShot
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotViewModel
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotViewer
import java.io.File

internal fun keyOf(e: WatchEntry) = "${e.packageName}/${e.capturedAtMillis}"

/** What the delete dialog is asking about. */
private sealed class DeleteAsk(val entries: List<WatchEntry>) {
    class Selected(entries: List<WatchEntry>) : DeleteAsk(entries)
    class Visit(entries: List<WatchEntry>) : DeleteAsk(entries)
    class All(entries: List<WatchEntry>, val app: String?) : DeleteAsk(entries)
}

/** Which screenshots the page shows. */
private enum class ShotKind { ALL, YOURS, ITSELF }

/** How many screenshots stand side by side in "Taken by you". */
private const val GRID_COLUMNS = 3

/** "See the screen now", and under it how that is going: on its way, or why it failed (tap to try again). */
@Composable
private fun SeeNow(capture: CaptureState, onSee: () -> Unit, onRetry: () -> Unit) {
    Column {
        val working = capture is CaptureState.Working
        OkButton(
            str(if (working) R.string.py_looking_at_the_screen else R.string.py_see_the_screen_now),
            onClick = onSee,
            icon = OkIcons.Camera,
            enabled = !working,
            big = false,
        )
        val error = capture as? CaptureState.Error
        if (error != null) {
            Text(
                error.message + " " + str(R.string.p_tap_to_try_again),
                style = OkType.small,
                color = AppTheme.colors.destructive,
                modifier = Modifier.padding(top = Spacing.sm).clickable(role = Role.Button, onClick = onRetry),
            )
        } else if (capture is CaptureState.Working) {
            val grey = AppTheme.colors.secondaryLabel
            Text(capture.message, style = OkType.small, color = grey, modifier = Modifier.padding(top = Spacing.sm))
        }
    }
}

/** One row of "Taken by you": up to three screenshots, each with its time under it. */
@Composable
private fun MineRow(shots: List<LocalShot>, onOpen: (LocalShot) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        shots.forEach { shot ->
            val time = timeOf(shot.capturedAtMillis)
            val day = dayOf(shot.capturedAtMillis)
            Column(Modifier.weight(1f)) {
                AsyncImage(
                    model = shot.file,
                    contentDescription = str(R.string.p_screenshot_from_x, "$day $time"),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(SHOT_RATIO)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppTheme.colors.separator.copy(alpha = 0.3f))
                        .clickable(onClickLabel = str(R.string.pa_open_it)) { onOpen(shot) },
                )
                Text(
                    if (day == str(R.string.p_today)) time else "$day, $time",
                    style = OkType.small.copy(fontSize = 14.5.sp),
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = 7.dp),
                )
            }
        }
        repeat(GRID_COLUMNS - shots.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** A phone's screen, narrow side to long side. */
private const val SHOT_RATIO = 9f / 19.5f

/**
 * Screenshots of supervised apps, grouped by visit, newest first. Long-press a
 * screenshot to select it; then tap others (in any visit) or a visit's checkbox.
 */
@Composable
fun WatchShotsScreen(
    onBack: () -> Unit,
    /** The child's name, for the title "Leo's screen"; without it the page is called "Screenshots". */
    childName: String? = null,
    viewModel: WatchShotsViewModel = hiltViewModel(),
    shotVm: ScreenshotViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The ones the parent asked for with "See the screen now"; the rest were taken while a watched app was open.
    val mine by shotVm.shots.collectAsStateWithLifecycle()
    val capture by shotVm.captureState.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(ShotKind.ALL) }
    var viewingMine by remember { mutableStateOf<Int?>(null) }
    /** The shot open in the viewer, by its file. */
    var viewing by remember { mutableStateOf<File?>(null) }
    // The picture asked for with "See the screen now" opens by itself as soon as it is here.
    val arrived by shotVm.arrived.collectAsStateWithLifecycle()
    LaunchedEffect(arrived, mine) {
        val index = mine.indexOfFirst { it.capturedAtMillis == arrived }
        if (index >= 0) {
            viewingMine = index
            shotVm.arrivedShown()
        }
    }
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
                else -> state.selectedApp?.let(::labelOf)
                    ?: childName?.let { str(R.string.py_x_s_screen, it) }
                    ?: str(R.string.p_screenshots)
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
        val showMine = kind != ShotKind.ITSELF && state.selectedApp == null && mine.isNotEmpty()
        val showVisits = kind != ShotKind.YOURS && state.sessions.isNotEmpty()
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (selecting) {
                item(key = "how") {
                    val grey = AppTheme.colors.secondaryLabel
                    Text(str(R.string.p_tap_screenshots_or_a_visits_box_to), style = OkType.small, color = grey)
                }
            } else {
                item(key = "see") { SeeNow(capture, onSee = shotVm::request, onRetry = { shotVm.clearCaptureState(); shotVm.request() }) }
                item(key = "kinds") {
                    val gap = Arrangement.spacedBy(Spacing.sm)
                    Row(horizontalArrangement = gap, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        AppChip(str(R.string.p_all), kind == ShotKind.ALL && state.selectedApp == null) {
                            kind = ShotKind.ALL
                            viewModel.select(null)
                        }
                        AppChip(str(R.string.py_taken_by_you), kind == ShotKind.YOURS) {
                            kind = ShotKind.YOURS
                            viewModel.select(null)
                        }
                        AppChip(str(R.string.py_taken_by_itself), kind == ShotKind.ITSELF && state.selectedApp == null) {
                            kind = ShotKind.ITSELF
                            viewModel.select(null)
                        }
                        // One chip for each app that has screenshots, after the three kinds.
                        if (showAppFilter(state.apps.size, state.selectedApp != null)) {
                            state.apps.forEach { pkg ->
                                AppChip(labelOf(pkg), state.selectedApp == pkg) {
                                    kind = ShotKind.ITSELF
                                    viewModel.select(pkg)
                                }
                            }
                        }
                    }
                }
            }
            if (showMine && !selecting) {
                items(mine.chunked(GRID_COLUMNS), key = { "mine/${it.first().capturedAtMillis}" }) { row ->
                    MineRow(row) { shot -> viewingMine = mine.indexOf(shot) }
                }
            }
            if (showVisits) {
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
            if (!showMine && !showVisits) {
                item(key = "none") {
                    OkEmpty(str(R.string.py_no_screenshots), body = str(R.string.py_take_one_or_open_an_app_with), icon = OkIcons.Camera)
                }
            }
            item(key = "kept") { KeptNote(Modifier.fillMaxWidth()) }
        }
    }

    viewingMine?.let { start ->
        ScreenshotViewer(
            shots = mine,
            startIndex = start.coerceIn(0, (mine.size - 1).coerceAtLeast(0)),
            onClose = { viewingMine = null },
            onDelete = { shotVm.delete(it) },
        )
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
