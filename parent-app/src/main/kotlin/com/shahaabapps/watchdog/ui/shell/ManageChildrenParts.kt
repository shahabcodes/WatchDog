package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.ReconnectState
import com.shahaabapps.watchdog.widget.Widgets

/** "Restoring…", then whether restoring a reinstalled phone worked; nothing while idle. */
@Composable
internal fun ReconnectDialogs(state: ReconnectState, onClear: () -> Unit) {
    when (val rs = state) {
        is ReconnectState.Working -> AppDialog(
            onDismiss = { },
            title = str(R.string.p_restoring),
            dismissText = null,
            dismissOnOutsideTouch = false,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLoader(size = 22.dp)
                Text(str(R.string.p_handing_this_childs_data_back_to))
            }
        }
        is ReconnectState.Success -> AppDialog(
            onDismiss = onClear,
            title = restoreDoneTitle(rs.waitMinutes),
            icon = Icons.Filled.CheckCircle,
            dismissText = str(R.string.p_done),
        ) {
            Text(restoreDoneMessage(rs.waitMinutes), textAlign = TextAlign.Center)
        }
        is ReconnectState.Error -> AppDialog(
            onDismiss = onClear,
            title = str(R.string.p_couldnt_restore),
            dismissText = "OK",
        ) {
            Text(rs.message, textAlign = TextAlign.Center)
        }
        ReconnectState.Idle -> Unit
    }
}

/** "Rename child"; [onSave] reports back null on success, else why not. */
@Composable
internal fun RenameChildDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (name: String, done: (String?) -> Unit) -> Unit,
) {
    var newName by remember { mutableStateOf(initialName) }
    var renameError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.p_rename_child),
        confirmText = str(R.string.p_save),
        confirmEnabled = newName.isNotBlank(),
        onConfirm = {
            onSave(newName) { err ->
                if (err == null) {
                    // Widgets show the name too: refresh them now, not at the next timed refresh.
                    Widgets.childRenamed(context)
                    onDismiss()
                } else {
                    renameError = err
                }
            }
        },
    ) {
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it.take(60) },
            singleLine = true,
            placeholder = { Text(str(R.string.p_name)) },
            modifier = Modifier.fillMaxWidth(),
        )
        renameError?.let { Text(it, color = AppTheme.colors.destructive) }
    }
}

/** "Leo's picture": a character, a photo of your own, or the photo deleted. */
@Composable
internal fun PictureSheet(
    childName: String,
    hasPhoto: Boolean,
    onCharacter: () -> Unit,
    onPhoto: () -> Unit,
    onDeletePhoto: () -> Unit,
    onDismiss: () -> Unit,
) {
    OkSheet(str(R.string.p_x_s_picture, childName), onDismiss) {
        Text(
            str(R.string.p_it_shows_on_the_map_on_cards_and),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        FamilyRow(OkIcons.User, str(R.string.p_choose_a_character), str(R.string.p_one_of_eight_faces), onCharacter)
        FamilyRow(OkIcons.Picture, if (hasPhoto) str(R.string.p_change_the_photo) else str(R.string.p_choose_a_photo), str(
            R.string.p_stored_encrypted_for_every_parent,
        ), onPhoto)
        if (hasPhoto) {
            FamilyRow(OkIcons.Trash, str(R.string.p_delete_the_photo), str(
                R.string.p_the_character_comes_back,
            ), onDeletePhoto, danger = true)
        }
    }
}
