package com.shahaabapps.watchdog.feature.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoDisclosure
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton

/**
 * The Protection editor in a bottom sheet. Unsaved changes ask before the sheet
 * closes, however it is closed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProtectionEditorSheet(
    initial: ProtectionSettings,
    initialAlerts: AlertSettings,
    onClose: () -> Unit,
    onOpenInstallGuard: () -> Unit,
    onSave: (
        uninstallBlocked: Boolean,
        blockNewApps: Boolean,
        newAppsBlocked: Boolean,
        lockSettings: Boolean,
        multiWindowBlock: MultiWindowBlock,
        newPin: String?,
        alerts: AlertSettings,
    ) -> Unit,
) {
    // Unsaved changes: dragging down, tapping outside or Back asks before
    // closing (dragging past the top used to drop a typed PIN silently).
    var protectionDirty by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { value ->
            if (value == SheetValue.Hidden && protectionDirty) {
                askDiscard = true
                false
            } else true
        },
    )
    if (askDiscard) {
        ConfirmDialog(
            title = "Discard changes?",
            message = "Your changes to Protection haven't been saved.",
            confirmText = "Discard",
            cancelText = "Keep editing",
            onConfirm = { askDiscard = false; protectionDirty = false; onClose() },
            onDismiss = { askDiscard = false },
        )
    }
    ModalBottomSheet(
        onDismissRequest = { if (protectionDirty) askDiscard = true else onClose() },
        sheetState = sheetState,
        // Back skipped the check above and dropped the changes.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !protectionDirty),
    ) {
        BackHandler(enabled = protectionDirty) { askDiscard = true }
        TourLayer()
        ProtectionEditor(
            initialAlerts = initialAlerts,
            initial = initial,
            onDirtyChange = { protectionDirty = it },
            onOpenInstallGuard = {
                // Leaving for another screen drops unsaved changes, as closing does.
                if (protectionDirty) askDiscard = true else { onClose(); onOpenInstallGuard() }
            },
            onSave = onSave,
        )
    }
}

@Composable
private fun ProtectionEditor(
    initial: ProtectionSettings,
    initialAlerts: AlertSettings,
    onSave: (
        uninstallBlocked: Boolean,
        blockNewApps: Boolean,
        newAppsBlocked: Boolean,
        lockSettings: Boolean,
        multiWindowBlock: MultiWindowBlock,
        newPin: String?,
        alerts: AlertSettings,
    ) -> Unit,
    onDirtyChange: (Boolean) -> Unit = {},
    /** Installs from outside the Play Store (its own screen), offered with the new-apps choice. */
    onOpenInstallGuard: (() -> Unit)? = null,
) {
    var blocked by remember { mutableStateOf(initial.uninstallBlocked) }
    var lockSettings by remember { mutableStateOf(initial.lockSettings) }
    var alerts by remember { mutableStateOf(initialAlerts) }
    var pin by remember { mutableStateOf("") }
    var blockNewApps by remember { mutableStateOf(initial.blockNewApps) }
    var newAppsBlocked by remember { mutableStateOf(initial.newAppsBlocked) }
    var multiWindowBlock by remember { mutableStateOf(initial.multiWindowBlock) }
    // The stored PIN is hashed, so we can't reveal it — we only know whether one
    // is set. Keep it, or switch to "reset" to enter a new one. With no PIN set
    // yet, start in reset mode so a compliant one must be entered.
    val hasExistingPin = initial.hasPin
    var resetting by remember { mutableStateOf(!hasExistingPin) }
    val pinValid = pin.length in PIN_MIN_LEN..PIN_MAX_LEN && pin.all { it.isDigit() }
    // Save is allowed if protection is off, or a valid PIN is already kept, or a
    // valid new PIN has been entered.
    val canSave = !blocked || (!resetting && hasExistingPin) || (resetting && pinValid)
    val dirty = blocked != initial.uninstallBlocked || lockSettings != initial.lockSettings ||
        alerts != initialAlerts || pin.isNotEmpty() || blockNewApps != initial.blockNewApps ||
        newAppsBlocked != initial.newAppsBlocked || multiWindowBlock != initial.multiWindowBlock
    LaunchedEffect(dirty) { onDirtyChange(dirty) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Protection", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            ShowMeHowButton(FeatureGuides.PROTECTION)
        }
        CupertinoCard(modifier = Modifier.tourTarget("prot.uninstall")) {
            CupertinoListRow(
                title = "Prevent uninstall",
                subtitle = "Shield can't be removed without the PIN",
                showDivider = false,
                trailing = { CupertinoSwitch(checked = blocked, onCheckedChange = { blocked = it }) },
            )
        }
        if (blocked) {
            if (!resetting) {
                // A PIN is already set — offer to reset it rather than revealing it.
                CupertinoCard {
                    CupertinoListRow(
                        title = "Removal PIN",
                        subtitle = "A PIN is set",
                        showDivider = false,
                        trailing = {
                            Text(
                                text = "Reset PIN",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppTheme.colors.accent,
                                modifier = Modifier
                                    .clickable { resetting = true; pin = "" }
                                    .padding(horizontal = Spacing.sm, vertical = 4.dp),
                            )
                        },
                    )
                }
            } else {
                Text("New removal PIN ($PIN_MIN_LEN–$PIN_MAX_LEN digits)", style = MaterialTheme.typography.titleMedium)
                CupertinoTextField(
                    value = pin,
                    onValueChange = { if (it.length <= PIN_MAX_LEN && it.all { c -> c.isDigit() }) pin = it },
                    placeholder = "$PIN_MIN_LEN–$PIN_MAX_LEN digits",
                    keyboardType = KeyboardType.NumberPassword,
                    // Masked: a child looking at this phone mustn't read the PIN.
                    isPassword = true,
                )
                if (pin.isNotEmpty() && !pinValid) {
                    Text(
                        "Enter $PIN_MIN_LEN to $PIN_MAX_LEN digits.",
                        color = AppTheme.colors.destructive,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (hasExistingPin) {
                    Text(
                        text = "Keep current PIN",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppTheme.colors.accent,
                        modifier = Modifier
                            .clickable { resetting = false; pin = "" }
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
        CupertinoCard(modifier = Modifier.tourTarget("prot.lock")) {
            CupertinoListRow(
                title = "Lock Shield's settings",
                subtitle = "Keeps your child out of the phone's Settings pages that switch Shield off " +
                    "(accessibility, usage access, app info). The removal PIN unlocks them on the phone.",
                showDivider = false,
                trailing = { CupertinoSwitch(checked = lockSettings, onCheckedChange = { lockSettings = it }) },
            )
        }
        Text("New apps", style = MaterialTheme.typography.titleMedium)
        CupertinoCard(modifier = Modifier.tourTarget("prot.newApps")) {
            Column {
                val newAppOptions = listOf(
                    Triple(
                        "Block until reviewed",
                        "Newly installed apps stay blocked until you allow them",
                        { blockNewApps = true; newAppsBlocked = true },
                    ),
                    Triple(
                        "Supervise until reviewed",
                        "They work straight away; you get a screenshot about once a minute while one is open, until you review it",
                        { blockNewApps = true; newAppsBlocked = false },
                    ),
                    Triple(
                        "Allow",
                        "They work straight away with no review",
                        { blockNewApps = false },
                    ),
                )
                val selected = when {
                    !blockNewApps -> 2
                    newAppsBlocked -> 0
                    else -> 1
                }
                newAppOptions.forEachIndexed { index, (title, subtitle, choose) ->
                    CupertinoListRow(
                        title = title,
                        subtitle = subtitle,
                        showDivider = index < newAppOptions.lastIndex || onOpenInstallGuard != null,
                        onClick = choose,
                        trailing = {
                            if (index == selected) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = AppTheme.colors.accent)
                            }
                        },
                    )
                }
                // One place for new apps: this used to be a separate dashboard card.
                if (onOpenInstallGuard != null) {
                    CupertinoListRow(
                        title = "Apps from outside the Play Store",
                        subtitle = "Approve or block them before they install",
                        leadingIcon = Icons.Filled.InstallMobile,
                        showDivider = false,
                        onClick = onOpenInstallGuard,
                        trailing = { CupertinoDisclosure() },
                    )
                }
            }
        }
        Box(Modifier.tourTarget("prot.popups")) { MultiWindowBlockPicker(multiWindowBlock) { multiWindowBlock = it } }
        Text("Alerts", style = MaterialTheme.typography.titleMedium)
        CupertinoCard(modifier = Modifier.tourTarget("prot.alerts")) {
            Column {
                AlertRow(
                    "Protection turned off",
                    "App blocking, screen-time tracking or uninstall protection was switched off",
                    alerts.protectionOff,
                ) {
                    alerts = alerts.copy(protectionOff = it)
                }
                AlertRow("Date or time changed", "Someone set the phone's clock by hand", alerts.clockChanged) {
                    alerts = alerts.copy(clockChanged = it)
                }
                AlertRow("Fake GPS", "A fake-location app is feeding made-up positions", alerts.fakeGps) {
                    alerts = alerts.copy(fakeGps = it)
                }
                AlertRow("Travelling", "The phone has been on another time zone for 2 hours", alerts.travel) {
                    alerts = alerts.copy(travel = it)
                }
                AlertRow("Not checking in", "No contact with the phone for 3 hours, and when it's back", alerts.noCheckIn) {
                    alerts = alerts.copy(noCheckIn = it)
                }
                AlertRow("Blocked app attempts", "When your child tries to open a blocked app", alerts.blockedApps, showDivider = false) {
                    alerts = alerts.copy(blockedApps = it)
                }
            }
        }
        if (!canSave) {
            Text(
                "Set a removal PIN of $PIN_MIN_LEN to $PIN_MAX_LEN digits above to save.",
                color = AppTheme.colors.destructive,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        CupertinoPrimaryButton(
            text = "Save",
            enabled = canSave,
            modifier = Modifier.tourTarget("prot.save"),
            onClick = {
                // Only send a new PIN when the parent actually entered one; otherwise
                // keep the stored hash (toggling protection off keeps the PIN).
                val newPin = if (blocked && resetting) pin else null
                onSave(blocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts)
            },
        )
    }
}

/**
 * "Pop-up and split-screen view": one row per choice (title + what it means),
 * with a check on the chosen one, like the map-style list in Settings.
 */
@Composable
private fun MultiWindowBlockPicker(
    value: MultiWindowBlock,
    onSelect: (MultiWindowBlock) -> Unit,
) {
    val options = listOf(
        // "Off — apps can open in a pop-up" read as the opposite of what Off meant.
        Triple(MultiWindowBlock.OFF, "Allow pop-ups",
            "Apps can open in a pop-up, split screen or picture-in-picture."),
        Triple(MultiWindowBlock.FOCUS, "Block during Focus times",
            "During Bedtime and School, any app opened that way is covered and closed."),
        Triple(MultiWindowBlock.ALWAYS, "Always block",
            "Any app opened that way is covered and closed. Calls still work."),
    )
    Column {
        // Same heading style as "New apps" and "Alerts" in this sheet.
        Text(
            "Pop-up and split-screen view",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = Spacing.xs),
        )
        CupertinoCard {
            options.forEachIndexed { index, (option, title, subtitle) ->
                CupertinoListRow(
                    title = title,
                    subtitle = subtitle,
                    showDivider = index < options.lastIndex,
                    onClick = { onSelect(option) },
                    trailing = {
                        if (option == value) {
                            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = AppTheme.colors.accent)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AlertRow(title: String, subtitle: String, checked: Boolean, showDivider: Boolean = true, onChange: (Boolean) -> Unit) {
    CupertinoListRow(
        title = title,
        subtitle = subtitle,
        showDivider = showDivider,
        trailing = { CupertinoSwitch(checked = checked, onCheckedChange = onChange) },
    )
}
