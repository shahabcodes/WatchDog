package com.shahaabapps.watchdog.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.moveSchoolTitle
import com.shahaabapps.watchdog.ui.shell.ConfirmSheet
import com.shahaabapps.watchdog.ui.shell.NoticeSheet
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
        ConfirmSheet(
            title = moveSchoolTitle(asked.newWeekend),
            message = str(R.string.pf_this_changes_school_time_for_x, joinNames(asked.names)),
            confirmText = str(R.string.pf_move),
            onConfirm = viewModel::moveSchoolTimes,
            onDismiss = viewModel::leaveSchoolTimes,
            keepText = str(R.string.pf_leave_them),
            danger = false,
        )
    }

    if (failed) {
        NoticeSheet(
            title = str(R.string.settings_weekend),
            message = str(R.string.p_couldnt_save_check_your_connection),
            onDismiss = viewModel::clearWeekendMoveFailed,
        )
    }
}
