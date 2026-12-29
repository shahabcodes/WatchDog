package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.ask.askedAgo
import com.shahaabapps.shield.feature.ask.kidAskSummary
import com.shahaabapps.shield.feature.message.MessageHomeTiles
import com.shahaabapps.shield.ui.isAppDark
import java.time.LocalTime

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val MUTED: Color @Composable get() = kidColors.muted

@Composable
internal fun KidHome(
    child: ChildAccount,
    state: KidUiState,
    onSeeApps: () -> Unit,
    onRules: () -> Unit,
    onFinishSetup: () -> Unit,
) {
    val askVm: AskViewModel = hiltViewModel()
    val pendingAsk by askVm.pending.collectAsStateWithLifecycle()
    val answeredNo by askVm.recentNo.collectAsStateWithLifecycle()
    val activeFocus = activeFocusLabel(state.focus)
    val context = LocalContext.current
    val protectionVm: ProtectionStatusViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val uninstallWanted = SetupChecks.uninstallWanted(context, protection.uninstallBlocked)
    var setupSteps by remember { mutableIntStateOf(SetupChecks.pendingSteps(context, uninstallWanted)) }
    LifecycleResumeEffect(uninstallWanted) {
        setupSteps = SetupChecks.pendingSteps(context, uninstallWanted)
        onPauseOrDispose { }
    }
    var choosingTime by remember { mutableStateOf(false) }

    val photo by hiltViewModel<KidPhotoViewModel>().photo.collectAsStateWithLifecycle()
    val now = remember { System.currentTimeMillis() }
    var character by remember { mutableStateOf(KidPicture.character(context, child.childId)) }
    var choosingPicture by remember { mutableStateOf(false) }
    val hasTimeLimit = state.apps.any { it.limitMinutes != null } ||
        state.focus.bedtime.enabled || state.focus.school.enabled || state.focus.quietTimes.isNotEmpty() ||
        state.focus.schoolTimes.isNotEmpty()

    Column(modifier = Modifier.fillMaxSize().background(CARD).verticalScroll(rememberScrollState())) {
        KidHero(
            kidGreeting(LocalTime.now().hour, child.profile.name),
            KidLook(child.childId, character, photo),
            onChangePicture = { choosingPicture = true },
            // Night at bedtime, and whenever the app is dark.
            night = isAppDark || bedtimeNow(state.focus),
        )
        // The sheet rises over the bottom of the picture.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = -SHEET_LIFT).fillMaxWidth().clip(SHEET).background(CARD),
        ) {
            Box(Modifier.padding(top = 9.dp, bottom = 12.dp).size(width = 42.dp, height = 5.dp).clip(CircleShape).background(GRAB))
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = LocalKidMenuInset.current + 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PlayTimeBlock(playTime(state, activeFocus))

                // Ask for more time: only when a time limit actually applies.
                val waiting = pendingAsk
                if (waiting == null) answeredNo?.let { NotNowNote() }
                if (waiting != null) {
                    AskWaiting(
                        title = str(R.string.k_you_asked_x, kidAskSummary(waiting)),
                        line = str(R.string.kz_x_they_can_say, askedAgo(waiting.createdAtMillis)),
                        onCancel = { askVm.cancel(waiting.id) },
                    )
                } else if (hasTimeLimit) {
                    OkButton(str(R.string.k_ask_for_more_time), onClick = { choosingTime = true })
                }

                if (!state.loading && state.apps.isNotEmpty()) {
                    HomeApps(homeApps(state.apps), now, onAllApps = onSeeApps, onRules = onRules)
                }

                // Message home and I need help (drawn only once the server side is live).
                MessageHomeTiles()

                // No name yet (pairing can skip the profile step): ask once, so the
                // parent sees a name instead of "Child".
                if (child.profile.name.isBlank()) NameCard()

                // Protected, or what is left to turn on (the parent sees the same gaps
                // as "Protection incomplete"). Either way it opens Setup.
                val bad = setupSteps > 0
                SetupStat(
                    bad = bad,
                    title = when {
                        !bad -> str(R.string.k_youre_protected)
                        setupSteps == 1 -> str(R.string.kz_finish_setup_step_left)
                        else -> str(R.string.kz_finish_setup_steps_left, setupSteps)
                    },
                    line = if (bad) str(R.string.kz_ask_a_grown_up) else str(R.string.kz_connected_location_shared),
                    onClick = onFinishSetup,
                )
            }
        }
    }
    if (choosingPicture) {
        KidPictureSheet(
            childId = child.childId,
            current = character,
            hasPhoto = photo != null,
            onPick = { KidPicture.pick(context, child.childId, it); character = it },
            onDismiss = { choosingPicture = false },
        )
    }
    if (choosingTime) {
        AskTimeSheet(
            apps = state.apps,
            onSend = { minutes, app ->
                askVm.askMoreTime(minutes, app?.packageName.orEmpty(), app?.label.orEmpty())
                choosingTime = false
            },
            onDismiss = { choosingTime = false },
        )
    }
}

/** A waiting ask: an amber light, what was asked and when, and "Cancel". */
@Composable
private fun AskWaiting(title: String, line: String, onCancel: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(TILE).background(kidColors.chip).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(Modifier.padding(horizontal = 9.dp).size(13.dp).clip(CircleShape).background(WAITING))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = NAVY, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Text(line, color = if (isAppDark) kidColors.heroSub else SENT_LINE, fontSize = 14.5.sp, lineHeight = 19.sp)
        }
        KidMiniButton(str(R.string.k_cancel), onCancel, fill = Color.White)
    }
}

/** "You're protected" in green, or what is left of setup in pale red. Opens Setup. */
@Composable
private fun SetupStat(bad: Boolean, title: String, line: String, onClick: () -> Unit) {
    val dark = isAppDark
    val fill = when {
        bad -> if (dark) BAD_DARK else BAD_LIGHT
        else -> if (dark) GOOD_DARK else GOOD_LIGHT
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(TILE)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        KidIconBox(
            if (bad) OkIcons.Alert else OkIcons.Shield,
            if (bad) KidHues.Yellow else KidHues.Green,
            fill = Color.White.copy(alpha = if (dark) ICON_ON_DARK else ICON_ON_LIGHT),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = NAVY, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Text(line, color = MUTED, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(OkIcons.Next, contentDescription = null, tint = MUTED, modifier = Modifier.size(18.dp))
    }
}

private val SHEET = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val TILE = RoundedCornerShape(24.dp)
private val GRAB = Color(0xFFD5DCE8)
private val WAITING = Color(0xFFF9A01F)
private val SENT_LINE = Color(0xFF46526B)
private val GOOD_LIGHT = Color(0xFFDBF6EC)
private val GOOD_DARK = Color(0xFF17443F)
private val BAD_LIGHT = Color(0xFFFFE9E3)
private val BAD_DARK = Color(0xFF4A2A33)
private const val ICON_ON_LIGHT = 0.7f
private const val ICON_ON_DARK = 0.12f
