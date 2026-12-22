package com.shahaabapps.shield.feature.kid

import android.content.Context
import android.os.BatteryManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.ask.askedAgo
import com.shahaabapps.shield.feature.ask.kidAskSummary
import com.shahaabapps.shield.ui.ShieldMark

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val GOLD = KidGold
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip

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
    val battery = remember {
        (context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)
            ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 1..100 } ?: 0
    }
    val appsUsed = state.apps.count { it.minutes > 0 }
    var choosingTime by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Hi ${child.profile.name.ifBlank { "there" }}",
                    color = NAVY,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                )
            }
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(avatarBrush(child)).border(3.dp, GOLD, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    child.profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                )
            }
        }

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
                        "Finish setup ($setupSteps step${if (setupSteps == 1) "" else "s"})",
                        color = NAVY,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    )
                    Text("Ask a grown-up to help. Tap to see what's left.", color = MUTED, fontSize = 13.sp)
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
                    Text("You're protected", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        if (child.linkedParents.isEmpty()) {
                            "Connected to your family · location shared"
                        } else {
                            val parents = child.linkedParents.size
                            "Connected to $parents parent${if (parents == 1) "" else "s"} · location shared"
                        },
                        color = kidColors.heroSub,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        if (activeFocus != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CHIP)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = NAVY2, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(activeFocus, color = NAVY2, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }

        // Today card: screen-time ring + quick stats.
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenTimeRing(
                    usedMinutes = state.totalMinutes.takeUnless { state.loading },
                    capMinutes = state.apps.mapNotNull { it.limitMinutes }.sum(),
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Screen time today", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        if (state.loading) "Loading…" else "${formatDur(state.totalMinutes)} used.",
                        color = MUTED,
                        fontSize = 13.sp,
                    )
                    Text(
                        "See my apps",
                        color = NAVY2,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable(onClick = onSeeApps).padding(vertical = 2.dp),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                // Until today's numbers load, a dash: "0 apps today" would be a wrong answer.
                MiniStat(
                    if (state.loading) NOT_LOADED else "$appsUsed",
                    if (appsUsed == 1) "app today" else "apps today",
                    Modifier.weight(1f),
                )
                MiniStat(if (battery > 0) "$battery%" else "—", "battery", Modifier.weight(1f))
                MiniStat(
                    if (state.loading) NOT_LOADED else "${state.apps.count { it.limitMinutes != null }}",
                    "with limits",
                    Modifier.weight(1f),
                )
            }
        }

        // Focus times (Bedtime / School) so the day is predictable.
        ScheduleCard(focus = state.focus.takeUnless { state.loading }, onRules = onRules)

        // Ask for more time — only when a time limit actually applies.
        val hasTimeLimit = state.apps.any { it.limitMinutes != null } ||
            state.focus.bedtime.enabled || state.focus.school.enabled || state.focus.quietTimes.isNotEmpty() ||
            state.focus.schoolTimes.isNotEmpty()
        val waiting = pendingAsk
        if (waiting == null) answeredNo?.let { NotNowNote(kidAskSummary(it)) }
        if (waiting != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CARD)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(GOLD))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("You asked ${kidAskSummary(waiting)}", color = NAVY, fontSize = 14.sp)
                    Text(
                        "${askedAgo(waiting.createdAtMillis)} · waiting for your parent",
                        color = MUTED,
                        fontSize = 12.sp,
                    )
                }
                Text(
                    "Cancel",
                    color = NAVY2,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { askVm.cancel(waiting.id) }.padding(start = 8.dp),
                )
            }
        } else if (hasTimeLimit) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(2.dp, NAVY2, RoundedCornerShape(18.dp))
                    .clickable { choosingTime = true },
            ) {
                Icon(Icons.Filled.MoreTime, contentDescription = null, tint = NAVY2, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ask for more time", color = NAVY2, fontWeight = FontWeight.Bold)
            }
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
}
