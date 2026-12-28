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

// The Rules screen's cards, each drawn only from a section that has loaded
// (RulesContent shows "Loading…" in its place until then).

@Composable
internal fun NewAppsCard(protection: ProtectionSettings) {
    val newApps = newAppsChoice(protection)
    CupertinoCard {
        Choice(
            "Block until reviewed",
            "Newly installed apps stay blocked until your parent allows them",
            newApps == 0,
            divider = true,
        )
        Choice(
            "Supervise until reviewed",
            "They work straight away, with a screenshot every minute, until your parent reviews them",
            newApps == 1,
            divider = true,
        )
        Choice("Allow", "They work straight away with no review", newApps == 2, divider = false)
    }
}

@Composable
internal fun MultiWindowCard(mw: MultiWindowBlock) {
    CupertinoCard {
        Choice("Off", "Apps can open in a pop-up, split screen or picture-in-picture.", mw == MultiWindowBlock.OFF, divider = true)
        Choice(
            "During focus times",
            "Only during Bedtime and School, any app opened that way is covered and closed.",
            mw == MultiWindowBlock.FOCUS,
            divider = true,
        )
        Choice(
            "Always",
            "Any app opened that way is always covered and closed. Calls still work.",
            mw == MultiWindowBlock.ALWAYS,
            divider = false,
        )
    }
}

@Composable
internal fun ProtectionCard(protection: ProtectionSettings) {
    CupertinoCard {
        Locked(
            "Prevent uninstall",
            "Okiddo Kids can't be removed without your parent's PIN",
            protection.uninstallBlocked,
            divider = true,
        )
        Locked(
            "Lock Okiddo Kids' settings",
            "Keeps the phone's Settings pages that switch Okiddo Kids off (accessibility, usage access, app info) closed",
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
            "Check apps from outside the Play Store",
            "Apps installed or updated from somewhere else are checked first",
            guard.enabled,
            divider = guard.enabled,
        )
        if (guard.enabled) {
            Locked(
                "Allow only picked apps",
                "Only the apps your parent picked can be installed from outside the Play Store",
                guard.allowlist,
                divider = false,
            )
        }
    }
    if (!guard.enabled) return
    Section(if (guard.allowlist) "Allowed to install" else "Blocked from installing")
    if (guard.packages.isEmpty()) {
        Note(if (guard.allowlist) "None yet, so no app from outside the Play Store can be installed." else "None yet.")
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
        Note("Your parent hasn't saved any places.")
        return
    }
    CupertinoCard {
        places.forEachIndexed { i, place ->
            CupertinoListRow(
                title = place.name.ifBlank { "Place" },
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
            "Saver",
            "Lowest battery use. The path is less precise, especially while travelling.",
            tracking == TrackingMode.SAVER,
            divider = true,
        )
        Choice(
            "Balanced",
            "Precise while moving, light on battery when still.",
            tracking == TrackingMode.ADAPTIVE,
            divider = true,
        )
        Choice("High", "Most precise everywhere. Uses the most battery.", tracking == TrackingMode.HIGH, divider = false)
    }
}

@Composable
internal fun AlertsCard(a: AlertSettings) {
    CupertinoCard {
        Locked(
            "Protection turned off",
            "App blocking, screen-time tracking or uninstall protection was switched off",
            a.protectionOff,
            divider = true,
        )
        Locked("Date or time changed", "The phone's clock was set by hand", a.clockChanged, divider = true)
        Locked("Fake GPS", "A fake-location app is feeding made-up positions", a.fakeGps, divider = true)
        Locked("Travelling", "The phone has been on another time zone for 2 hours", a.travel, divider = true)
        Locked("Not checking in", "No contact with the phone for 3 hours, and when it's back", a.noCheckIn, divider = true)
        Locked("Blocked app attempts", "When you try to open a blocked app", a.blockedApps, divider = false)
    }
}
