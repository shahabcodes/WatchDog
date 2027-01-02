package com.shahaabapps.watchdog.ui.shell

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.child.ParentInfo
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
import com.shahaabapps.watchdog.feature.dashboard.MergeState
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import com.shahaabapps.watchdog.feature.dashboard.ReconnectState
import com.shahaabapps.watchdog.feature.kids.JoinActions
import com.shahaabapps.watchdog.feature.kids.JoinPage
import com.shahaabapps.watchdog.feature.kids.KidView
import com.shahaabapps.watchdog.feature.kids.groupKids
import com.shahaabapps.watchdog.feature.kids.kindOf
import com.shahaabapps.watchdog.feature.kids.phoneLabel
import com.shahaabapps.watchdog.util.backMove
import com.shahaabapps.watchdog.util.forwardMove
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
    /** Opens a computer's screenshot settings, by the device's id; null where the shell gives no way to it. */
    onDeskShots: ((String) -> Unit)? = null,
    onBackToChild: () -> Unit = {},
) {
    var confirm by remember { mutableStateOf<ChildAccount?>(null) }
    val reconnectState by viewModel.reconnectState.collectAsStateWithLifecycle()
    val parentsDialog by viewModel.parentsDialog.collectAsStateWithLifecycle()
    val pendingRestores by viewModel.pendingRestores.collectAsStateWithLifecycle()
    val kids = remember(children) { groupKids(children) }
    val kidOf = remember(kids) { kids.flatMap { k -> k.phones.map { it.childId to k } }.toMap() }
    var separate by remember { mutableStateOf<ChildAccount?>(null) }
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
        // One of several devices is called by its own name: the child's other devices stay.
        val what = kidOf[child.childId]?.takeIf { it.merged }?.let { phoneLabel(child, it.phones) } ?: child.profile.name
        ConfirmSheet(
            title = what.ifBlank { null }?.let { str(R.string.pc_remove_x_q, it) } ?: str(R.string.pc_remove_this_child),
            message = str(R.string.p_this_unlinks_your_account_from),
            confirmText = str(R.string.p_remove),
            onConfirm = { onRemove(child.childId); confirm = null },
            onDismiss = { confirm = null },
        )
    }

    // Who looks after whom: for the cards on Family and for a child's page.
    val familyParents by viewModel.familyParents.state.collectAsStateWithLifecycle()
    // Your own profile photo, for your "You" card.
    val myPhotoUrl by viewModel.myPhotoUrl.collectAsStateWithLifecycle()
    val familyPhones = kids.map { it.phoneIds.first() }
    LaunchedEffect(familyPhones) { viewModel.familyParents.load(familyPhones) }
    // The parent whose card was tapped, when there is only one child to ask about.
    var askParent by remember { mutableStateOf<ParentInfo?>(null) }
    parentsDialog?.let { pd ->
        ParentsDialog(
            state = pd,
            askFor = askParent,
            myUid = viewModel.myUid,
            // Before the account is known "you" has no id: that row gives nobody a character.
            familyUids = familyParents.orEmpty().map { it.uid }.filter { it.isNotBlank() },
            onRemove = viewModel::requestRemoval,
            onDismiss = viewModel::closeParents,
        )
    }

    // Opened from a child's own page: it starts on them, and Back goes to that page, not to everyone.
    val cameFor by rememberSaveable { mutableStateOf(FamilyPageAsk.take()) }
    val cameKid = kidOf[cameFor]?.takeIf { it.merged }
    var openId by rememberSaveable { mutableStateOf(cameFor.takeIf { cameKid == null }) }
    val open = children.firstOrNull { it.childId == openId }
    // The guides open the first child's page for its steps.
    TourScene("manage.menu") { openId = if (it) children.firstOrNull()?.childId else null }
    // A child with several devices has one page for the child; a device's own page, and what they share, lie over it.
    var openKey by rememberSaveable { mutableStateOf(cameKid?.key) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val openKid = kids.firstOrNull { it.key == openKey && it.merged }
    // The picture page of one child, and the widgets page, sit over whatever was open.
    var pictureId by rememberSaveable { mutableStateOf<String?>(null) }
    val pictureChild = children.firstOrNull { it.childId == pictureId }
    var widgets by rememberSaveable { mutableStateOf(false) }
    // The child whose page led to joining devices, and the devices being joined right now (the kept one first).
    var joinId by rememberSaveable { mutableStateOf<String?>(null) }
    val joinKid = kids.firstOrNull { kid -> joinId in kid.phoneIds }
    var joining by remember { mutableStateOf(emptyList<String>()) }
    val mergePreview by viewModel.mergePreview.collectAsStateWithLifecycle()
    val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
    LaunchedEffect(mergeState) { if (mergeState is MergeState.Error) joining = emptyList() }
    // Joined: the page about two devices becomes the page about the child who has them.
    val joinedKid = kidOf[joining.firstOrNull()]?.takeIf { it.phoneIds.containsAll(joining) }
    LaunchedEffect(joinedKid?.key) {
        if (joinedKid != null) {
            openKey = joinedKid.key
            sharing = true
            openId = null
            joinId = null
            joining = emptyList()
        }
    }

    val closeRestore = {
        restoreFor = null
        // A finished try is forgotten with the page; one still running keeps going and reports back.
        if (reconnectState !is ReconnectState.Working) viewModel.clearReconnectState()
    }
    val place = when {
        restoreFor != null -> FamilyPlace.Restore(restoreFor.orEmpty())
        pictureChild != null -> FamilyPlace.Picture(pictureChild.childId)
        joinKid != null -> FamilyPlace.Join(joinId.orEmpty())
        open != null -> FamilyPlace.Child(open.childId)
        openKid != null && sharing -> FamilyPlace.Devices(openKid.key)
        openKid != null -> FamilyPlace.Kid(openKid.key)
        widgets -> FamilyPlace.Widgets
        else -> FamilyPlace.Everyone
    }
    val goBack: () -> Unit = {
        when (place) {
            is FamilyPlace.Restore -> closeRestore()
            is FamilyPlace.Picture -> pictureId = null
            is FamilyPlace.Join -> joinId = null
            is FamilyPlace.Child -> if (place.id == cameFor) onBackToChild() else openId = null
            is FamilyPlace.Devices -> sharing = false
            is FamilyPlace.Kid -> if (kidOf[cameFor]?.key == place.key) onBackToChild() else openKey = null
            FamilyPlace.Widgets -> widgets = false
            FamilyPlace.Everyone -> Unit
        }
    }
    BackHandler(enabled = place != FamilyPlace.Everyone, onBack = goBack)

    var renaming by remember { mutableStateOf<ChildAccount?>(null) }
    renaming?.let { child ->
        RenameChildDialog(
            initialName = child.profile.name,
            onDismiss = { renaming = null },
            onSave = { name, done ->
                viewModel.renameChild(child.childId, name) { why ->
                    if (why == null) OkToasts.show(str(R.string.qu_renamed_in_both_apps))
                    done(why)
                }
            },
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
    val removalsVm: ParentRemovalsViewModel = hiltViewModel()
    val phoneIds = children.map { it.childId }
    val removals by remember(phoneIds) { removalsVm.waiting(phoneIds) }.collectAsStateWithLifecycle(emptyList())

    val familyPage = @Composable {
        FamilyList(
            cards = kids.map { kid ->
                FamilyCard(
                    key = kid.key,
                    name = kid.name,
                    line = familyCardLine(
                        devices = kid.phones.size,
                        device = phoneLabel(kid.phones.first(), kid.phones),
                        restoreWaiting = kid.phoneIds.any { it in pendingRestores },
                    ),
                )
            },
            parents = parentLines(
                familyParents.orEmpty(),
                nameOf = { phone -> kidOf[phone]?.name },
                open = { parent ->
                    val phone = parent.phones.first()
                    // With one child to ask about, the question comes at once; else the list of that child's parents.
                    val direct = parent.phones.size == 1 && parent.email.isNotBlank() && parent.email !in removals
                    askParent = if (direct) ParentInfo(parent.uid, parent.email) else null
                    viewModel.openParents(phone, kidOf[phone]?.name ?: str(R.string.p_your_child))
                },
                openMe = onProfile,
                leaving = removals,
                myPhotoUrl = myPhotoUrl,
            ),
            removals = removals,
            foot = familyFootLine(familyParents.orEmpty(), familyPhones) { phone -> kidOf[phone]?.name },
            actions = FamilyActions(
                onOpen = { key ->
                    val kid = kids.firstOrNull { it.key == key }
                    sharing = false
                    if (kid != null && kid.merged) openKey = key else openId = kid?.phoneIds?.firstOrNull()
                },
                onAdd = onAdd,
                onTour = onTour,
                onSettings = onSettings,
                onWidgets = { widgets = true },
                onGuide = onGuide ?: shellNav.openGuide,
            ),
        )
    }
    val devicesOfKid = @Composable { kid: KidView ->
        kid.phones.map { phone ->
            val online = deviceOnline(phone.device.lastSeenMillis, now)
            val waiting = phone.childId in pendingRestores
            val line = if (waiting) {
                str(R.string.p_restore_waiting)
            } else {
                deviceStateLine(online, phone.device.batteryPercent, phone.device.lastSeenMillis, now)
            }
            DeviceLine(phone.childId, phoneLabel(phone, kid.phones), line, online, kindOf(phone), waiting)
        }
    }
    val childPage = @Composable { child: ChildAccount, about: PageAbout ->
        val kid = kidOf[child.childId]
        val merged = kid?.merged == true
        val whole = kid?.takeIf { about == PageAbout.CHILD }
        val name = child.profile.name.ifBlank { str(R.string.p_child) }
        val online = deviceOnline(child.device.lastSeenMillis, now)
        val device = phoneLabel(child, kid?.phones ?: listOf(child))
        ChildPage(
            state = ChildPageState(
                name = name,
                key = child.kidKey,
                line = if (whole != null) {
                    familyCardLine(whole.phones.size, device, restoreWaiting = false)
                } else {
                    str(if (online) R.string.pc_x_online else R.string.pc_x_offline, device)
                },
                hasPhoto = child.childId in pictures,
                mergedInto = kid?.takeIf { merged }?.name,
                canMerge = kids.size >= 2,
                restoreWaiting = child.childId in pendingRestores,
                first = child.childId == children.firstOrNull()?.childId,
                device = device,
                deviceLine = deviceStateLine(online, child.device.batteryPercent, child.device.lastSeenMillis, now),
                // The date of birth typed when Okiddo Kids was set up, or set here; a child's second device may be the one that has it.
                age = ageInYears(bornMillisOf(child, kid), now),
                birthDate = birthDateLine(bornMillisOf(child, kid), now),
                deviceKind = kindOf(child),
                parents = childParentsLine(familyParents.orEmpty(), kid?.phoneIds?.first(), name),
                about = about,
                devices = whole?.let { devicesOfKid(it) }.orEmpty(),
            ),
            onBack = goBack,
            actions = ChildPageActions(
                onPicture = { pictureOf = child },
                onRename = { renaming = child },
                onParents = {
                    askParent = null
                    viewModel.openParents(child.childId, child.profile.name.ifBlank { str(R.string.pc_your_child_lower) })
                },
                onVerify = { onVerify(child.childId) },
                onRestore = {
                    // An older try's result is not this one's.
                    if (reconnectState !is ReconnectState.Working) viewModel.clearReconnectState()
                    lastRestore = child.childId
                    restoreFor = child.childId
                },
                onMerge = { joinId = child.childId },
                onSeparate = { separate = child },
                onAddDevice = onAdd,
                onPhone = onPhone?.let { go -> { go(child.childId) } },
                onDeskShots = onDeskShots?.let { go -> { go(child.childId) } },
                onBirthDate = { birthDateOf = child },
                onDevice = { openId = it },
                onDevices = { sharing = true },
            ),
            onRemove = { confirm = child },
        )
    }
    val devicesPage = @Composable { kid: KidView ->
        KidPage(
            state = KidPageState(
                name = kid.name,
                key = kid.key,
                devices = devicesOfKid(kid),
            ),
            onBack = { sharing = false },
            onOpenDevice = { openId = it },
            // With exactly two, "Separate them" takes the second one out again, after the same question as on its own page.
            onSeparate = if (kid.phones.size == 2) { { separate = kid.phones.last() } } else null,
        )
    }
    val restorePage = @Composable { id: String ->
        RestorePage(
            childName = children.firstOrNull { it.childId == id }?.profile?.name.orEmpty(),
            waiting = id in pendingRestores,
            state = reconnectState,
            actions = RestoreActions(
                onScanned = { viewModel.reconnectChild(id, it) },
                onPickScreenshot = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onStop = { viewModel.cancelRestore(id); viewModel.clearReconnectState() },
                onClear = viewModel::clearReconnectState,
            ),
            onBack = closeRestore,
        )
    }
    val picturePage = @Composable { child: ChildAccount ->
        PicturePage(
            child = PictureOf(
                name = child.profile.name.ifBlank { str(R.string.p_child) },
                key = child.kidKey,
                character = childCharacterOf(child.kidKey),
                hasPhoto = child.childId in pictures,
                colour = childColorOf(child.kidKey),
            ),
            actions = PictureActions(
                onUseCharacter = { character, colour ->
                    characterVm.pick(child.kidKey, character, devicesOf(child), colour)
                },
                openPhoto = { photos.open(it) },
                onUsePhoto = { picture, square -> photos.set(child.childId, picture, square) },
            ),
            onBack = { pictureId = null },
        )
    }

    // Where each page was scrolled to, for coming back to it.
    val scrolled = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = place,
        transitionSpec = {
            when {
                // The devices just joined: the same page, now about the child who has them.
                initialState is FamilyPlace.Join && targetState is FamilyPlace.Devices ->
                    EnterTransition.None togetherWith ExitTransition.None
                targetState.depth > initialState.depth -> forwardMove()
                else -> backMove()
            }
        },
        label = "family",
    ) { shown ->
        // A page that is leaving keeps what it was about, also when that child has just been removed.
        val child = lastOf(children.firstOrNull { it.childId == shown.about })
        val kid = lastOf(kids.firstOrNull { it.key == shown.about || shown.about in it.phoneIds })
        when (shown) {
            FamilyPlace.Everyone -> scrolled.SaveableStateProvider(shown.toString()) { familyPage() }
            FamilyPlace.Widgets -> WidgetsPage(onBack = { widgets = false })
            is FamilyPlace.Devices -> if (kid != null) devicesPage(kid)
            is FamilyPlace.Child -> if (child != null) scrolled.SaveableStateProvider(shown.toString()) {
                childPage(child, if (kidOf[child.childId]?.merged == true) PageAbout.DEVICE else PageAbout.BOTH)
            }
            is FamilyPlace.Kid -> if (kid != null) scrolled.SaveableStateProvider(shown.toString()) {
                childPage(kid.phones.first(), PageAbout.CHILD)
            }
            is FamilyPlace.Join -> if (kid != null) {
                JoinPage(
                    kids = kids,
                    opened = kid,
                    preview = mergePreview,
                    actions = JoinActions(
                        onPreview = viewModel::loadMergePreview,
                        onMerge = { keep, others, name ->
                            joining = listOf(keep) + others
                            viewModel.mergePhones(keep, others, name)
                        },
                        onBack = { joinId = null },
                    ),
                )
            }
            is FamilyPlace.Picture -> if (child != null) picturePage(child)
            is FamilyPlace.Restore -> restorePage(shown.id)
        }
    }
    // A child's page that was closed opens at its top next time.
    val lastChild = remember { mutableStateOf<String?>(null) }
    LaunchedEffect(openId) {
        lastChild.value?.takeIf { it != openId }?.let { scrolled.removeState(FamilyPlace.Child(it).toString()) }
        lastChild.value = openId
    }
}

/** Where in Family the parent is. [about] is the child or device it shows; a larger [depth] lies over a smaller one. */
private sealed class FamilyPlace(val depth: Int, val about: String? = null) {
    data object Everyone : FamilyPlace(FIRST)
    data object Widgets : FamilyPlace(SECOND)
    data class Kid(val key: String) : FamilyPlace(SECOND, key)
    data class Devices(val key: String) : FamilyPlace(THIRD, key)
    data class Child(val id: String) : FamilyPlace(FOURTH, id)
    data class Join(val id: String) : FamilyPlace(FIFTH, id)
    data class Picture(val id: String) : FamilyPlace(FIFTH, id)
    data class Restore(val id: String) : FamilyPlace(SIXTH, id)
}

private const val FIRST = 0
private const val SECOND = 1
private const val THIRD = 2
private const val FOURTH = 3
private const val FIFTH = 4
private const val SIXTH = 5

/** [value], or the last one there was once it is gone. */
@Suppress("UNCHECKED_CAST")
@Composable
internal fun <T : Any> lastOf(value: T?): T? {
    val held = remember { arrayOf<Any?>(null) }
    if (value != null) held[0] = value
    return held[0] as T?
}

/** The date of birth stored for the child [device] belongs to: its own, else the one another of their devices has. */
private fun bornMillisOf(device: ChildAccount, kid: KidView?): Long? =
    device.profile.dateOfBirthMillis ?: kid?.phones?.firstNotNullOfOrNull { it.profile.dateOfBirthMillis }
