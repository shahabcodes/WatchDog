package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/**
 * The confirm before an answer that changes a rule for good, picked by [request]'s kind:
 * supervised access, lifting set hours, or allowing an install. An ask for a length of time
 * has none: it is answered on its own page ([AskAnswerScreen]). [onDismiss] closes it, and
 * [onAnswered] hears that the parent said yes.
 */
@Composable
internal fun ApproveDialogs(request: TimeRequest, viewModel: AlertsViewModel, onDismiss: () -> Unit, onAnswered: () -> Unit) {
    val req = request
    val onDone = {
        onAnswered()
        onDismiss()
    }
    when (approveFlowFor(req.kind)) {
        ApproveFlow.SUPERVISED -> ApproveSupervisedDialog(
            request = req,
            onApprove = { every -> viewModel.approveSupervised(req, every); onDone() },
            onDismiss = onDismiss,
        )
        ApproveFlow.LIFT_HOURS -> ConfirmDialog(
            title = str(R.string.p_remove_the_set_hours),
            message = liftHoursMessage(req.appLabel),
            confirmText = str(R.string.p_remove_hours),
            onConfirm = { viewModel.liftHours(req); onDone() },
            onDismiss = onDismiss,
        )
        ApproveFlow.ALLOW_INSTALL -> ConfirmDialog(
            title = str(R.string.p_allow_this_install),
            message = allowInstallMessage(req.appLabel, req.phone, req.appPackage),
            confirmText = str(R.string.p_allow),
            onConfirm = { viewModel.allowInstall(req); onDone() },
            onDismiss = onDismiss,
        )
        ApproveFlow.OPTIONS -> Unit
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
            str(R.string.pb_x_will_be_opened_with_screenshots, request.appLabel.ifBlank { str(R.string.p_the_app) }),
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
