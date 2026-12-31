package com.shahaabapps.watchdog.ui.shell

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.DashboardViewModel
import com.shahaabapps.watchdog.feature.dashboard.LinkState
import com.shahaabapps.watchdog.feature.dashboard.MergeState
import com.shahaabapps.watchdog.feature.dashboard.QrImageDecoder
import com.shahaabapps.watchdog.feature.kids.WhoseDevice
import com.shahaabapps.watchdog.feature.kids.WhoseDeviceAsk
import com.shahaabapps.watchdog.feature.kids.WhoseDeviceChoices
import com.shahaabapps.watchdog.ui.PairingCodeInput
import com.shahaabapps.watchdog.util.backMove
import com.shahaabapps.watchdog.util.forwardMove
import com.shahaabapps.watchdog.util.tabEnter
import com.shahaabapps.watchdog.util.tabExit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AddChildScreen(
    linkState: LinkState,
    viewModel: DashboardViewModel,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasCamera by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCamera) cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val contents = withContext(Dispatchers.IO) { QrImageDecoder.decodeFromUri(context, uri) }
                if (contents != null) viewModel.onQrScanned(contents) else viewModel.onImageDecodeFailed()
            }
        }
    }

    // Typing the code is a page of its own, behind the second button: the scan page keeps the design's two.
    var typing by rememberSaveable { mutableStateOf(false) }
    val approving = linkState is LinkState.AwaitingApproval
    // The new device is being joined to a child already here: the page for that comes next, not another scan.
    val mergeState by viewModel.mergeState.collectAsStateWithLifecycle()
    val joining = mergeState is MergeState.Working || mergeState is MergeState.Done
    // "Whose device is this?" is a page of this flow while it is open, not a sheet over it.
    DisposableEffect(Unit) {
        WhoseDevice.pages++
        onDispose { WhoseDevice.pages-- }
    }
    val whose = WhoseDevice.ask.takeIf { linkState is LinkState.Success && !joining }
    var whoseKey by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = typing && !approving) { typing = false }
    // Leaving the question without an answer leaves the device a new child, as closing its sheet did.
    BackHandler(enabled = whose != null) { whose?.onNewChild?.invoke() }
    // Back goes one page back: from "Approve" (which cancels the pairing) and from the typed code to the scanner.
    val back: (() -> Unit)? = when {
        approving -> ({ viewModel.clearLinkState() })
        whose != null -> whose.onNewChild
        // Linked, and the next page hasn't opened: leaving must not keep this page on "checking" for the next visit.
        linkState is LinkState.Success && onBack != null -> ({ viewModel.clearLinkState(); onBack() })
        typing -> ({ typing = false })
        else -> onBack
    }
    // The scanner reads one code and stops: after one that did not work it starts again.
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(linkState) { if (linkState is LinkState.Error) attempt++ }
    // The question stays on its page while that page slides away.
    val asked = lastOf(whose)
    val step = when {
        // Code accepted; nothing is linked until the child's phone approves.
        approving -> AddStep.APPROVE
        whose != null -> AddStep.WHOSE
        // The code was read: nothing more to scan or type while it is checked, and until the next page opens.
        linkState is LinkState.Linking || linkState is LinkState.Success || joining -> AddStep.CHECK
        typing -> AddStep.TYPE
        else -> AddStep.SCAN
    }
    AnimatedContent(
        targetState = step,
        transitionSpec = {
            when {
                // Checking is a moment, not a page: it only fades in and out.
                AddStep.CHECK == initialState || AddStep.CHECK == targetState -> tabEnter() togetherWith tabExit()
                targetState > initialState -> forwardMove()
                else -> backMove()
            }
        },
        label = "add a child",
    ) { shown ->
        AddChildPage(back) {
            when (shown) {
                AddStep.SCAN -> ScanTheCode(
                    error = (linkState as? LinkState.Error)?.message,
                    onPick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onType = { typing = true },
                ) {
                    key(attempt) {
                        QrScanner(
                            hasCamera = hasCamera,
                            onRequestPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                            onDecoded = { viewModel.onQrScanned(it) },
                        )
                    }
                }
                AddStep.TYPE -> TypeTheCode(linkState, onConnect = { viewModel.onManualCode(it) })
                AddStep.CHECK -> Checking()
                AddStep.APPROVE -> Approving()
                AddStep.WHOSE -> if (asked != null) WhoseDevicePage(asked, whoseKey) { whoseKey = it }
            }
        }
    }
}

/** The pages of adding a child, in the order they come. */
private enum class AddStep { SCAN, TYPE, CHECK, APPROVE, WHOSE }

/** The first page: the camera on the code ([scanner]), a screenshot of it, or the code typed by hand. */
@Composable
private fun ColumnScope.ScanTheCode(error: String?, onPick: () -> Unit, onType: () -> Unit, scanner: @Composable () -> Unit) {
    PageHeadline(str(R.string.px_point_this_at_their_phone))
    Text(
        str(R.string.px_open_okiddo_kids_on_it),
        style = OkType.body,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
    )
    if (error != null) {
        Text(error, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center)
    }
    scanner()
    Spacer(Modifier.weight(1f))
    OkSoftButton(str(R.string.p_pick_a_screenshot_of_the_code), onClick = onPick)
    // The design's second button moves on by hand ("It scanned"); the app moves on by itself, so this one opens the typed code.
    CupertinoPrimaryButton(str(R.string.py_type_the_code), onClick = onType)
    CodeLifeNote()
}

/** "Each code works once and lasts 10 minutes." */
@Composable
private fun CodeLifeNote() {
    Text(
        str(R.string.px_each_code_works_once_and_lasts, CODE_MINUTES.toString()),
        style = OkType.small,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
    )
}

