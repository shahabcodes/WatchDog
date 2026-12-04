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
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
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
            title = "Remove ${p.email.ifBlank { "this parent" }}?",
            message = "${state.childName}'s phone will be asked to approve. Only then does this account stop " +
                "seeing ${state.childName}'s location and activity. Every parent is told.",
            confirmText = "Ask to remove",
            onConfirm = { onRemove(p.uid); confirm = null },
            onDismiss = { confirm = null },
        )
    }
    AppDialog(
        onDismiss = onDismiss,
        title = "Parents of ${state.childName}",
        icon = Icons.Filled.People,
        dismissText = "Close",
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
                                p.email.ifBlank { "A parent account" } + if (p.uid == myUid) " (you)" else "",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (p.uid in state.pendingRemovals) {
                                Text(
                                    "Removal waiting for approval on ${state.childName}'s phone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppTheme.colors.secondaryLabel,
                                )
                            }
                        }
                        if (p.uid != myUid && p.uid !in state.pendingRemovals) {
                            TextButton(enabled = !state.busy, onClick = { confirm = p }) {
                                Text("Remove", color = AppTheme.colors.destructive)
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
