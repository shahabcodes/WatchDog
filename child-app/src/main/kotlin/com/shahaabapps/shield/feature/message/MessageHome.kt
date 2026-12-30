package com.shahaabapps.shield.feature.message

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.FirebaseEmulators
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.message.MessageRepository
import com.shahaabapps.core.model.HomeMessageKind
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.KidHue
import com.shahaabapps.shield.feature.kid.KidHues
import com.shahaabapps.shield.feature.kid.KidIconBox
import com.shahaabapps.shield.location.LocationSyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * "Message home" and "I need help" on the child's Home.
 *
 * They need the server rule and function for `children/{id}/messages`. Until
 * those are live for everyone the two tiles are left out, so there is never a
 * button that does nothing: [LIVE] is turned on in the release that follows the
 * deploy. Builds for the local test server always show them.
 */
object MessageHome {
    private const val LIVE = false

    val enabled: Boolean get() = LIVE || FirebaseEmulators.enabled

    /** The five ready messages, in the order they are offered. */
    val ready = listOf(
        HomeMessageKind.HERE,
        HomeMessageKind.ON_MY_WAY,
        HomeMessageKind.CALL_ME,
        HomeMessageKind.PICK_ME_UP,
        HomeMessageKind.HOMEWORK_DONE,
    )

    fun text(kind: HomeMessageKind): String = when (kind) {
        HomeMessageKind.HERE -> str(R.string.msg_here)
        HomeMessageKind.ON_MY_WAY -> str(R.string.msg_on_my_way)
        HomeMessageKind.CALL_ME -> str(R.string.msg_call_me)
        HomeMessageKind.PICK_ME_UP -> str(R.string.msg_pick_me_up)
        HomeMessageKind.HOMEWORK_DONE -> str(R.string.msg_homework_done)
        HomeMessageKind.HELP -> str(R.string.msg_help)
    }
}

/** What happened to the last message: shown once as a short note. */
enum class Sent { OK, HELP_OK, FAILED }

@HiltViewModel
class MessageHomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    authRepository: AuthRepository,
    private val messages: MessageRepository,
) : ViewModel() {
    private val childId: String? = authRepository.currentUserIdOrNull()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _sent = MutableStateFlow<Sent?>(null)
    val sent: StateFlow<Sent?> = _sent.asStateFlow()

    fun send(kind: HomeMessageKind) {
        val id = childId ?: return
        if (_busy.value) return
        _busy.value = true
        // A call for help also sends where the phone is now, so parents don't see an old place.
        if (kind == HomeMessageKind.HELP) runCatching { LocationSyncWorker.sendNow(context) }
        viewModelScope.launch {
            _sent.value = when (messages.send(id, kind)) {
                is AppResult.Success -> if (kind == HomeMessageKind.HELP) Sent.HELP_OK else Sent.OK
                is AppResult.Failure -> Sent.FAILED
            }
            _busy.value = false
        }
    }

    fun noteShown() { _sent.value = null }
}

/** The two tiles, side by side, and the sheet each one opens. Draws nothing while the feature is off. */
@Composable
fun MessageHomeTiles(modifier: Modifier = Modifier, viewModel: MessageHomeViewModel = hiltViewModel()) {
    if (!MessageHome.enabled) return
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val sent by viewModel.sent.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var sheet by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(sent) {
        val note = when (sent) {
            Sent.OK -> str(R.string.msg_sent)
            Sent.HELP_OK -> str(R.string.msg_help_sent)
            Sent.FAILED -> str(R.string.msg_failed)
            null -> return@LaunchedEffect
        }
        if (sent == Sent.FAILED) {
            // The sheet stays open over the page, so this one is the phone's own note, drawn above it.
            Toast.makeText(context, note, Toast.LENGTH_LONG).show()
        } else {
            sheet = null
            OkToasts.show(note)
        }
        viewModel.noteShown()
    }

    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Tile(OkIcons.Chat, KidHues.Green, str(R.string.msg_title), str(R.string.msg_tile_note), Modifier.weight(1f).fillMaxHeight()) {
            sheet = MESSAGES
        }
        Tile(OkIcons.Heart, KidHues.Coral, str(R.string.msg_help), str(R.string.msg_help_tile_note), Modifier.weight(1f).fillMaxHeight()) {
            sheet = HELP
        }
    }

    when (sheet) {
        MESSAGES -> OkSheet(str(R.string.msg_title), onDismiss = { sheet = null }) {
            Text(str(R.string.msg_sheet_note), style = OkType.body, color = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                MessageHome.ready.forEach { kind ->
                    ReadyMessage(MessageHome.text(kind), enabled = !busy) { viewModel.send(kind) }
                }
            }
        }
        HELP -> HelpSheet(busy = busy, onHelp = { viewModel.send(HomeMessageKind.HELP) }, onDismiss = { sheet = null })
    }
}

/** "I need help": the heart, the words and the red button, all centred. It closes like any sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HelpSheet(busy: Boolean, onHelp: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = Shapes.sheet,
        containerColor = AppTheme.colors.card,
        scrimColor = HELP_SCRIM,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 9.dp)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.strongLine),
            )
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
        ) {
            KidIconBox(OkIcons.Heart, KidHues.Coral, size = 88.dp)
            Text(
                str(R.string.msg_help),
                style = OkType.sheetTitle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 10.dp).semantics { heading() },
            )
            Text(
                str(R.string.msg_help_sheet_note),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(Modifier.height(16.dp))
            OkDangerButton(str(R.string.msg_help_now), onClick = onHelp, enabled = !busy)
            NotNow(onClick = onDismiss)
        }
    }
}

/** Behind the open sheet the page dims to navy, as under every other sheet. */
private val HELP_SCRIM = Color(0x8014213D)

/** One ready message: a soft button with its words at the start. */
@Composable
private fun ReadyMessage(text: String, enabled: Boolean, onClick: () -> Unit) {
    val fill = if (AppTheme.colors.dark) AppTheme.colors.soft else READY_FILL
    val press = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .pressBounce(press, enabled)
            .clip(Shapes.secondButton)
            .background(if (enabled) fill else fill.copy(alpha = BUSY))
            .clickable(press, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        Text(text, style = OkType.button.copy(fontSize = 17.sp), color = MaterialTheme.colorScheme.onSurface)
    }
}

/** The quiet way out under the red button: grey words, no fill. */
@Composable
private fun NotNow(onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressBounce(press)
            .clip(Shapes.secondButton)
            .clickable(press, LocalIndication.current, role = Role.Button, onClick = onClick),
    ) {
        Text(str(R.string.msg_not_now), style = OkType.button.copy(fontSize = 17.sp), color = AppTheme.colors.secondaryLabel)
    }
}

private val READY_FILL = Color(0xFFE9EFF8)
private const val BUSY = 0.4f

private const val MESSAGES = 1
private const val HELP = 2

@Composable
private fun Tile(icon: ImageVector, hue: KidHue, title: String, note: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier
            .heightIn(min = 106.dp)
            .clip(TILE)
            .background(hue.bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = hue.ink, modifier = Modifier.size(29.dp))
        Spacer(Modifier.weight(1f).heightIn(min = 10.dp))
        Text(title, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = OkWeight.Title, color = MaterialTheme.colorScheme.onSurface)
        Text(note, fontSize = 15.sp, lineHeight = 19.5.sp, color = if (AppTheme.colors.dark) AppTheme.colors.secondaryLabel else TILE_NOTE)
    }
}

private val TILE = RoundedCornerShape(24.dp)
private val TILE_NOTE = Color(0xFF46526B)
