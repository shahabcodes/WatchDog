package com.shahaabapps.watchdog.ui.shell

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import com.shahaabapps.watchdog.feature.dashboard.ReconnectState
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.feature.kids.MergePhonesDialog
import com.shahaabapps.watchdog.feature.kids.groupKids
import com.shahaabapps.watchdog.feature.kids.phoneLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun SimpleHeader(title: String, onBack: () -> Unit, guide: String? = null) {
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
                .setPrompt("Scan the QR on the reinstalled Shield").setBeepEnabled(false)
                .setOrientationLocked(false),
        )
    }
    fun launchReconnectFromGallery(childId: String) {
        pendingReconnectId = childId
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    confirm?.let { child ->
        ConfirmDialog(
            title = "Remove ${child.profile.name.ifBlank { "this child" }}?",
            message = "This unlinks your account from this phone. If you're its last parent, Shield's restrictions turn off and it shows as no longer supervised. You can re-pair anytime.",
            confirmText = "Remove",
            onConfirm = { onRemove(child.childId); confirm = null },
            onDismiss = { confirm = null },
        )
    }

    parentsDialog?.let { pd ->
        ParentsDialog(pd, myUid = viewModel.myUid, onRemove = viewModel::requestRemoval, onDismiss = viewModel::closeParents)
    }

    when (val rs = reconnectState) {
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
            onDismiss = viewModel::clearReconnectState,
            title = if (rs.waitMinutes > 0) "Restore waiting" else "Phone restored",
            icon = Icons.Filled.CheckCircle,
            dismissText = "Done",
        ) {
            Text(
                if (rs.waitMinutes > 0)
                    "Another parent also supervises this child, so the restore waits about ${rs.waitMinutes} minutes " +
                        "in case they want to stop it. Keep Shield open on the reinstalled phone; it restarts once when it's done."
                else
                    "The reinstalled phone is becoming this child again, with all its places, rules and history. It takes a minute and Shield restarts once on that phone.",
                textAlign = TextAlign.Center,
            )
        }
        is ReconnectState.Error -> AppDialog(
            onDismiss = viewModel::clearReconnectState,
            title = "Couldn't restore",
            dismissText = "OK",
        ) {
            Text(rs.message, textAlign = TextAlign.Center)
        }
        ReconnectState.Idle -> Unit
    }

    val listState = rememberLazyListState()
    TourScroller(listState)
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        SimpleHeader(title = "Children", onBack = onBack, guide = FeatureGuides.CHILDREN)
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
                val online = child.device.lastSeenMillis > 0 &&
                    System.currentTimeMillis() - child.device.lastSeenMillis < 5 * 60_000L
                // The tour spotlights the first child's card and its ⋮ menu.
                val first = child.childId == children.first().childId
                fun Modifier.tour(id: String) = if (first) tourTarget(id) else this
                CupertinoCard(modifier = Modifier.tour("manage.card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name = child.profile.name.ifBlank { "Child" }, photoUrl = child.profile.photoUrl, size = 48.dp, childId = child.kidKey)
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
                            var newName by remember { mutableStateOf(child.profile.name) }
                            var renameError by remember { mutableStateOf<String?>(null) }
                            AppDialog(
                                onDismiss = { renaming = false },
                                title = "Rename child",
                                confirmText = "Save",
                                confirmEnabled = newName.isNotBlank(),
                                onConfirm = {
                                    viewModel.renameChild(child.childId, newName) { err ->
                                        if (err == null) renaming = false else renameError = err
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
                        if (first) TourScene("manage.menu") { menu = it }
                        Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.tour("manage.more")) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "More",
                                    tint = AppTheme.colors.secondaryLabel,
                                )
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (first) TourLayer()
                                DropdownMenuItem(
                                    modifier = Modifier.tour("menu.rename"),
                                    text = { Text("Rename") },
                                    onClick = { menu = false; renaming = true },
                                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                DropdownMenuItem(
                                    modifier = Modifier.tour("menu.parents"),
                                    text = { Text("Parents") },
                                    onClick = {
                                        menu = false
                                        viewModel.openParents(child.childId, child.profile.name.ifBlank { "your child" })
                                    },
                                    leadingIcon = { Icon(Icons.Filled.People, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                DropdownMenuItem(
                                    modifier = Modifier.tour("menu.restoreScan"),
                                    text = { Text("Restore reinstalled phone: scan its code") },
                                    onClick = { menu = false; launchReconnectScan(child.childId) },
                                    leadingIcon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                DropdownMenuItem(
                                    modifier = Modifier.tour("menu.restoreGallery"),
                                    text = { Text("Restore reinstalled phone: choose a photo of the code") },
                                    onClick = { menu = false; launchReconnectFromGallery(child.childId) },
                                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, tint = AppTheme.colors.accent) },
                                )
                                if (kid != null && merged) {
                                    DropdownMenuItem(
                                        text = { Text("Separate from ${kid.name}") },
                                        onClick = { menu = false; separate = child },
                                        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = AppTheme.colors.accent) },
                                    )
                                } else if (kids.size >= 2) {
                                    DropdownMenuItem(
                                        text = { Text("Merge with another phone…") },
                                        onClick = { menu = false; merging = setOf(kid?.key ?: child.childId) },
                                        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = AppTheme.colors.accent) },
                                    )
                                }
                                DropdownMenuItem(
                                    modifier = Modifier.tour("menu.remove"),
                                    text = { Text("Remove", color = AppTheme.colors.destructive) },
                                    onClick = { menu = false; confirm = child },
                                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = AppTheme.colors.destructive) },
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Shield reinstalled on a child's phone? Don't add it as a new child: use ⋮ → \"Restore reinstalled phone\" on that child and scan its QR. Its places, rules and history stay.",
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
