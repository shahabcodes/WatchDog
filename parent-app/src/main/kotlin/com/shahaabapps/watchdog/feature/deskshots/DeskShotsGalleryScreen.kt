package com.shahaabapps.watchdog.feature.deskshots

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkEmpty
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.screenshot.LocalShot
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotViewer
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** What the delete dialog is asking about. */
private sealed class DeskDeleteAsk(val entries: List<DeskEntry>) {
    class Session(entries: List<DeskEntry>) : DeskDeleteAsk(entries)
    class All(entries: List<DeskEntry>) : DeskDeleteAsk(entries)
}

/**
 * A child's desktop screenshots, grouped by the stretch of time they were taken
 * in, newest first. Tap one to see it full screen (swipe between them, delete from
 * there); the gear opens the capture settings.
 */
@Composable
fun DeskShotsGalleryScreen(
    onBack: () -> Unit,
    onSettings: () -> Unit,
    /** The child's name, for the title "Leo's screen"; without it the page is called "Screenshots". */
    childName: String? = null,
    viewModel: DeskShotsGalleryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allEntries = remember(state.sessions) { state.sessions.flatMap { it.entries } }
    /** The shot open in the viewer, by its file. */
    var viewing by remember { mutableStateOf<File?>(null) }
    var confirm by remember { mutableStateOf<DeskDeleteAsk?>(null) }

    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(
            title = childName?.let { str(R.string.py_x_s_screen, it) } ?: str(R.string.ds_title),
            onBack = onBack,
        ) {
            if (allEntries.isNotEmpty()) {
                IconButton(onClick = { confirm = DeskDeleteAsk.All(allEntries) }) {
                    Icon(OkIcons.Trash, contentDescription = str(R.string.p_delete_all_screenshots_2), tint = AppTheme.colors.destructive)
                }
            }
            IconButton(onClick = onSettings) {
                Icon(OkIcons.Settings, contentDescription = str(R.string.ds_settings), tint = AppTheme.colors.secondaryLabel)
            }
        }
        if (state.loaded && state.sessions.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                OkEmpty(str(R.string.ds_empty_title), body = str(R.string.ds_empty_body), icon = OkIcons.Camera)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.sessions, key = { it.endMillis }) { session ->
                    DeskSessionCard(
                        session = session,
                        onOpen = { e -> if (e.file != null) viewing = e.file },
                        onDelete = { confirm = DeskDeleteAsk.Session(session.entries) },
                    )
                }
                if (state.sessions.isNotEmpty()) {
                    item(key = "kept") { DeskKeptNote(Modifier.fillMaxWidth()) }
                }
            }
        }
    }

    viewing?.let { file ->
        // Every shot on screen, in screen order (stretches top to bottom, each one's
        // shots oldest first), so swiping carries on into the next stretch.
        val ordered = state.sessions.flatMap { it.entries.asReversed() }.filter { it.file != null }
        val shots = ordered.map { LocalShot(it.file!!, it.capturedAtMillis) }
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
                val day = deskDayOf(shot.capturedAtMillis).takeIf { it != str(R.string.p_today) }
                listOfNotNull(day, deskTimeOf(shot.capturedAtMillis)).joinToString(", ")
            },
        )
    }

    confirm?.let { ask ->
        val n = ask.entries.size
        val what = if (n == 1) str(R.string.pa_t_1_screenshot) else str(R.string.pa_x_screenshots, n)
        ConfirmDialog(
            title = when (ask) {
                is DeskDeleteAsk.All -> str(R.string.p_delete_all_screenshots)
                is DeskDeleteAsk.Session -> str(R.string.p_delete_x_2, what)
            },
            message = str(R.string.p_x_will_be_deleted, what) + str(R.string.p_theyre_removed_from_this_phone_and),
            confirmText = str(R.string.p_delete),
            destructive = true,
            onConfirm = {
                viewModel.delete(ask.entries)
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
private fun DeskSessionCard(session: DeskSession, onOpen: (DeskEntry) -> Unit, onDelete: () -> Unit) {
    CupertinoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val count = session.entries.size
                Text(
                    deskDayOf(session.startMillis),
                    style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                    maxLines = 1,
                )
                Text(
                    deskTimeOf(session.startMillis) +
                        (if (count > 1) " – ${deskTimeOf(session.endMillis)}" else "") +
                        " · " + if (count == 1) str(R.string.pa_t_1_screenshot) else str(R.string.pa_x_screenshots, count),
                    style = OkType.body.copy(fontSize = 14.sp),
                    color = AppTheme.colors.secondaryLabel,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    OkIcons.Trash,
                    contentDescription = str(R.string.p_delete_selected),
                    tint = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = Spacing.sm),
        ) {
            items(session.entries.size) { i ->
                // Oldest first, left to right, like a timeline.
                val entry = session.entries[session.entries.lastIndex - i]
                DeskThumb(entry = entry, onClick = { onOpen(entry) })
            }
        }
    }
}

@Composable
private fun DeskThumb(entry: DeskEntry, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(186.dp)
                .height(116.dp)
                .clip(shape)
                .background(AppTheme.colors.separator.copy(alpha = 0.3f))
                .clickable(enabled = entry.file != null, onClickLabel = str(R.string.pa_open_it), onClick = onClick),
        ) {
            if (entry.file != null) {
                AsyncImage(
                    model = entry.file,
                    contentDescription = str(R.string.p_screenshot),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(Spacing.sm)) {
                    Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
                    Text(
                        str(R.string.ds_hidden),
                        style = OkType.small,
                        color = AppTheme.colors.secondaryLabel,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        Text(
            deskTimeOf(entry.capturedAtMillis),
            style = OkType.small.copy(fontSize = 14.5.sp),
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** Under the screenshots: where they are kept and for how long. */
@Composable
private fun DeskKeptNote(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(OkIcons.Lock, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
        Text(
            str(R.string.ds_kept_note),
            style = OkType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private val TIME: DateTimeFormatter get() = DateTimeFormatter.ofPattern("h:mm a", AppText.locale())
private val DAY: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE d MMM", AppText.locale())

private fun deskTimeOf(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(TIME)

private fun deskDayOf(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> str(R.string.p_today)
        today.minusDays(1) -> str(R.string.p_yesterday)
        else -> date.format(DAY)
    }
}
