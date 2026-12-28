package com.shahaabapps.watchdog.feature.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton

/**
 * The Protection editor in a bottom sheet. Unsaved changes ask before the sheet
 * closes, however it is closed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProtectionEditorSheet(
    initial: ProtectionSettings?,
    initialAlerts: AlertSettings?,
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
            title = str(R.string.p_discard_changes),
            message = str(R.string.p_your_changes_to_protection_havent),
            confirmText = str(R.string.p_discard),
            cancelText = str(R.string.p_keep_editing),
            onConfirm = { askDiscard = false; protectionDirty = false; onClose() },
            onDismiss = { askDiscard = false },
        )
    }
    ModalBottomSheet(
        onDismissRequest = { if (protectionDirty) askDiscard = true else onClose() },
        sheetState = sheetState,
        // Back skipped the check above and dropped the changes.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !protectionDirty),
        // Fully expanded, the drag handle sat on the status-bar clock.
        modifier = Modifier.statusBarsPadding(),
    ) {
        BackHandler(enabled = protectionDirty) { askDiscard = true }
        TourLayer()
        // Not read yet: nothing to edit. The editor starts from what it is first
        // given, so it is only built from the real settings.
        if (initial == null || initialAlerts == null) {
            LoadingView(label = str(R.string.p_loading_the_settings))
            return@ModalBottomSheet
        }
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
            Text(str(R.string.p_protection), style = OkType.sheetTitle, modifier = Modifier.weight(1f).semantics { heading() })
            ShowMeHowButton(FeatureGuides.PROTECTION)
        }
        CupertinoCard(modifier = Modifier.tourTarget("prot.uninstall")) {
            CupertinoListRow(
                title = str(R.string.p_prevent_uninstall),
                subtitle = str(R.string.p_okiddo_kids_cant_be_removed),
                showDivider = false,
                trailing = { CupertinoSwitch(checked = blocked, onCheckedChange = { blocked = it }) },
            )
        }
        if (blocked) {
            if (!resetting) {
                // A PIN is already set — offer to reset it rather than revealing it.
                CupertinoCard {
                    CupertinoListRow(
                        title = str(R.string.p_removal_pin),
                        subtitle = str(R.string.p_a_pin_is_set),
                        showDivider = false,
                        trailing = {
                            Text(
                                text = str(R.string.p_reset_pin),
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
                Text(str(R.string.p_new_removal_pin_x_x_digits, PIN_MIN_LEN, PIN_MAX_LEN), style = MaterialTheme.typography.titleMedium)
                CupertinoTextField(
                    value = pin,
                    onValueChange = { if (it.length <= PIN_MAX_LEN && it.all { c -> c.isDigit() }) pin = it },
                    placeholder = str(R.string.p_x_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                    keyboardType = KeyboardType.NumberPassword,
                    // Masked: a child looking at this phone mustn't read the PIN.
                    isPassword = true,
                )
                if (pin.isNotEmpty() && !pinValid) {
                    Text(
                        str(R.string.p_enter_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                        color = AppTheme.colors.destructive,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (hasExistingPin) {
                    Text(
                        text = str(R.string.p_keep_current_pin),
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
                title = str(R.string.p_lock_okiddo_kids_settings),
                subtitle = str(R.string.p_keeps_your_child_out_of_the_phones),
                showDivider = false,
                trailing = { CupertinoSwitch(checked = lockSettings, onCheckedChange = { lockSettings = it }) },
            )
        }
        Text(str(R.string.p_new_apps), style = MaterialTheme.typography.titleMedium)
        CupertinoCard(modifier = Modifier.tourTarget("prot.newApps")) {
            Column {
                val newAppOptions = listOf(
                    Triple(
                        str(R.string.p_block_until_reviewed),
                        str(R.string.p_newly_installed_apps_stay_closed),
                        { blockNewApps = true; newAppsBlocked = true },
                    ),
                    Triple(
                        str(R.string.p_screenshots_until_reviewed),
                        str(R.string.p_they_work_straight_away_you_get_a),
                        { blockNewApps = true; newAppsBlocked = false },
                    ),
                    Triple(
                        str(R.string.p_allow),
                        str(R.string.p_they_work_straight_away_with_no),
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
                        trailing = { OkChoiceDot(index == selected) },
                    )
                }
                // One place for new apps: this used to be a separate dashboard card.
                if (onOpenInstallGuard != null) {
                    CupertinoListRow(
                        title = str(R.string.p_apps_from_outside_the_play_store),
                        subtitle = str(R.string.p_approve_or_block_them_before_they),
                        leadingIcon = Icons.Filled.InstallMobile,
                        showDivider = false,
                        onClick = onOpenInstallGuard,
                        trailing = { CupertinoDisclosure() },
                    )
                }
            }
        }
        Box(Modifier.tourTarget("prot.popups")) { MultiWindowBlockPicker(multiWindowBlock) { multiWindowBlock = it } }
        Text(str(R.string.p_alerts), style = MaterialTheme.typography.titleMedium)
        CupertinoCard(modifier = Modifier.tourTarget("prot.alerts")) {
            Column {
                AlertRow(
                    str(R.string.p_protection_turned_off),
                    str(R.string.p_app_blocking_screen_time_tracking),
                    alerts.protectionOff,
                ) {
                    alerts = alerts.copy(protectionOff = it)
                }
                AlertRow(str(R.string.p_date_or_time_changed), str(R.string.p_someone_set_the_phones_clock_by), alerts.clockChanged) {
                    alerts = alerts.copy(clockChanged = it)
                }
                AlertRow(str(R.string.p_fake_gps), str(R.string.p_a_fake_location_app_is_feeding), alerts.fakeGps) {
                    alerts = alerts.copy(fakeGps = it)
                }
                AlertRow(str(R.string.p_travelling), str(R.string.p_the_phone_has_been_on_another_time), alerts.travel) {
                    alerts = alerts.copy(travel = it)
                }
                AlertRow(str(R.string.p_not_checking_in), str(R.string.p_no_contact_with_the_phone_for_3), alerts.noCheckIn) {
                    alerts = alerts.copy(noCheckIn = it)
                }
                AlertRow(str(R.string.p_closed_app_attempts), str(
                    R.string.p_when_your_child_tries_to_open_a,
                ), alerts.blockedApps, showDivider = false) {
                    alerts = alerts.copy(blockedApps = it)
                }
            }
        }
        if (!canSave) {
            Text(
                str(R.string.p_set_a_removal_pin_of_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                color = AppTheme.colors.destructive,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        CupertinoPrimaryButton(
            text = str(R.string.p_save),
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
