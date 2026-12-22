package com.shahaabapps.watchdog.ui.shell

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.childphoto.ChildPhotosViewModel
import com.shahaabapps.watchdog.feature.childphoto.CropPictureDialog
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.feature.kids.MergePhonesDialog
import com.shahaabapps.watchdog.feature.kids.groupKids
import com.shahaabapps.watchdog.feature.kids.phoneLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ManageChildrenScreen(
    children: List<ChildAccount>,
    viewModel: DashboardViewModel,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
) {
    var confirm by remember { mutableStateOf<ChildAccount?>(null) }
    var pendingReconnectId by remember { mutableStateOf<String?>(null) }
    val reconnectState by viewModel.reconnectState.collectAsStateWithLifecycle()
    val parentsDialog by viewModel.parentsDialog.collectAsStateWithLifecycle()
    val pendingRestores by viewModel.pendingRestores.collectAsStateWithLifecycle()
    val kids = remember(children) { groupKids(children) }
    val kidOf = remember(kids) { kids.flatMap { k -> k.phones.map { it.childId to k } }.toMap() }
    // Phones of one child listed together.
    val ordered = remember(kids) { kids.flatMap { it.phones } }
    var merging by remember { mutableStateOf<Set<String>?>(null) }
    var separate by remember { mutableStateOf<ChildAccount?>(null) }
    val mergePreview by viewModel.mergePreview.collectAsStateWithLifecycle()
    merging?.let { pre ->
        MergePhonesDialog(
            kids = kids,
            preview = mergePreview,
            preselected = pre,
            onPreview = viewModel::loadMergePreview,
            onMerge = { keep, others, name -> merging = null; viewModel.mergePhones(keep, others, name) },
            onDismiss = { merging = null },
        )
    }
    separate?.let { phone ->
        val kid = kidOf[phone.childId]
        val label = phoneLabel(phone, kid?.phones.orEmpty())
        val kidName = kid?.name ?: "the child"
        ConfirmDialog(
            title = "Separate this phone?",
            message = "$label shows as its own child again. It keeps the rules it has now, " +
                "but changes to the rules of $kidName stop reaching it.",
            confirmText = "Separate",
            onConfirm = { viewModel.unmergePhone(phone.childId); separate = null },
            onDismiss = { separate = null },
        )
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val id = pendingReconnectId
        if (id != null) viewModel.reconnectChild(id, result.contents)
        pendingReconnectId = null
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val id = pendingReconnectId
        pendingReconnectId = null
        if (uri != null && id != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                viewModel.reconnectChild(id, contents)
            }
        }
    }
    fun launchReconnectScan(childId: String) {
        pendingReconnectId = childId
        scanLauncher.launch(
            ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Scan the code on the reinstalled Shield").setBeepEnabled(false)
                .setOrientationLocked(false),
        )
    }
    // The child's profile picture: chosen here, stored encrypted, shown on every avatar.
    val photos: ChildPhotosViewModel = hiltViewModel()
    val pictures = LocalChildPhotos.current
    var pictureFor by remember { mutableStateOf<String?>(null) }
    var cropping by remember { mutableStateOf<CropStep?>(null) }
    var deletingPicture by remember { mutableStateOf<ChildAccount?>(null) }
    val picturePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = pictureFor
        pictureFor = null
        if (uri != null && id != null) {
            cropping = CropStep(id, null)
            scope.launch {
                val picture = photos.open(uri)
                // Still on this picture's step, and it opened: show it; otherwise close the step.
                cropping = if (picture != null && cropping?.childId == id) CropStep(id, picture) else null
            }
        }
    }
    cropping?.let { step ->
        CropPictureDialog(
            picture = step.picture,
            onUse = { square -> step.picture?.let { photos.set(step.childId, it, square) }; cropping = null },
            onCancel = { cropping = null },
        )
    }
    deletingPicture?.let { child ->
        ConfirmDialog(
            title = "Delete ${child.profile.name.ifBlank { "this child" }}'s picture?",
            message = "The picture is deleted from Watch Dog and from the server, for every parent. Their initial shows again.",
            confirmText = "Delete",
            onConfirm = { photos.remove(child.childId); deletingPicture = null },
            onDismiss = { deletingPicture = null },
        )
    }
    LaunchedEffect(photos) {
        photos.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
    fun launchReconnectFromGallery(childId: String) {
        pendingReconnectId = childId
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    confirm?.let { child ->
        ConfirmDialog(
            title = "Remove ${child.profile.name.ifBlank { "this child" }}?",
            message = "This unlinks your account from this phone. If you're its last parent, Shield's restrictions turn off and it shows " +
                "as no longer supervised. You can re-pair anytime.",
            confirmText = "Remove",
            onConfirm = { onRemove(child.childId); confirm = null },
            onDismiss = { confirm = null },
        )
    }

    parentsDialog?.let { pd ->
        ParentsDialog(pd, myUid = viewModel.myUid, onRemove = viewModel::requestRemoval, onDismiss = viewModel::closeParents)
    }

    ReconnectDialogs(reconnectState, onClear = viewModel::clearReconnectState)

    val listState = rememberLazyListState()
    TourScroller(listState)
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        // The same header as Phone, Notifications and Settings; its guide starts here,
        // not on the dashboard's child sheet.
        GuardianHeader(title = "Manage children", onBack = onBack) {
            ShowMeHowButton(FeatureGuides.CHILDREN, from = "manage")
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(ordered, key = { it.childId }) { child ->
                val kid = kidOf[child.childId]
                val merged = kid?.merged == true
                if (kid != null && merged && kid.phones.first() == child) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = Spacing.sm, bottom = 2.dp),
                    ) {
                        Avatar(name = kid.name, photoUrl = kid.photoUrl, size = 32.dp, childId = kid.key)
                        Text(
                            "${kid.name} · ${kid.phones.size} phones",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
                val online = deviceOnline(child.device.lastSeenMillis, System.currentTimeMillis())
                // The tour spotlights the first child's card and its ⋮ menu.
                val first = child.childId == children.first().childId
                fun Modifier.tour(id: String) = if (first) tourTarget(id) else this
                CupertinoCard(modifier = Modifier.tour("manage.card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(
                            name = child.profile.name.ifBlank { "Child" },
                            photoUrl = child.profile.photoUrl,
                            size = 48.dp,
                            childId = child.kidKey,
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = Spacing.md)) {
                            Text(
                                if (kid != null && merged) phoneLabel(child, kid.phones)
                                else child.profile.name.ifBlank { "Child" },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            StatusChip(
                                text = if (online) "Online" else "Offline",
                                color = if (online) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
                            )
                            if (child.childId in pendingRestores) {
                                TextButton(
                                    onClick = { viewModel.cancelRestore(child.childId) },
                                    modifier = Modifier.tourTarget("manage.restoreWaiting"),
                                ) {
                                    Text("Restore waiting · Cancel", color = AppTheme.colors.destructive)
                                }
                            }
                        }
                        var menu by remember { mutableStateOf(false) }
                        var renaming by remember { mutableStateOf(false) }
                        if (renaming) {
                            RenameChildDialog(
                                initialName = child.profile.name,
                                onDismiss = { renaming = false },
                                onSave = { name, done -> viewModel.renameChild(child.childId, name, done) },
                            )
                        }
                        if (first) TourScene("manage.menu") { menu = it }
                        Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.tour("manage.more")) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "More",
                                    tint = AppTheme.colors.secondaryLabel,
                                )
                            }
                            ChildMenuItems(
                                expanded = menu,
                                first = first,
                                mergedInto = kid?.takeIf { merged }?.name,
                                canMerge = kids.size >= 2,
                                onDismiss = { menu = false },
                                onRename = { renaming = true },
                                onParents = { viewModel.openParents(child.childId, child.profile.name.ifBlank { "your child" }) },
                                hasPicture = child.childId in pictures,
                                onSetPicture = {
                                    pictureFor = child.childId
                                    picturePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                onRemovePicture = { deletingPicture = child },
                                onRestoreScan = { launchReconnectScan(child.childId) },
                                onRestoreGallery = { launchReconnectFromGallery(child.childId) },
                                onSeparate = { separate = child },
                                onMerge = { merging = setOf(kid?.key ?: child.childId) },
                                onRemove = { confirm = child },
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    "Shield reinstalled on a child's phone? Don't add it as a new child: use ⋮ → \"Restore reinstalled phone\" on that " +
                        "child and scan its code. Its places, rules and history stay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(vertical = Spacing.sm),
                )
                CupertinoPrimaryButton(
                    text = "Add a child",
                    onClick = onAdd,
                    modifier = Modifier.padding(top = Spacing.sm).tourTarget("manage.add"),
                )
                if (kids.size >= 2) {
                    Text(
                        "One child with two phones? Merge them, so they show as one child and share their rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                    OutlinedButton(
                        onClick = { merging = emptySet() },
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs).tourTarget("manage.merge"),
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Merge with another phone")
                    }
                }
            }
        }
    }
}

/** The "move and zoom" step for [childId]'s new picture; [picture] is null while it loads. */
private data class CropStep(val childId: String, val picture: Bitmap?)
