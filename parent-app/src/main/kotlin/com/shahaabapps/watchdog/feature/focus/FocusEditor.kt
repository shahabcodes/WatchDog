package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR

/** Bedtime 9:00 PM–7:00 AM every day; School 8:00 AM–3:00 PM Mon–Fri. */
private val DEFAULTS = FocusSettings()

/** Bottom-sheet editor body for both focus windows. */
@Composable
fun FocusEditor(
    initial: FocusSettings,
    installedApps: List<InstalledApp>,
    onSave: (FocusSettings) -> Unit,
    zones: ChildZones = ChildZones(),
    childName: String = "",
    onSetZone: (String) -> Unit = {},
    /** Whether there are unsaved edits, so the sheet can ask before closing. */
    onDirtyChange: (Boolean) -> Unit = {},
) {
    var bedtime by remember { mutableStateOf(initial.bedtime) }
    var school by remember { mutableStateOf(initial.school) }
    var confirmLong by remember { mutableStateOf(false) }
    val dirty = bedtime != initial.bedtime || school != initial.school
    LaunchedEffect(dirty) { onDirtyChange(dirty) }
    val save = { onSave(initial.copy(bedtime = bedtime, school = school)) }
    val longOnes = listOfNotNull(
        (str(R.string.p_bedtime) to bedtime).takeIf { isLongWindow(bedtime) },
        (str(R.string.p_school) to school).takeIf { isLongWindow(school) },
    )
    if (confirmLong) {
        val (name, window) = longOnes.firstOrNull() ?: ("" to bedtime)
        LongWindowDialog(name, window, childName, onConfirm = { confirmLong = false; save() }, onDismiss = { confirmLong = false })
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        EditorHeading(childName)
        WindowEditor(
            look = WindowLook(Icons.Filled.Bedtime, BEDTIME_TINT, str(R.string.p_bedtime), R.string.pe_closed_x_to_x),
            window = bedtime,
            defaults = DEFAULTS.bedtime,
            installedApps = installedApps,
            onChange = { bedtime = it },
            modifier = Modifier.tourTarget("focus.bedtime"),
        )
        WindowEditor(
            look = WindowLook(Icons.Filled.School, SCHOOL_TINT, str(R.string.p_school), R.string.pe_school_x_to_x),
            window = school,
            defaults = DEFAULTS.school.copy(days = AppLook.schoolDays()),
            installedApps = installedApps,
            onChange = { school = followWeekend(school, it, AppLook.schoolDays()) },
            modifier = Modifier.tourTarget("focus.school"),
        )
        // Below the schedules: it led the sheet, ahead of what parents came for.
        TimeZoneRow(zones = zones, childName = childName, onSetZone = onSetZone)
        CupertinoPrimaryButton(
            // The button says what saving will do, in words.
            text = saveWords(bedtime, school),
            // A window over ~16 hours (e.g. 12:01 AM to 12:00 AM) blocks the phone
            // nearly all day: ask first.
            onClick = { if (longOnes.isNotEmpty()) confirmLong = true else save() },
            modifier = Modifier.tourTarget("focus.save"),
        )
    }
}

/** The sheet's name with "Show me how", and one line on what these hours do. */
@Composable
private fun EditorHeading(childName: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            str(R.string.p_focus_times),
            style = OkType.sheetTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        ShowMeHowButton(FeatureGuides.FOCUS)
    }
    Text(
        str(R.string.pb_apps_are_closed_on_x_s_phone, childName.ifBlank { str(R.string.pb_your_child) }),
        style = OkType.small,
        color = AppTheme.colors.secondaryLabel,
    )
}

/** Asked before saving a window that closes the phone most of the day. */
@Composable
private fun LongWindowDialog(name: String, window: FocusWindow, childName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = str(R.string.p_block_apps_for_x_hours_a_day, windowMinutes(window) / MINUTES_PER_HOUR),
        message = str(
            R.string.pb_x_runs_from_x_to_x,
            name,
            clock(window.startMinute),
            clock(window.endMinute),
            childName.ifBlank { str(R.string.pb_your_child) },
        ),
        confirmText = str(R.string.p_save_anyway),
        cancelText = str(R.string.p_change_times),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** What the save button says: "Rest from 9:00 PM to 7:00 AM" when only bedtime is on. */
internal fun saveWords(bedtime: FocusWindow, school: FocusWindow): String = when {
    bedtime.enabled && school.enabled -> str(R.string.pe_save_bedtime_and_school)
    bedtime.enabled -> str(R.string.pe_rest_from_x_to_x, clock(bedtime.startMinute), clock(bedtime.endMinute))
    school.enabled -> str(R.string.pe_school_from_x_to_x, clock(school.startMinute), clock(school.endMinute))
    else -> str(R.string.p_save)
}
