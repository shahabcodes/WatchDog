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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.firebase.child.ParentInfo
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.GrownUpCharacter
import com.shahaabapps.core.ui.components.GrownUpFigure
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.OkToasts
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
    /** The family's parents as the Family page orders them (you first), so each is drawn as the same grown-up here. */
    familyUids: List<String>,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
    /** The parent whose card was tapped: the question about them is asked at once, without the list first. */
    askFor: ParentInfo? = null,
) {
    var confirm by remember { mutableStateOf(askFor) }
    var asked by remember { mutableStateOf(false) }
    // Straight from a parent's card, "Keep" and a sent request both lead back to Family, not to the list.
    LaunchedEffect(asked, state.message) {
        val answer = state.message
        if (asked && answer != null) {
            OkToasts.show(answer)
            onDismiss()
        }
    }
    if (asked) return
    val asking = confirm
    if (asking != null) {
        val p: ParentInfo = asking
        ConfirmSheet(
            title = p.email.ifBlank { null }?.let { str(R.string.pc_remove_x_q, it) } ?: str(R.string.pc_remove_this_parent),
            message = str(R.string.p_x_s_phone_will_be_asked_to_approve, state.childName, state.childName),
            confirmText = str(R.string.p_ask_to_remove),
            onConfirm = {
                onRemove(p.uid)
                if (askFor != null) asked = true
                confirm = null
            },
            onDismiss = {
                confirm = null
                if (askFor != null) onDismiss()
            },
        )
        return
    }
    OkSheet(str(R.string.p_parents_of_x, state.childName), onDismiss) {
        val parents = state.parents
        if (parents == null) {
            AppLoader(size = 22.dp)
        } else {
            // A parent the Family page has not listed (it is still reading) comes after those it has.
            val uids = (familyUids + parents.sortedBy { it.uid != myUid }.map { it.uid }).distinct()
            val characters = uids.zip(parentCharacters(uids)).toMap()
            parents.forEach { p ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 8.dp),
                ) {
                    ParentFace(characters[p.uid] ?: GrownUpCharacter.NADIA)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            parentName(p.email.ifBlank { str(R.string.p_a_parent_account) }, me = p.uid == myUid),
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

/** A parent as the sheet names them: their email, with "(you)" after your own. */
internal fun parentName(email: String, me: Boolean): String = if (me) str(R.string.pr5_x_you, email) else email

/** A parent's grown-up character, head and shoulders, on that character's colour as on Family. */
@Composable
internal fun ParentFace(character: GrownUpCharacter) {
    val tint = PARENT_TINTS[character.ordinal % PARENT_TINTS.size]
    val dark = AppTheme.colors.dark
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.verticalGradient(if (dark) listOf(tint.fromDark, tint.toDark) else listOf(tint.from, tint.to))),
    ) {
        GrownUpFigure(
            width = FACE_FIGURE,
            character = character,
            modifier = Modifier.wrapContentSize(Alignment.TopCenter, unbounded = true),
        )
    }
}

/** The figure is drawn wider than its square, so the square shows the head and shoulders. */
private val FACE_FIGURE = 62.dp
