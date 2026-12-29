package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreTime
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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.ask.askedAgo
import com.shahaabapps.shield.feature.ask.kidAskSummary
import com.shahaabapps.shield.feature.message.MessageHomeTiles
import com.shahaabapps.shield.ui.ShieldMark
import java.time.LocalTime

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val GOLD = KidGold
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip
private val ON_ACCENT: Color @Composable get() = kidColors.card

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
        )
        // The sheet rises over the bottom of the picture.
        Column(
            modifier = Modifier
                .offset(y = -SHEET_LIFT)
                .fillMaxWidth()
                .clip(Shapes.sheet)
                .background(CARD)
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = LocalKidMenuInset.current + 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PlayTimeBlock(playTime(state, activeFocus))

            // Ask for more time: only when a time limit actually applies.
            val waiting = pendingAsk
            if (waiting == null) answeredNo?.let { NotNowNote(kidAskSummary(it)) }
            if (waiting != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(CHIP)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(GOLD))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(str(
                            R.string.k_you_asked_x,
                            kidAskSummary(waiting),
                        ), color = NAVY, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            str(R.string.k_x_waiting_for_your_parent, askedAgo(waiting.createdAtMillis)),
                            color = MUTED,
                            fontSize = 13.sp,
                        )
                    }
                    Text(
                        str(R.string.k_cancel),
                        color = NAVY2,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { askVm.cancel(waiting.id) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 10.dp, vertical = 14.dp),
                    )
                }
            } else if (hasTimeLimit) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(NAVY2)
                        .clickable(role = Role.Button) { choosingTime = true },
                ) {
                    Icon(Icons.Filled.MoreTime, contentDescription = null, tint = ON_ACCENT, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(str(R.string.k_ask_for_more_time), color = ON_ACCENT, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            if (!state.loading && state.apps.isNotEmpty()) {
                HomeApps(homeApps(state.apps), now, onAllApps = onSeeApps, onRules = onRules)
            }

            // Message home and I need help (drawn only once the server side is live).
            MessageHomeTiles()

            // No name yet (pairing can skip the profile step): ask once, so the
            // parent sees a name instead of "Child".
            if (child.profile.name.isBlank()) NameCard()

            // Protected card — only once setup is done; until then it says what's left
            // (the parent sees the same gaps as "Protection incomplete").
            if (setupSteps > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(CARD)
                        .border(2.dp, GOLD, RoundedCornerShape(22.dp))
                        .clickable(onClick = onFinishSetup)
                        .padding(16.dp),
                ) {
                    ShieldMark(size = 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            str(if (setupSteps == 1) R.string.kc_finish_setup_x_step else R.string.kc_finish_setup_x_steps, setupSteps),
                            color = NAVY,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        )
                        Text(str(R.string.k_ask_a_grown_up_to_help_tap_to_see), color = MUTED, fontSize = 13.sp)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(kidColors.hero).padding(16.dp),
                ) {
                    ShieldMark(size = 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(str(R.string.k_youre_protected), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(
                            if (child.linkedParents.isEmpty()) {
                                str(R.string.k_connected_to_your_family_location)
                            } else {
                                val parents = child.linkedParents.size
                                str(
                                    if (parents == 1) R.string.kc_connected_to_x_parent_location
                                    else R.string.kc_connected_to_x_parents_location,
                                    parents,
                                )
                            },
                            color = kidColors.heroSub,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            // Focus times (Bedtime / School) so the day is predictable.
            ScheduleCard(focus = state.focus.takeUnless { state.loading }, onRules = onRules)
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
        AskTimeDialog(
            apps = state.apps,
            onSend = { minutes, app ->
                askVm.askMoreTime(minutes, app?.packageName.orEmpty(), app?.label.orEmpty())
                choosingTime = false
            },
            onDismiss = { choosingTime = false },
        )
    }
}
