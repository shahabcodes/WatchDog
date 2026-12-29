package com.shahaabapps.watchdog.feature.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.moveSchoolTitle
import com.shahaabapps.watchdog.ui.shell.joinNames

/**
 * After the weekend changed: asks whether the school times still on the old
 * school days should move to the new ones, and says so when they could not.
 */
@Composable
internal fun WeekendMoveDialogs(viewModel: SettingsViewModel) {
    val offer by viewModel.weekendOffer.collectAsStateWithLifecycle()
    val failed by viewModel.weekendMoveFailed.collectAsStateWithLifecycle()

    offer?.let { asked ->
        ConfirmDialog(
            title = moveSchoolTitle(asked.newWeekend),
            message = str(R.string.pf_this_changes_school_time_for_x, joinNames(asked.names)),
            confirmText = str(R.string.pf_move),
            onConfirm = viewModel::moveSchoolTimes,
            onDismiss = viewModel::leaveSchoolTimes,
            cancelText = str(R.string.pf_leave_them),
            destructive = false,
        )
    }

    if (failed) {
        AppDialog(
            onDismiss = viewModel::clearWeekendMoveFailed,
            title = str(R.string.settings_weekend),
            dismissText = str(R.string.p_close),
        ) {
            Text(
                str(R.string.p_couldnt_save_check_your_connection),
                textAlign = TextAlign.Center,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}
