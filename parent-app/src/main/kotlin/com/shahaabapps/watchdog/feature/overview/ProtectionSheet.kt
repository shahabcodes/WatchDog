package com.shahaabapps.watchdog.feature.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.HueBlue
import com.shahaabapps.watchdog.feature.focus.OpenRow
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.RulesSubPage
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton

/** One part of Protection, shown alone in its own sheet or page. Without a part, a sheet shows all of it (the guide walks through that). */
internal enum class ProtectionPart { Keep, Pin, NewApps, Popups, Alerts }

/** Everything Save sends, changed or not. [newPin] is null to keep the PIN there is. */
internal typealias ProtectionSave = (
    uninstallBlocked: Boolean,
    blockNewApps: Boolean,
    newAppsBlocked: Boolean,
    lockSettings: Boolean,
    multiWindowBlock: MultiWindowBlock,
    newPin: String?,
    alerts: AlertSettings,
) -> Unit

/** Behind an open sheet the page dims to navy, as behind every sheet of the design. */
private val SHEET_SCRIM = Color(0x8014213D)

/**
 * The Protection editor in a bottom sheet: all of it, or only [part]. Unsaved
 * changes ask before the sheet closes, however it is closed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProtectionEditorSheet(
    initial: ProtectionSettings?,
    initialAlerts: AlertSettings?,
    onClose: () -> Unit,
    onOpenInstallGuard: () -> Unit,
    onSave: ProtectionSave,
    part: ProtectionPart? = null,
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
        DiscardProtection(onDiscard = { askDiscard = false; protectionDirty = false; onClose() }, onKeep = { askDiscard = false })
    }
    ModalBottomSheet(
        onDismissRequest = { if (protectionDirty) askDiscard = true else onClose() },
        sheetState = sheetState,
        // Back skipped the check above and dropped the changes.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !protectionDirty),
        shape = Shapes.sheet,
        containerColor = AppTheme.colors.card,
        scrimColor = SHEET_SCRIM,
        dragHandle = { SheetHandle() },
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(top = 6.dp, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            ProtectionEditor(
                part = part,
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
}

/**
 * "Tell me when" as a page with a back arrow: the six alerts of the Protection
 * editor, saved by the same Save, with the same question before changes are dropped.
 */
@Composable
internal fun ProtectionAlertsPage(
    initial: ProtectionSettings?,
    initialAlerts: AlertSettings?,
    childName: String,
    onClose: () -> Unit,
    onSave: ProtectionSave,
) {
    var dirty by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    if (askDiscard) DiscardProtection(onDiscard = { askDiscard = false; dirty = false; onClose() }, onKeep = { askDiscard = false })
    RulesSubPage(title = str(R.string.find_tell_me_when), onBack = { if (dirty) askDiscard = true else onClose() }) {
        // Not read yet: no switch is drawn, so none is shown off before its time.
        if (initial == null || initialAlerts == null) {
            LoadingView(label = str(R.string.p_loading_the_settings))
            return@RulesSubPage
        }
        Text(
            str(R.string.px_for_x, childName.ifBlank { str(R.string.pb_your_child) }),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
        )
        ProtectionEditor(
            part = ProtectionPart.Alerts,
            initialAlerts = initialAlerts,
            initial = initial,
            onDirtyChange = { dirty = it },
            onSave = onSave,
        )
    }
}

/** Asked before unsaved changes to Protection are dropped. */
@Composable
private fun DiscardProtection(onDiscard: () -> Unit, onKeep: () -> Unit) {
    ConfirmDialog(
        title = str(R.string.p_discard_changes),
        message = str(R.string.p_your_changes_to_protection_havent),
        confirmText = str(R.string.p_discard),
        cancelText = str(R.string.p_keep_editing),
        onConfirm = onDiscard,
        onDismiss = onKeep,
    )
}

/** The grey bar at the top of a sheet. */
@Composable
private fun SheetHandle() {
    Box(
        Modifier
            .padding(top = 10.dp, bottom = 9.dp)
            .size(width = 40.dp, height = 5.dp)
            .clip(CircleShape)
            .background(AppTheme.colors.strongLine),
    )
}

/**
 * The editor's rows, for a column that scrolls. One set of values and one Save
 * for every part: a part only decides which rows are drawn, so what is saved is
 * the same whichever sheet or page it is saved from.
 */
