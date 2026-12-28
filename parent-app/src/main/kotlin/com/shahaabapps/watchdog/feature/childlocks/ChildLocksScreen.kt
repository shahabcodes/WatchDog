package com.shahaabapps.watchdog.feature.childlocks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import java.text.DateFormat
import java.util.Date

/** "Added on the phone": restrictions the child added in Shield, which only a parent removes. */
@Composable
fun ChildLocksScreen(onBack: () -> Unit, viewModel: ChildLocksViewModel = hiltViewModel()) {
    val locks by viewModel.locks.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<PhoneLock?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .navigationBarsPadding(),
    ) {
        GuardianHeader(title = str(R.string.p_added_on_the_phone), onBack = onBack)
        val list = locks
        if (list == null) {
            LoadingView()
            return@Column
        }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                str(R.string.p_your_child_added_these_in_okiddo),
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
            )
            if (list.isEmpty()) {
                Text(
                    str(R.string.p_nothing_has_been_added_on_the),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(horizontal = Spacing.md),
                )
            } else {
                CupertinoCard {
                    list.forEachIndexed { i, item ->
                        val (title, detail) = ChildLocks.describe(item.lock)
                        val added = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.lock.createdAtMillis))
                        CupertinoListRow(
                            title = title,
                            subtitle = buildString {
                                append(detail)
                                append(str(R.string.p_added_x, added))
                                if (item.phone.isNotBlank()) append(" on ${item.phone}")
                            },
                            leadingIcon = iconFor(item.lock.kind),
                            showDivider = i < list.lastIndex,
                            // A compact button: the shared text button fills its width and
                            // squeezed the row's title and details out of sight.
                            trailing = {
                                TextButton(onClick = { removing = item }) {
                                    Text(str(R.string.p_remove), color = AppTheme.colors.destructive)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    removing?.let { item ->
        val (title, _) = ChildLocks.describe(item.lock)
        ConfirmDialog(
            title = str(R.string.p_remove_x, title),
            message = str(R.string.p_it_stops_applying_on_the_phone),
            confirmText = str(R.string.p_remove),
            onDismiss = { removing = null },
            onConfirm = {
                viewModel.remove(item)
                removing = null
            },
        )
    }
    error?.let { msg ->
        AppDialog(
            onDismiss = viewModel::clearError,
            title = str(R.string.p_not_removed),
            confirmText = "OK",
            onConfirm = viewModel::clearError,
            dismissText = null,
        ) {
            Text(msg, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun iconFor(kind: ChildLockKind): ImageVector = when (kind) {
    ChildLockKind.APP_BLOCK -> Icons.Filled.Block
    ChildLockKind.APP_LIMIT -> Icons.Filled.Timer
    ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS -> Icons.Filled.Schedule
    ChildLockKind.APP_SUPERVISE -> Icons.Filled.Visibility
    ChildLockKind.APP_NO_FLOATING -> Icons.Filled.PictureInPictureAlt
    ChildLockKind.APP_CHECK_PICTURES -> Icons.Filled.ImageSearch
    ChildLockKind.APP_NO_HIDDEN -> Icons.Filled.VisibilityOff
    ChildLockKind.QUIET_TIME -> Icons.Filled.Bedtime
    ChildLockKind.INSTALL_BLOCK, ChildLockKind.INSTALL_ALL -> Icons.Filled.GetApp
    ChildLockKind.PROTECTION -> Icons.Filled.Shield
}