/** Okiddo Kids also shows the code as text ("Or enter this code"): it is typed here. */
@Composable
private fun ColumnScope.TypeTheCode(linkState: LinkState, onConnect: (String) -> Unit) {
    var typedCode by rememberSaveable { mutableStateOf("") }
    val cleanCode = typedCode.uppercase().filter { it.isLetterOrDigit() }
    PageHeadline(str(R.string.py_type_the_code))
    Text(
        str(R.string.p_cant_scan_type_the_8_character),
        style = OkType.body,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
    )
    if (linkState is LinkState.Error) {
        Text(linkState.message, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center)
    }
    PairingCodeInput(
        typed = typedCode,
        onTyped = { typedCode = it.take(MAX_TYPED) },
        length = CODE_LENGTH,
        hint = str(R.string.p_abcd_efgh),
        // A code that was not taken comes back to empty boxes, which shake their head once.
        wrong = linkState is LinkState.Error && cleanCode.isEmpty(),
        onGo = { if (cleanCode.length == CODE_LENGTH) onConnect(cleanCode) },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.weight(1f))
    CupertinoPrimaryButton(
        str(R.string.p_connect_with_the_code),
        onClick = { onConnect(cleanCode) },
        enabled = cleanCode.length == CODE_LENGTH,
    )
    CodeLifeNote()
}

/**
 * "Whose device is this?", after a later pairing: a new child, or another device of a child already
 * here. [picked] is that child's key, kept by the flow so it survives a turn of the phone.
 */
@Composable
private fun ColumnScope.WhoseDevicePage(ask: WhoseDeviceAsk, picked: String?, onPicked: (String?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        PageHeadline(str(R.string.p_whose_device_is_this), TextAlign.Start)
        Text(str(R.string.p_it_is_linked_another_device_of_a), style = OkType.body, color = AppTheme.colors.secondaryLabel)
    }
    WhoseDeviceChoices(ask.kids, picked, onPicked)
    Spacer(Modifier.weight(1f))
    CupertinoPrimaryButton(
        str(R.string.p_t_continue),
        onClick = {
            val kid = ask.kids.firstOrNull { it.key == picked }
            if (kid != null) ask.onPick(kid) else ask.onNewChild()
        },
    )
}

/**
 * A plain page: the pale blue fading down from the top, a bar with a back
 * button and the page's name in the middle, then the work, centred. The space
 * left over goes to a `Spacer(Modifier.weight(1f))`, so the buttons sit low.
 */
@Composable
private fun AddChildPage(onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val tint = if (AppTheme.colors.dark) TOP_TINT_DARK else TOP_TINT
    Column(
        Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(tint, tint.copy(alpha = 0f)), endY = TOP_TINT_REACH.toPx())) }
            .systemBarsPadding()
            .imePadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 10.dp)) {
            if (onBack != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable(role = Role.Button, onClick = onBack),
                ) {
                    Icon(
                        OkIcons.Back,
                        contentDescription = str(R.string.p_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Text(
                str(R.string.p_add_a_child),
                style = OkType.childName.copy(fontSize = 19.sp, lineHeight = 23.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
                content = content,
            )
        }
    }
}

/** The big line at the top of the page: 28 sp, centred unless [align] says otherwise. */
@Composable
private fun PageHeadline(text: String, align: TextAlign = TextAlign.Center) {
    Text(
        text,
        style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = align,
        modifier = Modifier.semantics { heading() },
    )
}

/** Right after the scan, while the code is checked. */
@Composable
private fun ColumnScope.Checking() {
    Spacer(Modifier.weight(1f))
    AppLoader(size = 44.dp)
    Text(
        str(R.string.pu_checking_the_code),
        style = OkType.label,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    Spacer(Modifier.weight(1f))
}

/** The code was read: now the child's phone has to say yes. The three steps show where the pairing is. */
@Composable
private fun Approving() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(30.dp)).background(AppTheme.colors.selected),
    ) {
        Icon(OkIcons.Phones, contentDescription = null, tint = AppTheme.colors.primary, modifier = Modifier.size(42.dp))
    }
    PageHeadline(str(R.string.px_now_tap_approve_on_their_phone))
    Text(
        str(R.string.px_nothing_links_until_someone),
        style = OkType.body,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
    )
    Column(Modifier.fillMaxWidth()) {
        PairingStep(str(R.string.px_code_scanned), STEP_DONE, reached = true)
        PairingStep(str(R.string.px_approve_on_their_phone), STEP_NOW, reached = true)
        PairingStep(str(R.string.px_turn_on_what_it_needs), AppTheme.colors.separator, reached = false)
    }
    // The design's "They tapped Approve" moves on by hand; the app moves on by itself. Back cancels.
}

/** One step of pairing: a dot in its colour, then its name; firmer once reached. */
@Composable
private fun PairingStep(text: String, dot: Color, reached: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 4.dp),
    ) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(dot))
        Text(
            text,
            style = OkType.label,
            color = if (reached) MaterialTheme.colorScheme.onBackground else AppTheme.colors.secondaryLabel,
        )
    }
}

/** The pale blue that fades down from the top of a plain page, and how far it reaches. */
private val TOP_TINT = Color(0xFFE6F0FF)
private val TOP_TINT_DARK = Color(0xFF1B2A52)
private val TOP_TINT_REACH = 216.dp
private val STEP_DONE = Color(0xFF3CCB9B)
private val STEP_NOW = Color(0xFFFFC23D)

/** A pairing code lasts this long on the child's phone. */
private const val CODE_MINUTES = 10
private const val CODE_LENGTH = 8
private const val MAX_TYPED = 12
