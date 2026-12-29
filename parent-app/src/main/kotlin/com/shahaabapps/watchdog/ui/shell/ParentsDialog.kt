package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.firebase.child.ParentInfo
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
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
    val asking = confirm
    if (asking != null) {
        val p: ParentInfo = asking
        ConfirmSheet(
            title = p.email.ifBlank { null }?.let { str(R.string.pc_remove_x_q, it) } ?: str(R.string.pc_remove_this_parent),
            message = str(R.string.p_x_s_phone_will_be_asked_to_approve, state.childName, state.childName),
            confirmText = str(R.string.p_ask_to_remove),
            onConfirm = { onRemove(p.uid); confirm = null },
            onDismiss = { confirm = null },
        )
        return
    }
    OkSheet(str(R.string.p_parents_of_x, state.childName), onDismiss) {
        val parents = state.parents
        if (parents == null) {
            AppLoader(size = 22.dp)
        } else {
            parents.forEach { p ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 8.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(AppTheme.colors.selected),
                    ) {
                        Icon(OkIcons.User, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            p.email.ifBlank { str(R.string.p_a_parent_account) } + if (p.uid == myUid) " (you)" else "",
                            style = OkType.label,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (p.uid in state.pendingRemovals) {
                            Text(
                                str(R.string.p_removal_waiting_for_approval_on_x, state.childName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                    }
                    if (p.uid != myUid && p.uid !in state.pendingRemovals) {
                        TextButton(enabled = !state.busy, onClick = { confirm = p }) {
                            Text(str(R.string.p_remove), style = OkType.label, color = AppTheme.colors.destructive)
                        }
                    }
                }
            }
        }
        state.message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
        }
        Spacer(Modifier.height(12.dp))
        OkSoftButton(str(R.string.p_close), onDismiss)
    }
}
