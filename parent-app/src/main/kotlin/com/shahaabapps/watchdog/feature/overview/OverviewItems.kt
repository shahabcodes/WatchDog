package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoDisclosure
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.childlocks.PhoneLock
import com.shahaabapps.watchdog.feature.focus.ChildZones
import com.shahaabapps.watchdog.feature.focus.FocusEditor
import com.shahaabapps.watchdog.feature.focus.FocusViewModel

// Dashboard sections and sheets, split out of OverviewScreen.

/** The "Location" section, shown only when the child's location needs the parent's attention. */
@Composable
internal fun LocationHealthSection(viewModel: OverviewViewModel, state: OverviewUiState) {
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
            DashSection("Location") {
                LocationHealthCard(
                    online = state.online,
                    lastSeenMillis = state.lastSeenMillis,
                    locationTimestampMillis = healthLoc?.timestampMillis ?: 0L,
                    perms = state.permissions,
                    status = locStatus,
                )
            }
        }
    }
}

/** Restrictions the child added in Shield (only a parent removes them). */
@Composable
internal fun PhoneLocksSection(added: List<PhoneLock>, onOpenChildLocks: () -> Unit) {
    Box(Modifier.padding(horizontal = Spacing.lg)) {
        DashSection("Added on the phone") {
            CupertinoCard {
                CupertinoListRow(
                    title = addedLocksTitle(added.size),
                    subtitle = addedLocksSubtitle(added.map { ChildLocks.describe(it.lock).first }),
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
                    title = "Phone details",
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
internal fun FocusSheet(focusVm: FocusViewModel, focus: FocusSettings, zones: ChildZones, childName: String, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        TourLayer()
        val focusApps by focusVm.installedApps.collectAsStateWithLifecycle()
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
        )
    }
}
