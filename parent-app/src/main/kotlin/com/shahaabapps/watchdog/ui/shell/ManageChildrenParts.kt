package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkField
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

/** "Rename Leo": a sheet with the name and Save. [onSave] reports back null on success, else why not. */
@Composable
internal fun RenameChildDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (name: String, done: (String?) -> Unit) -> Unit,
) {
    var newName by remember { mutableStateOf(initialName) }
    var renameError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val title = if (initialName.isBlank()) str(R.string.p_rename_child) else str(R.string.px_rename_x, initialName)
    OkSheet(title, onDismiss) {
        OkField(str(R.string.p_name), newName, { newName = it.take(NAME_MOST) }, isError = renameError != null)
        renameError?.let {
            Text(it, style = OkType.small, color = AppTheme.colors.destructive, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(16.dp))
        CupertinoPrimaryButton(
            text = str(R.string.p_save),
            enabled = newName.isNotBlank(),
            onClick = {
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
        )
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
        Text(str(R.string.px_it_shows_on_the_map_on_cards_in), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        Spacer(Modifier.height(6.dp))
        FamilyRow(OkIcons.User, str(R.string.p_choose_a_character), str(R.string.p_one_of_eight_faces), onCharacter)
        FamilyRow(
            OkIcons.Picture, if (hasPhoto) str(R.string.p_change_the_photo) else str(R.string.p_choose_a_photo),
            str(R.string.p_stored_encrypted_for_every_parent), onPhoto,
        )
        if (hasPhoto) {
            Spacer(Modifier.height(10.dp))
            OkDangerButton(str(R.string.px_delete_picture), onDeletePhoto)
            Text(
                str(R.string.px_deleting_removes_it_for_every),
                style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        }
    }
}

/** The longest name a child can be given. */
private const val NAME_MOST = 60
