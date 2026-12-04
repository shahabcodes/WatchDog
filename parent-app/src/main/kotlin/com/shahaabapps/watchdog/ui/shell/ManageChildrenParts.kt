package com.shahaabapps.watchdog.ui.shell

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.dashboard.ReconnectState
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton

@Composable
internal fun SimpleHeader(title: String, onBack: () -> Unit, guide: String? = null) {
    Surface(color = AppTheme.colors.card) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 4.dp).weight(1f),
            )
            guide?.let { ShowMeHowButton(it) }
        }
    }
}

/** "Restoring…", then whether restoring a reinstalled phone worked; nothing while idle. */
@Composable
internal fun ReconnectDialogs(state: ReconnectState, onClear: () -> Unit) {
    when (val rs = state) {
        is ReconnectState.Working -> AppDialog(
            onDismiss = { },
            title = "Restoring…",
            dismissText = null,
            dismissOnOutsideTouch = false,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLoader(size = 22.dp)
                Text("  Handing this child's data back to the phone.")
            }
        }
        is ReconnectState.Success -> AppDialog(
            onDismiss = onClear,
            title = restoreDoneTitle(rs.waitMinutes),
            icon = Icons.Filled.CheckCircle,
            dismissText = "Done",
        ) {
            Text(restoreDoneMessage(rs.waitMinutes), textAlign = TextAlign.Center)
        }
        is ReconnectState.Error -> AppDialog(
            onDismiss = onClear,
            title = "Couldn't restore",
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
    AppDialog(
        onDismiss = onDismiss,
        title = "Rename child",
        confirmText = "Save",
        confirmEnabled = newName.isNotBlank(),
        onConfirm = {
            onSave(newName) { err ->
                if (err == null) onDismiss() else renameError = err
            }
        },
    ) {
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it.take(60) },
            singleLine = true,
            placeholder = { Text("Name") },
            modifier = Modifier.fillMaxWidth(),
        )
        renameError?.let { Text(it, color = AppTheme.colors.destructive) }
    }
}

/**
 * A child card's ⋮ menu. [first] marks the first card, whose items the tour
 * spotlights; [mergedInto] names the child this phone is merged into, if any.
 */
@Composable
internal fun ChildMenuItems(
    expanded: Boolean,
    first: Boolean,
    mergedInto: String?,
    canMerge: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onParents: () -> Unit,
    onRestoreScan: () -> Unit,
    onRestoreGallery: () -> Unit,
    onSeparate: () -> Unit,
    onMerge: () -> Unit,
    onRemove: () -> Unit,
) {
    fun Modifier.tour(id: String) = if (first) tourTarget(id) else this
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (first) TourLayer()
        DropdownMenuItem(
            modifier = Modifier.tour("menu.rename"),
            text = { Text("Rename") },
            onClick = { onDismiss(); onRename() },
            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = AppTheme.colors.accent) },
        )
        DropdownMenuItem(
            modifier = Modifier.tour("menu.parents"),
            text = { Text("Parents") },
            onClick = { onDismiss(); onParents() },
            leadingIcon = { Icon(Icons.Filled.People, contentDescription = null, tint = AppTheme.colors.accent) },
        )
        DropdownMenuItem(
            modifier = Modifier.tour("menu.restoreScan"),
            text = { Text("Restore reinstalled phone: scan its code") },
            onClick = { onDismiss(); onRestoreScan() },
            leadingIcon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = AppTheme.colors.accent) },
        )
        DropdownMenuItem(
            modifier = Modifier.tour("menu.restoreGallery"),
            text = { Text("Restore reinstalled phone: choose a photo of the code") },
            onClick = { onDismiss(); onRestoreGallery() },
            leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, tint = AppTheme.colors.accent) },
        )
        if (mergedInto != null) {
            DropdownMenuItem(
                text = { Text("Separate from $mergedInto") },
                onClick = { onDismiss(); onSeparate() },
                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = AppTheme.colors.accent) },
            )
        } else if (canMerge) {
            DropdownMenuItem(
                text = { Text("Merge with another phone…") },
                onClick = { onDismiss(); onMerge() },
                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = AppTheme.colors.accent) },
            )
        }
        DropdownMenuItem(
            modifier = Modifier.tour("menu.remove"),
            text = { Text("Remove", color = AppTheme.colors.destructive) },
            onClick = { onDismiss(); onRemove() },
            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = AppTheme.colors.destructive) },
        )
    }
}
