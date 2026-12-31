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
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.sheetRise
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.GreyNote
import com.shahaabapps.watchdog.feature.focus.HueBlue
import com.shahaabapps.watchdog.feature.focus.HueCoral
import com.shahaabapps.watchdog.feature.focus.OpenRow
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.RulesSubPage
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton

/**
 * One part of Protection, shown alone in its own sheet or page. Without a part,
 * a sheet shows all of it (the guide walks through that). The PIN sheet has a
 * Save button; the two choices and the alerts save each tap at once.
 */
internal enum class ProtectionPart {
    Pin, NewApps, Popups, Alerts;

    /** True for a part with no draft: a tap is sent as it is made. */
    val atOnce: Boolean get() = this != Pin
}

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
    /** Said under the sheet's name when it is for every child at once ("For both children. One PIN for each phone."). */
    whose: String? = null,
) {
    if (part == ProtectionPart.NewApps || part == ProtectionPart.Popups) {
        ChoiceSheet(part, initial, initialAlerts, onClose, onSave)
        return
    }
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
        modifier = Modifier.statusBarsPadding().sheetRise(),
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
                whose = whose,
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

/** The sheet of one choice, new apps or pop-ups. A tap is sent as it is made, so there is nothing to ask about on the way out. */
@Composable
private fun ChoiceSheet(
    part: ProtectionPart,
    initial: ProtectionSettings?,
    initialAlerts: AlertSettings?,
    onClose: () -> Unit,
    onSave: ProtectionSave,
) {
    val title = if (part == ProtectionPart.NewApps) R.string.px_when_a_new_app_is_installed else R.string.px_pop_ups_and_split_screen
    OkSheet(title = str(title), onDismiss = onClose) {
        // Not read yet: no choice is drawn, so none looks chosen before its time.
        if (initial == null || initialAlerts == null) {
            LoadingView(label = str(R.string.p_loading_the_settings))
        } else {
            ProtectionEditor(part = part, initial = initial, initialAlerts = initialAlerts, onSave = onSave)
        }
    }
}

/**
 * "Tell me when" as a page with a back arrow: the six alerts of the Protection
 * editor. Each switch is sent as it is turned, by the same save as the sheet's,
 * so there is nothing to keep or drop on the way out.
 */
@Composable
internal fun ProtectionAlertsPage(
    initial: ProtectionSettings?,
    initialAlerts: AlertSettings?,
    childName: String,
    onClose: () -> Unit,
    onSave: ProtectionSave,
    /** Said under "For …" when the page is for every child at once and their alerts are not the same. */
    note: String? = null,
) {
    RulesSubPage(title = str(R.string.find_tell_me_when), onBack = onClose) {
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
        if (note != null) Text(note, style = OkType.small, color = AppTheme.colors.secondaryLabel)
        ProtectionEditor(part = ProtectionPart.Alerts, initialAlerts = initialAlerts, initial = initial, onSave = onSave)
        // A parent added or removed is told to every parent whatever is chosen here.
        GreyNote(OkIcons.Users, HueCoral, str(R.string.qr_changes_to_the_family_always_reach))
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
    whose: String? = null,
) {
    // The PIN sheet is for a PIN that will be needed: it opens with the switch on,
    // from "Change the PIN" and from turning the switch on with no PIN set yet.
    val startBlocked = initial.uninstallBlocked || part == ProtectionPart.Pin
    var blocked by remember { mutableStateOf(startBlocked) }
    var lockSettings by remember { mutableStateOf(initial.lockSettings) }
    var alerts by remember { mutableStateOf(initialAlerts) }
    var pin by remember { mutableStateOf("") }
    // Typed a second time, so a slip of the finger is not saved as a PIN nobody knows.
    var pinAgain by remember { mutableStateOf("") }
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
    val canSave = !blocked || (!resetting && hasExistingPin) || (resetting && pinValid && pin == pinAgain)
    val atOnce = part?.atOnce == true
    val dirty = blocked != startBlocked || lockSettings != initial.lockSettings ||
        alerts != initialAlerts || pin.isNotEmpty() || pinAgain.isNotEmpty() || blockNewApps != initial.blockNewApps ||
        newAppsBlocked != initial.newAppsBlocked || multiWindowBlock != initial.multiWindowBlock
    // A part that saves each tap has no draft, so nothing to ask about on the way out.
    LaunchedEffect(dirty, atOnce) { onDirtyChange(dirty && !atOnce) }
    // On the alerts page the switches follow what is really saved: if a save did not go through, the switch goes back.
    if (part == ProtectionPart.Alerts) LaunchedEffect(initialAlerts) { alerts = initialAlerts }
    // One tap of a part that saves at once: only that part changes; the rest, and the PIN, stay as they are saved.
    val saveNow: (Boolean, Boolean, MultiWindowBlock, AlertSettings) -> Unit = { block, closed, windows, tell ->
        onSave(initial.uninstallBlocked, block, closed, initial.lockSettings, windows, null, tell)
    }
    val all = part == null
    // The PIN is typed in its own sheet, or under the switch that needs it.
    val showPin = part == ProtectionPart.Pin || (all && blocked && resetting)

    PartHeading(part, whose)
    if (all) {
        KeepRows(blocked, lockSettings, onBlocked = { blocked = it }, onLock = { lockSettings = it }) {
            if (blocked && !resetting) {
                // A PIN is already set — offer to change it rather than revealing it.
                RuleDivider()
                OpenRow(
                    icon = OkIcons.Refresh,
                    hue = HueBlue,
                    title = str(R.string.px_change_the_pin),
                    subtitle = str(R.string.px_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                    onClick = { resetting = true; pin = ""; pinAgain = "" },
                )
            }
        }
    }
    if (showPin) {
        val digits: (String) -> Boolean = { it.length <= PIN_MAX_LEN && it.all { c -> c.isDigit() } }
        PinFields(pin, pinAgain, pinValid, onPin = { if (digits(it)) pin = it }, onAgain = { if (digits(it)) pinAgain = it })
        // In the PIN sheet, closing the sheet is what keeps the PIN there is.
        if (hasExistingPin && part != ProtectionPart.Pin) {
            Text(
                text = str(R.string.p_keep_current_pin),
                style = OkType.label,
                color = AppTheme.colors.accent,
                modifier = Modifier
                    .clickable(role = Role.Button) { resetting = false; pin = ""; pinAgain = "" }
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
            onChoose = { block, closed ->
                blockNewApps = block
                if (block) newAppsBlocked = closed
                if (atOnce) saveNow(block, if (block) closed else initial.newAppsBlocked, initial.multiWindowBlock, initialAlerts)
            },
            // One place for new apps in the full sheet; on Rules it is a row of its own.
            onOpenInstallGuard = onOpenInstallGuard.takeIf { all },
            modifier = Modifier.tourTarget("prot.newApps"),
        )
    }
    if (all || part == ProtectionPart.Popups) {
        if (all) SheetPartLabel(str(R.string.px_pop_ups_and_split_screen))
        MultiWindowBlockPicker(multiWindowBlock, Modifier.tourTarget("prot.popups")) {
            multiWindowBlock = it
            if (atOnce) saveNow(initial.blockNewApps, initial.newAppsBlocked, it, initialAlerts)
        }
    }
    if (all || part == ProtectionPart.Alerts) {
        if (all) SheetPartLabel(str(R.string.find_tell_me_when))
        AlertSwitches(alerts, Modifier.tourTarget("prot.alerts")) {
            alerts = it
            if (atOnce) saveNow(initial.blockNewApps, initial.newAppsBlocked, initial.multiWindowBlock, it)
        }
    }
    // Nothing more to send: every tap of this part was saved as it was made.
    if (atOnce) return
    // The PIN itself is missing or too short; two PINs that differ are named under the second field.
    // The PIN sheet says what is needed at its top, and under the field while it is typed.
    if (!canSave && !pinValid && part != ProtectionPart.Pin) {
        Text(
            str(R.string.p_set_a_removal_pin_of_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
            color = AppTheme.colors.destructive,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    CupertinoPrimaryButton(
        text = str(if (part == ProtectionPart.Pin) R.string.px_save_the_pin else R.string.p_save),
        enabled = canSave,
        // The plain button of sheets: 54 tall.
        big = false,
        modifier = Modifier.tourTarget("prot.save"),
        onClick = {
            // Only send a new PIN when the parent actually entered one; otherwise
            // keep the stored hash (toggling protection off keeps the PIN).
            val newPin = if (blocked && resetting) pin else null
            onSave(blocked, blockNewApps, newAppsBlocked, lockSettings, multiWindowBlock, newPin, alerts)
        },
    )
}

/** The name at the top of a sheet, and for the PIN sheet what to know about the PIN. The other parts' sheets and page have theirs. */
@Composable
private fun PartHeading(part: ProtectionPart?, whose: String? = null) {
    val title = when (part) {
        null -> str(R.string.p_protection)
        ProtectionPart.Pin -> str(R.string.px_set_a_grown_up_pin)
        ProtectionPart.NewApps, ProtectionPart.Popups, ProtectionPart.Alerts -> return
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
    if (whose != null) Text(whose, style = OkType.body, color = AppTheme.colors.secondaryLabel)
    if (part == ProtectionPart.Pin) {
        Text(
            str(R.string.px_x_to_x_digits_write_it_down, PIN_MIN_LEN, PIN_MAX_LEN),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
        )
    }
}

/** The new PIN, typed twice: each masked field under its name, and what is wrong while it is too short or the two differ. */
@Composable
private fun PinFields(pin: String, again: String, valid: Boolean, onPin: (String) -> Unit, onAgain: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        PinField(str(R.string.px_pin), pin, str(R.string.px_at_least_x_digits, PIN_MIN_LEN), onPin) {
            if (pin.isNotEmpty() && !valid) PinProblem(str(R.string.p_enter_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN))
        }
        PinField(str(R.string.py_rules_pin_again), again, "", onAgain) {
            // Said once the second one is as long as the first, or longer: not at every digit on the way.
            val differs = again.isNotEmpty() && again.length >= pin.length && again != pin
            if (differs) PinProblem(str(R.string.py_rules_the_two_pins_are_not_the_same))
        }
    }
}

/** One masked field under its name, with what is wrong with it below. */
@Composable
private fun PinField(name: String, value: String, placeholder: String, onChange: (String) -> Unit, problem: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        CupertinoTextField(
            value = value,
            onValueChange = onChange,
            placeholder = placeholder,
            keyboardType = KeyboardType.NumberPassword,
            // Masked: a child looking at this phone mustn't read the PIN.
            isPassword = true,
        )
        problem()
    }
}

@Composable
private fun PinProblem(words: String) {
    Text(words, color = AppTheme.colors.destructive, style = MaterialTheme.typography.bodySmall)
}
