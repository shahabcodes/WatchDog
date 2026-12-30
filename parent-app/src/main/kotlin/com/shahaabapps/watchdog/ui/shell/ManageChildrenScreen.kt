package com.shahaabapps.watchdog.ui.shell

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.childCharacterOf
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.character.ChildCharacterViewModel
import com.shahaabapps.watchdog.feature.childphoto.ChildPhotosViewModel
import com.shahaabapps.watchdog.feature.childphoto.PictureActions
import com.shahaabapps.watchdog.feature.childphoto.PictureOf
import com.shahaabapps.watchdog.feature.childphoto.PicturePage
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import com.shahaabapps.watchdog.feature.dashboard.ReconnectState
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.MergePhonesDialog
import com.shahaabapps.watchdog.feature.kids.groupKids
import com.shahaabapps.watchdog.feature.kids.kindOf
import com.shahaabapps.watchdog.feature.kids.phoneLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Family, and the pages under it: a child's page, a child's devices, their picture, bringing rules
 * back and the home screen widgets. [onGuide] (else the shell's own way to the guide), [onPhone] and
 * [onProfile] open pages that live elsewhere in the app; a row whose way is not given is left out, and
 * "You" is then not a button.
 */
@Composable
internal fun ManageChildrenScreen(
    children: List<ChildAccount>,
    viewModel: DashboardViewModel,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit,
    onVerify: (String) -> Unit,
    onTour: () -> Unit,
    onSettings: () -> Unit,
    onGuide: (() -> Unit)? = null,
    onPhone: ((String) -> Unit)? = null,
    onProfile: (() -> Unit)? = null,
) {
    var confirm by remember { mutableStateOf<ChildAccount?>(null) }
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
        val kidName = kid?.name ?: str(R.string.pc_the_child)
        ConfirmSheet(
            title = str(R.string.p_separate_this_phone),
            message = str(R.string.p_x_shows_as_its_own_child_again_it, label, kidName),
            confirmText = str(R.string.p_separate),
            onConfirm = { viewModel.unmergePhone(phone.childId); separate = null },
            onDismiss = { separate = null },
        )
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The readable guide is one of the places the shell can lead to from any page.
    val shellNav = LocalShellNav.current

    // "Bring rules back" for one device: its own page, which scans the code or takes a screenshot of it.
    var restoreFor by rememberSaveable { mutableStateOf<String?>(null) }
    var lastRestore by rememberSaveable { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = restoreFor ?: lastRestore
        if (uri != null && id != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                viewModel.reconnectChild(id, contents)
            }
        }
    }
    // A result that arrives after the page was left is still shown: the page opens again for it.
    LaunchedEffect(reconnectState) {
        val done = reconnectState is ReconnectState.Success || reconnectState is ReconnectState.Error
        if (done && restoreFor == null) restoreFor = lastRestore
    }

    // The child's profile picture: chosen here, stored encrypted, shown on every avatar.
    val photos: ChildPhotosViewModel = hiltViewModel()
    val pictures = LocalChildPhotos.current
    var deletingPicture by remember { mutableStateOf<ChildAccount?>(null) }
    deletingPicture?.let { child ->
        ConfirmSheet(
            title = child.profile.name.ifBlank { null }?.let { str(R.string.pc_delete_x_s_picture, it) }
                ?: str(R.string.pc_delete_this_childs_picture),
            message = str(R.string.p_the_picture_is_deleted_from_okiddo),
            confirmText = str(R.string.p_delete),
            onConfirm = { photos.remove(child.childId); deletingPicture = null },
            onDismiss = { deletingPicture = null },
        )
    }
    LaunchedEffect(photos) {
        photos.messages.collect { OkToasts.show(it) }
    }
    // The child's character and colour: stored with the child, so Okiddo Kids draws the same.
    val characterVm: ChildCharacterViewModel = hiltViewModel()
    LaunchedEffect(characterVm) {
        characterVm.messages.collect { OkToasts.show(it) }
    }
    // Every device of the child a device belongs to: a picture or a date of birth is stored on each.
    val devicesOf: (ChildAccount) -> List<String> = { kidOf[it.childId]?.phoneIds ?: listOf(it.childId) }
    var birthDateOf by remember { mutableStateOf<ChildAccount?>(null) }
    birthDateOf?.let { child ->
        BirthDateDialog(
            bornMillis = bornMillisOf(child, kidOf[child.childId]),
            onDismiss = { birthDateOf = null },
            onSave = { born ->
                birthDateOf = null
                viewModel.setBirthDate(devicesOf(child), born) { why ->
                    if (why != null) OkToasts.show(why)
                }
            },
        )
    }

    confirm?.let { child ->
        ConfirmSheet(
            title = child.profile.name.ifBlank { null }?.let { str(R.string.pc_remove_x_q, it) } ?: str(R.string.pc_remove_this_child),
            message = str(R.string.p_this_unlinks_your_account_from),
            confirmText = str(R.string.p_remove),
            onConfirm = { onRemove(child.childId); confirm = null },
            onDismiss = { confirm = null },
        )
    }

    parentsDialog?.let { pd ->
        val family by viewModel.familyParents.state.collectAsStateWithLifecycle()
        ParentsDialog(
            state = pd,
            myUid = viewModel.myUid,
            // Before the account is known "you" has no id: that row gives nobody a character.
            familyUids = family.orEmpty().map { it.uid }.filter { it.isNotBlank() },
            onRemove = viewModel::requestRemoval,
            onDismiss = viewModel::closeParents,
        )
    }

    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = children.firstOrNull { it.childId == openId }
    // The guides open the first child's page for its steps.
    TourScene("manage.menu") { openId = if (it) children.firstOrNull()?.childId else null }
    // A child with several devices opens on their devices first.
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openKid = kids.firstOrNull { it.key == openKey && it.merged }
    // The picture page of one child, and the widgets page, sit over whatever was open.
    var pictureId by rememberSaveable { mutableStateOf<String?>(null) }
    val pictureChild = children.firstOrNull { it.childId == pictureId }
    var widgets by rememberSaveable { mutableStateOf(false) }

    val closeRestore = {
        restoreFor = null
        // A finished try is forgotten with the page; one still running keeps going and reports back.
        if (reconnectState !is ReconnectState.Working) viewModel.clearReconnectState()
    }
    BackHandler(enabled = restoreFor != null || pictureChild != null || open != null || openKid != null || widgets) {
        when {
            restoreFor != null -> closeRestore()
            pictureChild != null -> pictureId = null
            open != null -> openId = null
            openKid != null -> openKey = null
            else -> widgets = false
        }
    }

    var renaming by remember { mutableStateOf<ChildAccount?>(null) }
    renaming?.let { child ->
        RenameChildDialog(
            initialName = child.profile.name,
            onDismiss = { renaming = null },
            onSave = { name, done -> viewModel.renameChild(child.childId, name, done) },
        )
    }
    var pictureOf by remember { mutableStateOf<ChildAccount?>(null) }
    pictureOf?.let { child ->
        PictureSheet(
            childName = child.profile.name.ifBlank { str(R.string.p_child) },
            hasPhoto = child.childId in pictures,
            onChoose = { pictureOf = null; pictureId = child.childId },
            onDeletePhoto = { pictureOf = null; deletingPicture = child },
            onDismiss = { pictureOf = null },
        )
    }

    val now = System.currentTimeMillis()
    val restoreId = restoreFor
    if (restoreId != null) {
        RestorePage(
            childName = children.firstOrNull { it.childId == restoreId }?.profile?.name.orEmpty(),
            waiting = restoreId in pendingRestores,
            state = reconnectState,
            actions = RestoreActions(
                onScanned = { viewModel.reconnectChild(restoreId, it) },
                onPickScreenshot = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onStop = { viewModel.cancelRestore(restoreId); viewModel.clearReconnectState() },
                onClear = viewModel::clearReconnectState,
            ),
            onBack = closeRestore,
        )
    } else if (pictureChild != null) {
        PicturePage(
            child = PictureOf(
                name = pictureChild.profile.name.ifBlank { str(R.string.p_child) },
                key = pictureChild.kidKey,
                character = childCharacterOf(pictureChild.kidKey),
                hasPhoto = pictureChild.childId in pictures,
                colour = childColorOf(pictureChild.kidKey),
            ),
            actions = PictureActions(
                onUseCharacter = { character, colour ->
                    characterVm.pick(pictureChild.kidKey, character, devicesOf(pictureChild), colour)
                },
                openPhoto = { photos.open(it) },
                onUsePhoto = { picture, square -> photos.set(pictureChild.childId, picture, square) },
            ),
            onBack = { pictureId = null },
        )
    } else if (open != null) {
        val kid = kidOf[open.childId]
        val merged = kid?.merged == true
        val name = open.profile.name.ifBlank { str(R.string.p_child) }
        val online = deviceOnline(open.device.lastSeenMillis, now)
        val device = phoneLabel(open, kid?.phones ?: listOf(open))
        ChildPage(
            state = ChildPageState(
                name = name,
                key = open.kidKey,
                line = str(if (online) R.string.pc_x_online else R.string.pc_x_offline, device),
                hasPhoto = open.childId in pictures,
                mergedInto = kid?.takeIf { merged }?.name,
                canMerge = kids.size >= 2,
                restoreWaiting = open.childId in pendingRestores,
                first = open.childId == children.first().childId,
                device = device,
                deviceLine = deviceStateLine(online, open.device.batteryPercent, open.device.lastSeenMillis, now),
                // The date of birth typed when Okiddo Kids was set up, or set here; a child's second device may be the one that has it.
                age = ageInYears(bornMillisOf(open, kid), now),
                birthDate = birthDateLine(bornMillisOf(open, kid), now),
                deviceKind = kindOf(open),
            ),
            onBack = { openId = null },
            actions = ChildPageActions(
                onPicture = { pictureOf = open },
                onRename = { renaming = open },
                onParents = { viewModel.openParents(open.childId, open.profile.name.ifBlank { str(R.string.pc_your_child_lower) }) },
                onVerify = { onVerify(open.childId) },
                onRestore = {
                    // An older try's result is not this one's.
                    if (reconnectState !is ReconnectState.Working) viewModel.clearReconnectState()
                    lastRestore = open.childId
                    restoreFor = open.childId
                },
                onMerge = { merging = setOf(kid?.key ?: open.childId) },
                onSeparate = { separate = open },
                onAddDevice = onAdd,
                onPhone = onPhone?.let { go -> { go(open.childId) } },
                onBirthDate = { birthDateOf = open },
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
                    val line = if (waiting) {
                        str(R.string.p_restore_waiting)
                    } else {
                        deviceStateLine(online, phone.device.batteryPercent, phone.device.lastSeenMillis, now)
                    }
                    DeviceLine(phone.childId, phoneLabel(phone, openKid.phones), line, online, kindOf(phone))
                },
            ),
            onBack = { openKey = null },
            onOpenDevice = { openId = it },
            // With exactly two, "Separate them" takes the second one out again, after the same question as on its own page.
            onSeparate = if (openKid.phones.size == 2) { { separate = openKid.phones.last() } } else null,
        )
    } else if (widgets) {
        WidgetsPage(onBack = { widgets = false })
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
        val openCard: (String) -> Unit = { key ->
            val kid = kids.firstOrNull { it.key == key }
            if (kid != null && kid.merged) openKey = key else openId = kid?.phoneIds?.firstOrNull()
        }
        val familyParents by viewModel.familyParents.state.collectAsStateWithLifecycle()
        LaunchedEffect(kids.map { it.phoneIds.first() }) { viewModel.familyParents.load(kids.map { it.phoneIds.first() }) }
        val parents = parentLines(
            familyParents.orEmpty(),
            nameOf = { phone -> kidOf[phone]?.name },
            open = { phone -> viewModel.openParents(phone, kidOf[phone]?.name ?: str(R.string.p_your_child)) },
            openMe = onProfile,
        )
        val removalsVm: ParentRemovalsViewModel = hiltViewModel()
        val phoneIds = children.map { it.childId }
        val removals by remember(phoneIds) { removalsVm.waiting(phoneIds) }.collectAsStateWithLifecycle(emptyList())
        FamilyList(
            cards,
            parents,
            removals = removals,
            actions = FamilyActions(
                onOpen = openCard,
                onAdd = onAdd,
                onTour = onTour,
                onSettings = onSettings,
                onWidgets = { widgets = true },
                onGuide = onGuide ?: shellNav.openGuide,
            ),
        )
    }
}

/** The date of birth stored for the child [device] belongs to: its own, else the one another of their devices has. */
private fun bornMillisOf(device: ChildAccount, kid: KidView?): Long? =
    device.profile.dateOfBirthMillis ?: kid?.phones?.firstNotNullOfOrNull { it.profile.dateOfBirthMillis }
