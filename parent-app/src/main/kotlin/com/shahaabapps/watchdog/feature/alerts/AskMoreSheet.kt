package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkChip
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R

/**
 * The other ways to say yes to [request], in a sheet over its page: until a clock time,
 * and (for an app that is closed or new) always, or with screenshots. Nothing is given
 * until the button under the choices is pressed. [onAnswered] hears that it was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoreAnswersSheet(
    request: TimeRequest,
    name: String,
    viewModel: AlertsViewModel,
    onAnswered: () -> Unit,
    onDismiss: () -> Unit,
) {
    // An ask to open a closed (or new) app can also be allowed for good, or with screenshots.
    val lasting = canApproveForGood(request.kind, request.appPackage)
    var choice by remember { mutableStateOf<Grant>(Grant.Until) }
    var every by remember { mutableIntStateOf(DEFAULT_WATCH_EVERY_SECONDS) }
    var untilMinute by remember { mutableStateOf<Int?>(null) }
    var pickTime by remember { mutableStateOf(false) }
    OkSheet(if (lasting) str(R.string.p_how_should_it_be_allowed) else str(R.string.p_allow_for_how_long), onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            ChoiceRow(
                label = untilMinute?.let { str(R.string.p_until_x, clockLabel(it)) } ?: str(R.string.p_until_a_time),
                detail = if (untilMinute != null && choice == Grant.Until) str(R.string.p_tap_to_change_the_time) else null,
                selected = choice == Grant.Until,
            ) {
                if (choice == Grant.Until || untilMinute == null) pickTime = true
                choice = Grant.Until
            }
            if (lasting) {
                ChoiceRow(str(R.string.p_always), str(R.string.p_opened_for_good_no_screenshots_any), choice == Grant.Always) {
                    choice = Grant.Always
                }
                ChoiceRow(str(R.string.p_with_screenshots), str(R.string.p_opened_and_you_get_screenshots), choice == Grant.Supervised) {
                    choice = Grant.Supervised
                }
                if (choice == Grant.Supervised) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WATCH_EVERY_OPTIONS.forEach { (s, label) -> OkChip(label, every == s, { every = s }, onCard = true) }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OkButton(
            approveConfirmText(choice),
            enabled = choice != Grant.Until || untilMinute != null,
            onClick = {
                when (choice) {
                    Grant.Always -> viewModel.approveAlways(request)
                    Grant.Supervised -> viewModel.approveSupervised(request, every)
                    else -> untilMinute?.let { viewModel.approve(request, name, minuteOfDayToFutureMillis(it)) }
                }
                onAnswered()
                onDismiss()
            },
        )
    }
    if (pickTime) UntilTimeDialog(untilMinute, onSet = { untilMinute = it; pickTime = false }, onDismiss = { pickTime = false })
}

/** The clock that picks when a yes ends, starting an hour from now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UntilTimeDialog(untilMinute: Int?, onSet: (Int) -> Unit, onDismiss: () -> Unit) {
    val initial = untilMinute ?: minuteOfDayInAnHour()
    val state = rememberTimePickerState(initialHour = initial / HOUR, initialMinute = initial % HOUR, is24Hour = false)
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_available_until),
        confirmText = str(R.string.p_set),
        onConfirm = { onSet(state.hour * HOUR + state.minute) },
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TimePicker(state = state)
        }
    }
}

/** One way of saying yes: its name, a line under it, and the dot that says it is the chosen one. */
@Composable
private fun ChoiceRow(label: String, detail: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(Shapes.secondButton)
            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.soft)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, style = OkType.label.copy(fontSize = 17.sp, lineHeight = 21.sp), color = MaterialTheme.colorScheme.onSurface)
            if (detail != null) {
                Text(detail, style = OkType.small, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
            }
        }
        OkChoiceDot(selected)
    }
}

private const val HOUR = 60
