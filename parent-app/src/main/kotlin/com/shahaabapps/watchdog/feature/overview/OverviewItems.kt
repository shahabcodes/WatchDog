package com.shahaabapps.watchdog.feature.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoDisclosure
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.childlocks.PhoneLock
import com.shahaabapps.watchdog.feature.focus.ChildZones
import com.shahaabapps.watchdog.feature.focus.FocusEditor
import com.shahaabapps.watchdog.feature.focus.FocusViewModel

// Dashboard sections and sheets, split out of OverviewScreen.

/** The "Location" section, shown only when the child's location needs the parent's attention. */
@Composable
internal fun LocationHealthSection(viewModel: OverviewViewModel, state: OverviewUiState, onOpenPhone: () -> Unit) {
    val healthLoc by viewModel.childLocation.collectAsStateWithLifecycle()
    val locStatus by viewModel.locationStatus.collectAsStateWithLifecycle()
    val health = locationHealth(
        state.online,
        state.lastSeenMillis,
        healthLoc?.timestampMillis ?: 0L,
        state.permissions,
        locStatus,
    )
    if (health.needsAttention) {
        Box(Modifier.padding(horizontal = Spacing.lg)) {
            DashSection(str(R.string.p_location)) {
                LocationHealthCard(
                    online = state.online,
                    lastSeenMillis = state.lastSeenMillis,
                    locationTimestampMillis = healthLoc?.timestampMillis ?: 0L,
                    perms = state.permissions,
                    status = locStatus,
                    // One line here; each problem with its fix is on the Phone screen.
                    onOpenDetails = onOpenPhone,
                )
            }
        }
    }
}

/** Restrictions the child added in Shield (only a parent removes them). */
@Composable
internal fun PhoneLocksSection(added: List<PhoneLock>, onOpenChildLocks: () -> Unit) {
    Box(Modifier.padding(horizontal = Spacing.lg)) {
        DashSection(str(R.string.p_added_on_the_phone)) {
            CupertinoCard {
                CupertinoListRow(
                    title = addedLocksTitle(added.size),
                    subtitle = addedLocksSubtitle(added.map { LockWords.describe(it.lock).first }),
                    showDivider = false,
                    onClick = onOpenChildLocks,
                )
            }
        }
    }
}

/**
 * Battery, temperature, tracking mode and permissions live on the Phone screen
 * (they made the dashboard about seven screens long): one row leading there.
 */
@Composable
internal fun PhoneDetailsSection(state: OverviewUiState, trackingMode: TrackingMode, missingPerms: Int, onOpenPhone: () -> Unit) {
    Box(Modifier.padding(horizontal = Spacing.lg).tourTarget("home.phone")) {
        DashSection(phoneOf(state.childName).replaceFirstChar { it.uppercase() }) {
            CupertinoCard {
                CupertinoListRow(
                    title = str(R.string.p_phone_details),
                    subtitle = phoneDetailsSummary(state.batteryPercent, state.charging, trackingMode, missingPerms),
                    leadingIcon = Icons.Filled.PhoneAndroid,
                    showDivider = false,
                    onClick = onOpenPhone,
                    trailing = { CupertinoDisclosure() },
                )
            }
        }
    }
}

/** The Ring sheet: a message, then "Ring now". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RingSheet(onDismiss: () -> Unit, onRing: (message: String) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        RingEditor(onRing = onRing)
    }
}

/** The Focus times sheet: Bedtime and School schedules, and the child's time zone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FocusSheet(focusVm: FocusViewModel, focus: FocusSettings?, zones: ChildZones, childName: String, onDismiss: () -> Unit) {
    // Unsaved changes: Back, dragging down or tapping outside asks first, as the
    // Protection sheet does (they used to be dropped silently).
    var dirty by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { value ->
            if (value == SheetValue.Hidden && dirty) {
                askDiscard = true
                false
            } else {
                true
            }
        },
    )
    if (askDiscard) {
        ConfirmDialog(
            title = str(R.string.p_discard_changes),
            message = str(R.string.p_your_changes_to_focus_times_havent),
            confirmText = str(R.string.p_discard),
            cancelText = str(R.string.p_keep_editing),
            onConfirm = { askDiscard = false; dirty = false; onDismiss() },
            onDismiss = { askDiscard = false },
        )
    }
    ModalBottomSheet(
        onDismissRequest = { if (dirty) askDiscard = true else onDismiss() },
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !dirty),
        // Fully expanded, the drag handle would sit on the status-bar clock.
        modifier = Modifier.statusBarsPadding(),
    ) {
        BackHandler(enabled = dirty) { askDiscard = true }
        TourLayer()
        val focusApps by focusVm.installedApps.collectAsStateWithLifecycle()
        // Not read yet: the editor starts from what it is first given, so it waits for the real times.
        val sealed by focusVm.sealed.collectAsStateWithLifecycle()
        if (sealed) {
            // Shown in place of the editor: saving its defaults would replace the real times.
            Text(
                text = str(R.string.pz_focus_times_cant_be_opened),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            )
            return@ModalBottomSheet
        }
        if (focus == null) {
            LoadingView(label = str(R.string.p_loading_the_focus_times))
            return@ModalBottomSheet
        }
        FocusEditor(
            initial = focus,
            installedApps = focusApps,
            onSave = { settings ->
                focusVm.save(settings)
                onDismiss()
            },
            zones = zones,
            childName = childName,
            onSetZone = focusVm::setZone,
            onDirtyChange = { dirty = it },
        )
    }
}
