package com.shahaabapps.watchdog.ui.shell

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.childCharacterOf
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.watchdog.feature.character.CharacterSheet
import com.shahaabapps.watchdog.feature.character.ChildCharacterViewModel
import com.shahaabapps.watchdog.feature.childphoto.ChildPhotosViewModel
import com.shahaabapps.watchdog.feature.childphoto.CropPictureDialog
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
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
    onVerify: (String) -> Unit,
    onTour: () -> Unit,
    onSettings: () -> Unit,
) {
    var confirm by remember { mutableStateOf<ChildAccount?>(null) }
    var pendingReconnectId by remember { mutableStateOf<String?>(null) }
    val reconnectState by viewModel.reconnectState.collectAsStateWithLifecycle()
    val parentsDialog by viewModel.parentsDialog.collectAsStateWithLifecycle()
    val pendingRestores by viewModel.pendingRestores.collectAsStateWithLifecycle()
    val kids = remember(children) { groupKids(children) }
    val kidOf = remember(kids) { kids.flatMap { k -> k.phones.map { it.childId to k } }.toMap() }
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
                .setPrompt("Scan the code on the reinstalled Okiddo Kids").setBeepEnabled(false)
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
            message = "The picture is deleted from Okiddo and from the server, for every parent. Their initial shows again.",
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
            message = "This unlinks your account from this phone. If you're its last parent, Okiddo Kids' restrictions turn off and it " +
                "shows " +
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

    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = children.firstOrNull { it.childId == openId }
    // The guides open the first child's page for its steps.
    TourScene("manage.menu") { openId = if (it) children.firstOrNull()?.childId else null }
    // A child with several devices opens on their list of devices first.
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openKid = kids.firstOrNull { it.key == openKey && it.merged }
    BackHandler(enabled = open != null || openKid != null) { if (open != null) openId = null else openKey = null }

    var renaming by remember { mutableStateOf<ChildAccount?>(null) }
    renaming?.let { child ->
        RenameChildDialog(
            initialName = child.profile.name,
            onDismiss = { renaming = null },
            onSave = { name, done -> viewModel.renameChild(child.childId, name, done) },
        )
    }
    var pictureOf by remember { mutableStateOf<ChildAccount?>(null) }
    var characterOf by remember { mutableStateOf<ChildAccount?>(null) }
    val characterVm: ChildCharacterViewModel = hiltViewModel()
    pictureOf?.let { child ->
        PictureSheet(
            childName = child.profile.name.ifBlank { "Child" },
            hasPhoto = child.childId in pictures,
            onCharacter = { pictureOf = null; characterOf = child },
            onPhoto = {
                pictureOf = null
                pictureFor = child.childId
                picturePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDeletePhoto = { pictureOf = null; deletingPicture = child },
            onDismiss = { pictureOf = null },
        )
    }
    characterOf?.let { child ->
        CharacterSheet(
            childName = child.profile.name.ifBlank { "Child" },
            childKey = child.kidKey,
            current = childCharacterOf(child.kidKey),
            hasPhoto = child.childId in pictures,
            onPick = { characterVm.pick(child.kidKey, it) },
            onDismiss = { characterOf = null },
        )
    }

    val now = System.currentTimeMillis()
    if (open != null) {
        val kid = kidOf[open.childId]
        val merged = kid?.merged == true
        val name = open.profile.name.ifBlank { "Child" }
        val online = if (deviceOnline(open.device.lastSeenMillis, now)) "online" else "offline"
        ChildPage(
            state = ChildPageState(
                name = name,
                key = open.kidKey,
                line = if (kid != null && merged) "${phoneLabel(open, kid.phones)}, $online" else "Phone is $online",
                device = if (kid != null && merged) phoneLabel(open, kid.phones) else "phone",
                hasPhoto = open.childId in pictures,
                mergedInto = kid?.takeIf { merged }?.name,
                canMerge = kids.size >= 2,
                restoreWaiting = open.childId in pendingRestores,
                first = open.childId == children.first().childId,
            ),
            onBack = { openId = null },
            actions = ChildPageActions(
                onPicture = { pictureOf = open },
                onRename = { renaming = open },
                onParents = { viewModel.openParents(open.childId, open.profile.name.ifBlank { "your child" }) },
                onVerify = { onVerify(open.childId) },
                onRestoreScan = { launchReconnectScan(open.childId) },
                onRestoreGallery = { launchReconnectFromGallery(open.childId) },
                onCancelRestore = { viewModel.cancelRestore(open.childId) },
                onMerge = { merging = setOf(kid?.key ?: open.childId) },
                onSeparate = { separate = open },
                onAddDevice = onAdd,
            ),
            onRemove = { confirm = open },
        )
    } else if (openKid != null) {
        KidPage(
            state = KidPageState(
                name = openKid.name,
                key = openKid.key,
                devices = openKid.phones.map { phone ->
                    val online = deviceOnline(phone.device.lastSeenMillis, now)
                    val waiting = phone.childId in pendingRestores
                    val line = if (waiting) "Restore waiting" else deviceStateLine(online, phone.device.batteryPercent)
                    DeviceLine(phone.childId, phoneLabel(phone, openKid.phones), line, online)
                },
            ),
            onBack = { openKey = null },
            onOpenDevice = { openId = it },
            onAddDevice = onAdd,
        )
    } else {
        val cards = kids.map { kid ->
            FamilyCard(
                key = kid.key,
                name = kid.name,
                line = familyCardLine(
                    devices = kid.phones.size,
                    online = kid.phones.any { deviceOnline(it.device.lastSeenMillis, now) },
                    restoreWaiting = kid.phoneIds.any { it in pendingRestores },
                ),
            )
        }
        val open: (String) -> Unit = { key ->
            val kid = kids.firstOrNull { it.key == key }
            if (kid != null && kid.merged) openKey = key else openId = kid?.phoneIds?.firstOrNull()
        }
        FamilyList(cards, FamilyActions(onOpen = open, onAdd = onAdd, onTour = onTour, onSettings = onSettings))
    }
}

/** The "move and zoom" step for [childId]'s new picture; [picture] is null while it loads. */
private data class CropStep(val childId: String, val picture: Bitmap?)
