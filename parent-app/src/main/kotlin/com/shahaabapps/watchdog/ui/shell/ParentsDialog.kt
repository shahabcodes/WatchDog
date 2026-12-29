package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.firebase.child.ParentInfo
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel

/** Who supervises a child, with a way to ask its phone to remove another parent. */
@Composable
internal fun ParentsDialog(
    state: DashboardViewModel.ParentsDialog,
    myUid: String?,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var confirm by remember { mutableStateOf<ParentInfo?>(null) }
    confirm?.let { p ->
        ConfirmDialog(
            title = p.email.ifBlank { null }?.let { str(R.string.pc_remove_x_q, it) } ?: str(R.string.pc_remove_this_parent),
            message = str(R.string.p_x_s_phone_will_be_asked_to_approve, state.childName, state.childName),
            confirmText = str(R.string.p_ask_to_remove),
            onConfirm = { onRemove(p.uid); confirm = null },
            onDismiss = { confirm = null },
        )
    }
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_parents_of_x, state.childName),
        icon = Icons.Filled.People,
        dismissText = str(R.string.p_close),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val parents = state.parents
            if (parents == null) {
                AppLoader(size = 22.dp)
            } else {
                parents.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                p.email.ifBlank { str(R.string.p_a_parent_account) } + if (p.uid == myUid) " (you)" else "",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (p.uid in state.pendingRemovals) {
                                Text(
                                    str(R.string.p_removal_waiting_for_approval_on_x, state.childName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.colors.secondaryLabel,
                                )
                            }
                        }
                        if (p.uid != myUid && p.uid !in state.pendingRemovals) {
                            TextButton(enabled = !state.busy, onClick = { confirm = p }) {
                                Text(str(R.string.p_remove), color = AppTheme.colors.destructive)
                            }
                        }
                    }
                }
            }
            state.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}
