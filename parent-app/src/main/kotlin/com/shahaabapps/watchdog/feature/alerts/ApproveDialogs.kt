package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText

/**
 * The approve step for [request], picked by its kind: supervised access, lifting
 * set hours, allowing an install, or the general options list. [onDone] closes it.
 */
@Composable
internal fun ApproveDialogs(request: TimeRequest, viewModel: AlertsViewModel, onDone: () -> Unit) {
    val req = request
    when (approveFlowFor(req.kind)) {
        ApproveFlow.SUPERVISED -> ApproveSupervisedDialog(
            request = req,
            onApprove = { every -> viewModel.approveSupervised(req, every); onDone() },
            onDismiss = onDone,
        )
        ApproveFlow.LIFT_HOURS -> ConfirmDialog(
            title = str(R.string.p_remove_the_set_hours),
            message = liftHoursMessage(req.appLabel),
            confirmText = str(R.string.p_remove_hours),
            onConfirm = { viewModel.liftHours(req); onDone() },
            onDismiss = onDone,
        )
        ApproveFlow.ALLOW_INSTALL -> ConfirmDialog(
            title = str(R.string.p_allow_this_install),
            message = allowInstallMessage(req.appLabel, req.phone, req.appPackage),
            confirmText = str(R.string.p_allow),
            onConfirm = { viewModel.allowInstall(req); onDone() },
            onDismiss = onDone,
        )
        ApproveFlow.OPTIONS -> ApproveRequestDialog(
            request = req,
            onApprove = { grantUntil -> viewModel.respond(req.id, true, grantUntil); onDone() },
            onAlways = { viewModel.approveAlways(req); onDone() },
            onSupervised = { every -> viewModel.approveSupervised(req, every); onDone() },
            onDismiss = onDone,
        )
    }
}

/** Approving supervised access: the app becomes Supervised; pick how often to capture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApproveSupervisedDialog(
    request: TimeRequest,
    onApprove: (watchEverySeconds: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var every by remember { mutableIntStateOf(DEFAULT_WATCH_EVERY_SECONDS) }
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_allow_it_with_screenshots),
        icon = Icons.Filled.CheckCircle,
        confirmText = str(R.string.p_allow_with_screenshots),
        onConfirm = { onApprove(every) },
    ) {
        Text(
            "${request.appLabel.ifBlank { "The app" }} will be opened with screenshots: you get " +
                "screenshots of it while it's in use. You can change this in Apps any time.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        Spacer(Modifier.height(Spacing.md))
        EveryChips(every) { every = it }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EveryChips(every: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        WATCH_EVERY_OPTIONS.forEach { (s, label) ->
            FilterChip(selected = every == s, onClick = { onPick(s) }, label = { Text(label) })
        }
    }
}

/**
 * Approve options, as one list: a few lengths of time, until a clock time,
 * and (for an app that's blocked or new) Always or Supervised. Produces an
 * absolute wall-clock end the child enforces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApproveRequestDialog(
    request: TimeRequest,
    onApprove: (grantUntilMillis: Long) -> Unit,
    onAlways: () -> Unit,
    onSupervised: (watchEverySeconds: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    // An ask to unlock a blocked (or new) app can also be allowed for good, or
    // allowed with screenshots, instead of for a while.
    val lasting = canApproveForGood(request.kind, request.appPackage)
    val asked = request.minutes.takeIf { it > 0 }
    val durations = approveDurations(request.minutes)
    var choice by remember { mutableStateOf(defaultGrant(request.kind, request.minutes)) }
    var every by remember { mutableIntStateOf(DEFAULT_WATCH_EVERY_SECONDS) }
    var untilMinute by remember { mutableStateOf<Int?>(null) }
    var pickTime by remember { mutableStateOf(false) }

    AppDialog(
        onDismiss = onDismiss,
        title = if (lasting) str(R.string.p_how_should_it_be_allowed) else str(R.string.p_allow_for_how_long),
        confirmText = approveConfirmText(choice),
        confirmEnabled = choice != Grant.Until || untilMinute != null,
        onConfirm = {
            when (val c = choice) {
                is Grant.For -> onApprove(System.currentTimeMillis() + c.minutes * 60_000L)
                Grant.Until -> untilMinute?.let { onApprove(minuteOfDayToFutureMillis(it)) }
                Grant.Always -> onAlways()
                Grant.Supervised -> onSupervised(every)
            }
        },
    ) {
        Text(
            "${LocalAsker.current} ${AskText.asks(request.kind, request.appLabel, request.minutes)}.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        Spacer(Modifier.height(Spacing.sm))
        Column(
            modifier = Modifier
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            durations.forEach { m ->
                OptionRow(
                    label = if (lasting) str(R.string.p_for_x, AskText.duration(m)) else AskText.duration(m),
                    detail = if (m == asked) str(R.string.p_what_they_asked_for) else null,
                    selected = choice == Grant.For(m),
                ) { choice = Grant.For(m) }
            }
            OptionRow(
                label = untilMinute?.let { str(R.string.p_until_x, clockLabel(it)) } ?: str(R.string.p_until_a_time),
                detail = if (untilMinute != null && choice == Grant.Until) str(R.string.p_tap_to_change_the_time) else null,
                selected = choice == Grant.Until,
            ) {
                if (choice == Grant.Until || untilMinute == null) pickTime = true
                choice = Grant.Until
            }
            if (lasting) {
                OptionRow(
                    label = str(R.string.p_always),
                    detail = str(R.string.p_opened_for_good_no_screenshots_any),
                    selected = choice == Grant.Always,
                ) { choice = Grant.Always }
                OptionRow(
                    label = str(R.string.p_with_screenshots),
                    detail = str(R.string.p_opened_and_you_get_screenshots),
                    selected = choice == Grant.Supervised,
                ) { choice = Grant.Supervised }
                if (choice == Grant.Supervised) {
                    Box(Modifier.padding(start = 40.dp)) { EveryChips(every) { every = it } }
                }
            }
        }
    }

    if (pickTime) {
        val initial = untilMinute ?: minuteOfDayInAnHour()
        val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = false)
        AppDialog(
            onDismiss = { pickTime = false },
            title = str(R.string.p_available_until),
            confirmText = str(R.string.p_set),
            onConfirm = { untilMinute = state.hour * 60 + state.minute; pickTime = false },
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        }
    }
}

/** One choice in the approve list: a radio, its label and an optional line under it. */
@Composable
private fun OptionRow(label: String, detail: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(start = 4.dp, end = 12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}
