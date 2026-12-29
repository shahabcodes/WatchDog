package com.shahaabapps.watchdog.feature.childlocks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.IconEmpty
import java.text.DateFormat
import java.util.Date

/** "Added on the phone": restrictions the child added in Shield, which only a parent removes. */
@Composable
fun ChildLocksScreen(
    onBack: () -> Unit,
    /** The child's name, for the title "Leo's own rules"; without it the page is called "Added on the phone". */
    childName: String? = null,
    viewModel: ChildLocksViewModel = hiltViewModel(),
) {
    val locks by viewModel.locks.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<PhoneLock?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .navigationBarsPadding(),
    ) {
        val title = childName?.let { str(R.string.find_own_rules, it) } ?: str(R.string.p_added_on_the_phone)
        GuardianHeader(title = title, onBack = onBack)
        val list = locks
        if (list == null) {
            LoadingView()
            return@Column
        }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                str(R.string.px_your_child_made_these_on_the_phone),
                style = OkType.body.copy(fontSize = 17.sp, lineHeight = 25.sp),
                color = AppTheme.colors.secondaryLabel,
            )
            if (list.isEmpty()) {
                CupertinoCard {
                    IconEmpty(
                        icon = OkIcons.Edit,
                        title = str(R.string.px_none_yet),
                        body = str(R.string.px_when_your_child_makes_a_rule),
                    )
                }
            } else {
                CupertinoCard {
                    list.forEachIndexed { i, item ->
                        val (title, detail) = LockWords.describe(item.lock)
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
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(AppTheme.colors.soft)
                                        .clickable(role = Role.Button) { removing = item }
                                        .padding(horizontal = 15.dp),
                                ) {
                                    Text(
                                        str(R.string.p_remove),
                                        style = OkType.label.copy(fontSize = 15.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    removing?.let { item ->
        val (title, _) = LockWords.describe(item.lock)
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
