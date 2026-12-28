package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton

/**
 * The child's phone in detail: battery, temperature, location health, tracking
 * mode and Shield's permissions. Moved off the dashboard, which they made about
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
    val listState = rememberLazyListState()
    TourScroller(listState)
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(
            title = phoneOf(state.childName).replaceFirstChar { it.uppercase() },
            onBack = onBack,
        ) { ShowMeHowButton(FeatureGuides.PHONE) }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "battery") {
                Box(Modifier.tourTarget("phone.battery")) { DashSection(str(R.string.p_battery)) {
                    BatteryCard(
                        percentNow = state.batteryPercent,
                        charging = state.charging,
                        drainPerHour = state.batteryDrainPerHour,
                        stats = state.batteryStats,
                    )
                } }
            }
            if (state.temperatureTenthsC > 0 || state.batteryStats?.hourly?.any { it.tempTenthsC > 0 } == true) {
                item(key = "temperature") {
                    DashSection(str(R.string.p_temperature)) {
                        TemperatureCard(currentTenthsC = state.temperatureTenthsC, stats = state.batteryStats)
                    }
                }
            }
            item(key = "location") {
                Box(Modifier.tourTarget("phone.location")) { DashSection(str(R.string.p_location_health)) {
                    LocationHealthCard(
                        online = state.online,
                        lastSeenMillis = state.lastSeenMillis,
                        locationTimestampMillis = loc?.timestampMillis ?: 0L,
                        perms = state.permissions,
                        status = locStatus,
                        permissionsShownBelow = state.permissions != null,
                    )
                } }
            }
            item(key = "tracking") {
                Box(Modifier.tourTarget("phone.tracking")) { DashSection(str(R.string.p_location_tracking)) {
                    TrackingCard(mode = trackingMode, onSelect = { viewModel.setTrackingMode(it) })
                } }
            }
            state.permissions?.let { perms ->
                item(key = "permissions") {
                    Box(Modifier.tourTarget("phone.permissions")) { DashSection(str(R.string.p_permissions)) {
                        PermissionsCard(
                            perms,
                            // Shield no longer needs file access for the install guard.
                            showStorage = false,
                            uninstallWanted = uninstallWanted,
                            childName = state.childName,
                            onRequest = { viewModel.requestPermission(it) },
                        )
                    } }
                }
            }
        }
    }
}
