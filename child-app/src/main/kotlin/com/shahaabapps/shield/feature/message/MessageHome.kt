package com.shahaabapps.shield.feature.message

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.FirebaseEmulators
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.message.MessageRepository
import com.shahaabapps.core.model.HomeMessageKind
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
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
        Toast.makeText(context, note, Toast.LENGTH_LONG).show()
        if (sent != Sent.FAILED) sheet = null
        viewModel.noteShown()
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        Tile(OkIcons.Chat, str(R.string.msg_title), str(R.string.msg_tile_note), Modifier.weight(1f)) { sheet = MESSAGES }
        Tile(OkIcons.Heart, str(R.string.msg_help), str(R.string.msg_help_tile_note), Modifier.weight(1f)) { sheet = HELP }
    }

    when (sheet) {
        MESSAGES -> OkSheet(str(R.string.msg_title), onDismiss = { sheet = null }) {
            Text(str(R.string.msg_sheet_note), style = OkType.body, color = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MessageHome.ready.forEach { kind ->
                    OkSoftButton(MessageHome.text(kind), onClick = { viewModel.send(kind) }, enabled = !busy)
                }
            }
        }
        HELP -> OkSheet(str(R.string.msg_help), onDismiss = { sheet = null }) {
            Text(str(R.string.msg_help_sheet_note), style = OkType.body, color = AppTheme.colors.secondaryLabel)
            Spacer(Modifier.height(18.dp))
            OkDangerButton(str(R.string.msg_help_now), onClick = { viewModel.send(HomeMessageKind.HELP) }, enabled = !busy)
            Spacer(Modifier.height(6.dp))
            CupertinoTextButton(text = str(R.string.msg_not_now), onClick = { sheet = null })
        }
    }
}

private const val MESSAGES = 1
private const val HELP = 2

@Composable
private fun Tile(icon: ImageVector, title: String, note: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier
            .clip(Shapes.tile)
            .background(AppTheme.colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = AppTheme.colors.primary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
        Text(note, style = OkType.small, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Start)
    }
}