@Composable
private fun ColumnScope.ProtectionEditor(
    part: ProtectionPart?,
    initial: ProtectionSettings,
    initialAlerts: AlertSettings,
    onSave: ProtectionSave,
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
    // yet, start in reset mode so a compliant one must be entered. The PIN sheet
    // is for a new PIN, so it starts there too.
    val hasExistingPin = initial.hasPin
    var resetting by remember { mutableStateOf(!hasExistingPin || part == ProtectionPart.Pin) }
    val pinValid = pin.length in PIN_MIN_LEN..PIN_MAX_LEN && pin.all { it.isDigit() }
    // Save is allowed if protection is off, or a valid PIN is already kept, or a
    // valid new PIN has been entered.
    val canSave = !blocked || (!resetting && hasExistingPin) || (resetting && pinValid)
    val dirty = blocked != initial.uninstallBlocked || lockSettings != initial.lockSettings ||
        alerts != initialAlerts || pin.isNotEmpty() || blockNewApps != initial.blockNewApps ||
        newAppsBlocked != initial.newAppsBlocked || multiWindowBlock != initial.multiWindowBlock
    LaunchedEffect(dirty) { onDirtyChange(dirty) }
    val all = part == null
    val keep = all || part == ProtectionPart.Keep
    // The PIN is typed in its own sheet, or under the switch that needs it.
    val showPin = part == ProtectionPart.Pin || (keep && blocked && resetting)

    PartHeading(part)
    if (keep) {
        KeepRows(blocked, lockSettings, onBlocked = { blocked = it }, onLock = { lockSettings = it }) {
            if (blocked && !resetting) {
                // A PIN is already set — offer to change it rather than revealing it.
                RuleDivider()
                OpenRow(
                    icon = OkIcons.Refresh,
                    hue = HueBlue,
                    title = str(R.string.px_change_the_pin),
                    subtitle = str(R.string.px_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                    onClick = { resetting = true; pin = "" },
                )
            }
        }
    }
    if (showPin) {
        PinField(pin, pinValid) { if (it.length <= PIN_MAX_LEN && it.all { c -> c.isDigit() }) pin = it }
        // In the PIN sheet, closing the sheet is what keeps the PIN there is.
        if (hasExistingPin && part != ProtectionPart.Pin) {
            Text(
                text = str(R.string.p_keep_current_pin),
                style = OkType.label,
                color = AppTheme.colors.accent,
                modifier = Modifier
                    .clickable(role = Role.Button) { resetting = false; pin = "" }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 12.dp),
            )
        }
    }
    if (all || part == ProtectionPart.NewApps) {
        if (all) SheetPartLabel(str(R.string.px_when_a_new_app_is_installed))
        NewAppsPicker(
            blockNewApps = blockNewApps,
            newAppsBlocked = newAppsBlocked,
            onChoose = { block, closed -> blockNewApps = block; if (block) newAppsBlocked = closed },
            // One place for new apps in the full sheet; on Rules it is a row of its own.
            onOpenInstallGuard = onOpenInstallGuard.takeIf { all },
            modifier = Modifier.tourTarget("prot.newApps"),
        )
    }
    if (all || part == ProtectionPart.Popups) {
        if (all) SheetPartLabel(str(R.string.px_pop_ups_and_split_screen))
        MultiWindowBlockPicker(multiWindowBlock, Modifier.tourTarget("prot.popups")) { multiWindowBlock = it }
    }
    if (all || part == ProtectionPart.Alerts) {
        if (all) SheetPartLabel(str(R.string.find_tell_me_when))
        AlertSwitches(alerts, Modifier.tourTarget("prot.alerts")) { alerts = it }
    }
    if (!canSave) {
        Text(
            str(R.string.p_set_a_removal_pin_of_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
            color = AppTheme.colors.destructive,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    CupertinoPrimaryButton(
        text = str(if (part == ProtectionPart.Pin) R.string.px_save_the_pin else R.string.p_save),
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

/** The name at the top of a sheet, and for the PIN sheet what to know about the PIN. A page has its name in its header. */
@Composable
private fun PartHeading(part: ProtectionPart?) {
    val title = when (part) {
        null -> str(R.string.p_protection)
        ProtectionPart.Keep -> str(R.string.px_keep_the_app_on_their_phone)
        ProtectionPart.Pin -> str(R.string.px_set_a_grown_up_pin)
        ProtectionPart.NewApps -> str(R.string.px_when_a_new_app_is_installed)
        ProtectionPart.Popups -> str(R.string.px_pop_ups_and_split_screen)
        ProtectionPart.Alerts -> return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = OkType.sheetTitle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (part == null) ShowMeHowButton(FeatureGuides.PROTECTION)
    }
    if (part == ProtectionPart.Pin) {
        Text(
            str(R.string.px_x_to_x_digits_write_it_down, PIN_MIN_LEN, PIN_MAX_LEN),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
        )
    }
}

/** The new PIN: its name, the masked field, and what is wrong with it while it is too short. */
@Composable
private fun PinField(pin: String, valid: Boolean, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            str(R.string.px_pin),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        CupertinoTextField(
            value = pin,
            onValueChange = onChange,
            placeholder = str(R.string.px_at_least_x_digits, PIN_MIN_LEN),
            keyboardType = KeyboardType.NumberPassword,
            // Masked: a child looking at this phone mustn't read the PIN.
            isPassword = true,
        )
        if (pin.isNotEmpty() && !valid) {
            Text(
                str(R.string.p_enter_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                color = AppTheme.colors.destructive,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
