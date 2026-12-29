package com.shahaabapps.shield.feature.rules

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.Geofence
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

// The Rules screen's cards, each drawn only from a section that has loaded
// (RulesContent shows "Loading…" in its place until then).

@Composable
internal fun NewAppsCard(protection: ProtectionSettings) {
    val newApps = newAppsChoice(protection)
    CupertinoCard {
        Choice(
            str(R.string.kx_block_until_reviewed),
            str(R.string.kx_newly_installed_apps_stay_blocked),
            newApps == 0,
            divider = true,
        )
        Choice(
            str(R.string.kx_supervise_until_reviewed),
            str(R.string.kx_they_work_with_a_screenshot_every_minute),
            newApps == 1,
            divider = true,
        )
        Choice(str(R.string.k_allow), str(R.string.kx_they_work_with_no_review), newApps == 2, divider = false)
    }
}

@Composable
internal fun MultiWindowCard(mw: MultiWindowBlock) {
    CupertinoCard {
        Choice(str(R.string.kx_off), str(R.string.kx_apps_can_open_in_a_popup), mw == MultiWindowBlock.OFF, divider = true)
        Choice(
            str(R.string.kx_during_focus_times),
            str(R.string.kx_only_during_bedtime_and_school),
            mw == MultiWindowBlock.FOCUS,
            divider = true,
        )
        Choice(
            str(R.string.kx_always),
            str(R.string.kx_any_app_opened_that_way_always),
            mw == MultiWindowBlock.ALWAYS,
            divider = false,
        )
    }
}

@Composable
internal fun ProtectionCard(protection: ProtectionSettings) {
    CupertinoCard {
        Locked(
            str(R.string.kx_prevent_uninstall),
            str(R.string.kx_cant_be_removed_without_pin),
            protection.uninstallBlocked,
            divider = true,
        )
        Locked(
            str(R.string.kx_lock_okiddo_kids_settings),
            str(R.string.kx_keeps_the_settings_pages_closed),
            protection.lockSettings,
            divider = false,
        )
    }
}

@Composable
internal fun InstallGuardSections(guard: InstallGuard, s: RulesState) {
    fun label(pkg: String) = s.appLabels[pkg] ?: pkg
    CupertinoCard {
        Locked(
            str(R.string.kx_check_apps_from_outside),
            str(R.string.kx_apps_from_somewhere_else_are_checked),
            guard.enabled,
            divider = guard.enabled,
        )
        if (guard.enabled) {
            Locked(
                str(R.string.kx_allow_only_picked_apps),
                str(R.string.kx_only_picked_apps_can_be_installed),
                guard.allowlist,
                divider = false,
            )
        }
    }
    if (!guard.enabled) return
    Section(if (guard.allowlist) str(R.string.kx_allowed_to_install) else str(R.string.kx_blocked_from_installing))
    if (guard.packages.isEmpty()) {
        Note(if (guard.allowlist) str(R.string.kx_none_yet_so_no_app_can_be_installed) else str(R.string.kx_none_yet))
        return
    }
    CupertinoCard {
        val pkgs = guard.packages.sortedBy { label(it).lowercase() }
        pkgs.forEachIndexed { i, pkg ->
            CupertinoListRow(
                title = label(pkg),
                subtitle = pkg.takeIf { s.appLabels[it] != null },
                showDivider = i < pkgs.lastIndex,
                trailing = { AppIcon(base64 = s.appIcons[pkg], label = label(pkg), size = 32.dp) },
            )
        }
    }
}

@Composable
internal fun PlacesList(places: List<Geofence>) {
    if (places.isEmpty()) {
        Note(str(R.string.kx_your_parent_hasnt_saved_any_places))
        return
    }
    CupertinoCard {
        places.forEachIndexed { i, place ->
            CupertinoListRow(
                title = place.name.ifBlank { str(R.string.kx_place) },
                subtitle = placeDetail(place.active, place.trigger),
                leadingIcon = placeIcon(place.icon),
                showDivider = i < places.lastIndex,
            )
        }
    }
}

@Composable
internal fun TrackingCard(tracking: TrackingMode) {
    CupertinoCard {
        Choice(
            str(R.string.kx_saver),
            str(R.string.kx_lowest_battery_use),
            tracking == TrackingMode.SAVER,
            divider = true,
        )
        Choice(
            str(R.string.kx_balanced),
            str(R.string.kx_precise_while_moving),
            tracking == TrackingMode.ADAPTIVE,
            divider = true,
        )
        Choice(str(R.string.kx_high), str(R.string.kx_most_precise_everywhere), tracking == TrackingMode.HIGH, divider = false)
    }
}

@Composable
internal fun AlertsCard(a: AlertSettings) {
    CupertinoCard {
        Locked(
            str(R.string.kx_protection_turned_off),
            str(R.string.kx_blocking_tracking_or_uninstall_off),
            a.protectionOff,
            divider = true,
        )
        Locked(str(R.string.kx_date_or_time_changed), str(R.string.kx_the_clock_was_set_by_hand), a.clockChanged, divider = true)
        Locked(str(R.string.kx_fake_gps), str(R.string.kx_a_fake_location_app_is_feeding), a.fakeGps, divider = true)
        Locked(str(R.string.kx_travelling), str(R.string.kx_on_another_time_zone_for_2_hours), a.travel, divider = true)
        Locked(str(R.string.kx_not_checking_in), str(R.string.kx_no_contact_for_3_hours), a.noCheckIn, divider = true)
        Locked(str(R.string.kx_blocked_app_attempts), str(R.string.kx_when_you_try_to_open_a_blocked_app), a.blockedApps, divider = false)
    }
}
