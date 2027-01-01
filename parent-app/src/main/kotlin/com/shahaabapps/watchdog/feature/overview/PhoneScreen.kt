package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.feature.kids.kindOfModel

/**
 * The child's phone in detail: battery and temperature side by side, the day's
 * battery as a line, location, what Okiddo Kids may do and what could switch it off. Moved off the dashboard, which they made about
 * seven screens long. Reached from the dashboard's phone row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneScreen(
    onBack: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val trackingMode by viewModel.trackingMode.collectAsStateWithLifecycle()
    val uninstallWanted by viewModel.uninstallProtectionWanted.collectAsStateWithLifecycle()
    val loc by viewModel.childLocation.collectAsStateWithLifecycle()
    val locStatus by viewModel.locationStatus.collectAsStateWithLifecycle()
    val kind = state.permissions?.deviceKind ?: kindOfModel(state.deviceModel)
    // A computer has no place to send and no battery worth a page.
    val computer = kind == DeviceKind.COMPUTER
    val listState = rememberLazyListState()
    TourScroller(listState)
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(
            title = phoneOf(state.childName, kind)
                .replaceFirstChar { it.uppercase() },
            onBack = onBack,
        ) { ShowMeHowButton(FeatureGuides.PHONE) }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.lg, end = Spacing.lg, top = 6.dp, bottom = 48.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (!computer) item(key = "battery") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).tourTarget("phone.battery"),
                ) {
                    val tile = Modifier.weight(1f).fillMaxHeight()
                    BatteryCard(
                        percentNow = state.batteryPercent,
                        charging = state.charging,
                        drainPerHour = state.batteryDrainPerHour,
                        stats = state.batteryStats,
                        modifier = tile,
                    )
                    TemperatureCard(currentTenthsC = state.temperatureTenthsC, stats = state.batteryStats, modifier = tile)
                }
            }
            state.batteryStats?.hourly?.takeIf { it.size > 1 && !computer }?.let { hourly ->
                item(key = "chart") { BatteryChart(hourly) }
            }
            if (!computer) item(key = "location") {
                PhoneSection(str(R.string.p_location), Modifier.tourTarget("phone.location")) {
                    LocationHealthNotes(
                        online = state.online,
                        lastSeenMillis = state.lastSeenMillis,
                        locationTimestampMillis = loc?.timestampMillis ?: 0L,
                        perms = state.permissions,
                        status = locStatus,
                    )
                    TrackingCard(
                        mode = trackingMode,
                        onSelect = { viewModel.setTrackingMode(it) },
                        modifier = Modifier.padding(top = 4.dp).tourTarget("phone.tracking"),
                    )
                }
            }
            state.permissions?.let { perms ->
                item(key = "permissions") {
                    PhoneSection(str(R.string.px_what_okiddo_kids_may_do_on_it), Modifier.tourTarget("phone.permissions")) {
                        PermissionsCard(
                            perms,
                            // Shield no longer needs file access for the install guard.
                            showStorage = false,
                            uninstallWanted = uninstallWanted,
                            childName = state.childName,
                            onRequest = { viewModel.requestPermission(it) },
                        )
                    }
                }
                item(key = "risks") {
                    PhoneSection(str(R.string.px_things_that_could_switch_it_off)) { RisksCard(perms) }
                }
            }
        }
    }
}
