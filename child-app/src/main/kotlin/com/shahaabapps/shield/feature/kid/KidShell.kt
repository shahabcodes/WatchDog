package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.shield.enforcement.EnforcementSetupCard
import com.shahaabapps.shield.enforcement.PhoneChecksCard
import com.shahaabapps.shield.enforcement.ProtectionSetupCard
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.ask.askedAgo
import com.shahaabapps.shield.feature.ask.kidAskSummary
import com.shahaabapps.shield.feature.settings.SettingsScreen
import com.shahaabapps.shield.location.AlertsSetupCard
import com.shahaabapps.shield.location.BatterySetupCard
import com.shahaabapps.shield.location.LocationSetupCard
import com.shahaabapps.shield.ui.ShieldMark
import com.shahaabapps.shield.feature.status.ProtectedViewModel
import java.time.LocalDateTime

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val BG: Color @Composable get() = kidColors.bg
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val GOLD = KidGold
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip
private val TRACK: Color @Composable get() = kidColors.track

/** The child's avatar colours: the same as in Watch Dog, seeded by the kid key. */
private fun avatarBrush(child: ChildAccount) =
    androidx.compose.ui.graphics.Brush.linearGradient(com.shahaabapps.core.ui.theme.Brand.avatarColors(child.kidKey))

private enum class KidTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    TIME("My time", Icons.Filled.Schedule),
    APPS("My apps", Icons.Filled.Apps),
    ME("Me", Icons.Filled.Person),
}

@Composable
fun KidShell(
    child: ChildAccount,
    viewModel: ProtectedViewModel = hiltViewModel(),
) {
    androidx.compose.runtime.LaunchedEffect(child.childId) { viewModel.reportState() }
    // A permission just turned on or off here: tell the parent now, not at the
    // next 2-minute report (Watch Dog kept saying it was off).
    val setupNow = rememberSetupStatus()
    androidx.compose.runtime.LaunchedEffect(setupNow.missing) { viewModel.reportState() }

    var showSettings by remember { mutableStateOf(false) }
    if (showSettings) {
        // System Back returns to Me (it used to close Shield).
        androidx.activity.compose.BackHandler { showSettings = false }
        SettingsScreen(onBack = { showSettings = false })
        return
    }
    var showRules by remember { mutableStateOf(false) }
    if (showRules) {
        com.shahaabapps.shield.feature.rules.RulesScreen(onBack = { showRules = false })
        return
    }

    var tab by remember { mutableStateOf(KidTab.HOME) }
    val kidVm: KidViewModel = hiltViewModel()
    val state by kidVm.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().background(BG)) {
        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                KidTab.HOME -> KidHome(
                    child = child,
                    state = state,
                    onSeeApps = { tab = KidTab.TIME },
                    onRules = { showRules = true },
                    onFinishSetup = { tab = KidTab.ME },
                )
                KidTab.TIME -> KidTime(state = state)
                KidTab.APPS -> KidMyApps()
                KidTab.ME -> KidMe(child = child, onSettings = { showSettings = true }, onRules = { showRules = true })
            }
        }
        KidBottomBar(current = tab, onSelect = { tab = it })
    }
}

@Composable
private fun KidBottomBar(current: KidTab, onSelect: (KidTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CARD)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp),
    ) {
        KidTab.entries.forEach { t ->
            val selected = t == current
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(t) }
                    .padding(vertical = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (selected) CHIP else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(t.icon, contentDescription = t.label, tint = if (selected) NAVY2 else MUTED, modifier = Modifier.size(20.dp))
                }
                Text(t.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, color = if (selected) NAVY2 else MUTED)
            }
        }
    }
}

@Composable
private fun KidHome(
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
    var setupSteps by remember { mutableStateOf(SetupChecks.pendingSteps(context, protection.uninstallBlocked)) }
    LifecycleResumeEffect(protection.uninstallBlocked) {
        setupSteps = SetupChecks.pendingSteps(context, protection.uninstallBlocked)
        onPauseOrDispose { }
    }
    val battery = remember {
        (context.getSystemService(android.content.Context.BATTERY_SERVICE) as? android.os.BatteryManager)
            ?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 1..100 } ?: 0
    }
    val appsUsed = state.apps.count { it.minutes > 0 }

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
                Text("Hi ${child.profile.name.ifBlank { "there" }}", color = NAVY, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp)
            }
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(avatarBrush(child)).border(3.dp, GOLD, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(child.profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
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
                        if (child.linkedParents.isEmpty()) "Connected to your family · location shared"
                        else "Connected to ${child.linkedParents.size} parent${if (child.linkedParents.size == 1) "" else "s"} · location shared",
                        color = kidColors.heroSub,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        if (activeFocus != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CHIP).padding(horizontal = 14.dp, vertical = 12.dp),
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
                ScreenTimeRing(usedMinutes = state.totalMinutes, capMinutes = state.apps.mapNotNull { it.limitMinutes }.sum())
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Screen time today", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("${formatDur(state.totalMinutes)} used.", color = MUTED, fontSize = 13.sp)
                    Text("See my apps", color = NAVY2, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onSeeApps).padding(vertical = 2.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                MiniStat(if (appsUsed > 0) "$appsUsed" else "0", if (appsUsed == 1) "app today" else "apps today", Modifier.weight(1f))
                MiniStat(if (battery > 0) "$battery%" else "—", "battery", Modifier.weight(1f))
                MiniStat("${state.apps.count { it.limitMinutes != null }}", "with limits", Modifier.weight(1f))
            }
        }

        // Focus times (Bedtime / School) so the day is predictable.
        ScheduleCard(focus = state.focus, onRules = onRules)

        // Ask for more time — only when a time limit actually applies.
        val hasTimeLimit = state.apps.any { it.limitMinutes != null } ||
            state.focus.bedtime.enabled || state.focus.school.enabled || state.focus.quietTimes.isNotEmpty() ||
                state.focus.schoolTimes.isNotEmpty()
        val waiting = pendingAsk
        if (waiting == null) answeredNo?.let { NotNowNote(kidAskSummary(it)) }
        if (waiting != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CARD).padding(horizontal = 14.dp, vertical = 12.dp),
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
                Text("Cancel", color = NAVY2, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.clickable { askVm.cancel(waiting.id) }.padding(start = 8.dp))
            }
        } else if (hasTimeLimit) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp)).border(2.dp, NAVY2, RoundedCornerShape(18.dp)).clickable { askVm.askMoreTime(30) },
            ) {
                Icon(Icons.Filled.MoreTime, contentDescription = null, tint = NAVY2, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ask for more time", color = NAVY2, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun KidTime(state: KidUiState) {
    var week by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("My time", color = NAVY, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp)
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TRACK).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            KidSeg("Today", !week, Modifier.weight(1f)) { week = false }
            KidSeg("This week", week, Modifier.weight(1f)) { week = true }
        }
        if (!week) {
            Column {
                Text(formatDur(state.totalMinutes), color = NAVY, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                Text("on your apps today", color = MUTED, fontSize = 13.sp)
            }
            if (state.apps.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(vertical = 32.dp, horizontal = 16.dp),
                ) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(CHIP),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.HourglassEmpty, contentDescription = null, tint = NAVY2, modifier = Modifier.size(28.dp))
                    }
                    Text("Nothing tracked yet today", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Your apps show up here as you use them.", color = MUTED, fontSize = 13.sp)
                }
            }
            state.apps.forEach { app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CARD).padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    com.shahaabapps.core.ui.components.AppIcon(
                        base64 = app.iconBase64,
                        label = app.label,
                        size = 40.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, color = NAVY, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        // Always show the minutes so the list adds up to the total above.
                        Text(
                            when {
                                app.allowedUntilMillis > 0L -> "${formatDur(app.minutes)} · allowed until ${java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(app.allowedUntilMillis))}"
                                app.blocked -> "${formatDur(app.minutes)} · now blocked"
                                app.limitMinutes != null -> "${formatDur(app.minutes)} of ${formatDur(app.limitMinutes)}"
                                else -> formatDur(app.minutes)
                            },
                            color = MUTED, fontSize = 12.sp,
                        )
                    }
                }
            }
        } else {
            val maxM = (state.weekly.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)
            Text("Last 7 days", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
            ) {
                state.weekly.forEach { d ->
                    // Bars sit in a fixed-height area above the labels, so every
                    // weekday label shares one baseline whatever the bar height.
                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom),
                        ) {
                            if (d.minutes > 0) {
                                Text(barLabel(d.minutes), color = MUTED, fontSize = 10.sp, maxLines = 1, softWrap = false)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((100 * d.minutes / maxM).coerceAtLeast(4).dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(if (d.isToday) GOLD else NAVY2),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            d.label,
                            color = if (d.isToday) NAVY else MUTED,
                            fontSize = 11.sp,
                            fontWeight = if (d.isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KidMe(child: ChildAccount, onSettings: () -> Unit, onRules: () -> Unit) {
    val setup = rememberSetupStatus()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Me & my family", color = NAVY, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp)
        // Unfinished setup goes first, not below everything else.
        if (!setup.complete) SetupCards()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
        ) {
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(avatarBrush(child)).border(3.dp, GOLD, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(child.profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(child.profile.name.ifBlank { "Me" }, color = NAVY, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (child.linkedParents.isEmpty()) "Connected to your family"
                    else "Connected to ${child.linkedParents.size} parent${if (child.linkedParents.size == 1) "" else "s"}",
                    color = MUTED, fontSize = 13.sp,
                )
            }
        }
        SupervisedByCard(linkedParentIds = child.linkedParents, cardColor = CARD, titleColor = NAVY, mutedColor = MUTED)
        Text("WHAT YOUR PARENT CAN SEE", color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CARD).padding(horizontal = 14.dp),
        ) {
            SeeRow(Icons.Filled.LocationOn, "Where this phone is", "Live location and today's places")
            SeeRow(Icons.Filled.Apps, "Apps and screen time", "Which apps you use, and for how long")
            SeeRow(Icons.Filled.Image, "Your screen, when asked", "A screenshot if your parent requests one")
            SeeRow(Icons.Filled.Visibility, "Supervised apps", "Screenshots of these apps while you use them. New apps can be supervised too")
            SeeRow(Icons.Filled.BatteryStd, "Battery level", "So they know if your phone is low", last = true)
        }
        Text(
            "They can't open your messages or photos, but screenshots show whatever is on the screen.",
            color = MUTED,
            fontSize = 12.sp,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CARD).clickable(onClick = onRules).padding(16.dp),
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = NAVY2)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Rules from your parent", color = NAVY, fontWeight = FontWeight.SemiBold)
                Text("Everything they set for this phone", color = MUTED, fontSize = 12.sp)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CARD).clickable(onClick = onSettings).padding(16.dp),
        ) {
            Icon(Icons.Filled.Settings, contentDescription = null, tint = NAVY2)
            Spacer(Modifier.width(12.dp))
            Text("Settings", color = NAVY, fontWeight = FontWeight.SemiBold)
        }
        if (setup.complete) SetupCards()
    }
}

@Composable
private fun SetupCards() {
    // Same name Watch Dog uses when it tells the parent what to fix.
    Text("PROTECTION SETUP", color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Text("For grown-ups: these keep Shield working on this phone.", color = MUTED, fontSize = 13.sp)
    PhoneChecksCard()
    EnforcementSetupCard()
    LocationSetupCard()
    BatterySetupCard()
    AlertsSetupCard()
    ProtectionSetupCard()
    com.shahaabapps.shield.install.InstallGuardSetupCard()
}

/** What Shield needs that's still off on this phone, rechecked while shown. */
private class SetupStatus(val missing: List<String>) {
    val complete get() = missing.isEmpty()
}

@Composable
private fun rememberSetupStatus(): SetupStatus {
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(2_000)
            tick++
        }
    }
    return remember(tick) {
        buildList {
            if (!com.shahaabapps.shield.enforcement.EnforcementPermissions.isAccessibilityEnabled(context)) add("app blocking")
            if (!com.shahaabapps.shield.enforcement.EnforcementPermissions.hasUsageAccess(context)) add("screen time")
            val loc = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED ||
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!loc) add("location")
            // The parent turned uninstall protection on, but Shield isn't an admin yet.
            if (com.shahaabapps.shield.enforcement.ProtectionLocalStore.isBlocked(context) &&
                !com.shahaabapps.shield.enforcement.DeviceAdmin.isActive(context)
            ) add("uninstall protection")
        }.let(::SetupStatus)
    }
}

/** The parent answered the last ask "Not now": say so kindly, and that asking again is fine. */
@Composable
private fun NotNowNote(what: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CHIP).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Filled.Schedule, contentDescription = null, tint = NAVY2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Not right now", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Your parent said not now when you asked $what. You can ask again later.", color = MUTED, fontSize = 13.sp)
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = NAVY, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Text(label, color = MUTED, fontSize = 11.sp)
    }
}

/** Shows the child's focus times (Bedtime / School) so the day is predictable. */
@Composable
private fun ScheduleCard(focus: com.shahaabapps.core.model.FocusSettings, onRules: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("FOCUS TIMES", color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        if (!focus.bedtime.enabled && !focus.school.enabled && focus.quietTimes.isEmpty() && focus.schoolTimes.isEmpty()) {
            Text("No focus times yet.", color = MUTED, fontSize = 13.sp)
        } else {
            if (focus.school.enabled) {
                ScheduleRow(Icons.Filled.School, "School", focus.school.startMinute, focus.school.endMinute, focus.school.days)
            }
            if (focus.bedtime.enabled) {
                ScheduleRow(Icons.Filled.Bedtime, "Bedtime", focus.bedtime.startMinute, focus.bedtime.endMinute, focus.bedtime.days)
            }
            focus.schoolTimes.forEach { q ->
                ScheduleRow(Icons.Filled.School, "School (you added)", q.startMinute, q.endMinute, q.days)
            }
            focus.quietTimes.forEach { q ->
                ScheduleRow(Icons.Filled.Bedtime, "Quiet time (you added)", q.startMinute, q.endMinute, q.days)
            }
        }
        Text(
            "See all rules",
            color = NAVY2,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onRules).padding(vertical = 2.dp),
        )
    }
}

@Composable
private fun ScheduleRow(icon: ImageVector, name: String, startMinute: Int, endMinute: Int, days: Set<Int>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(CHIP),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = NAVY2, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = NAVY, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("${clock(startMinute)} – ${clock(endMinute)} · ${daysLabel(days)}", color = MUTED, fontSize = 12.sp)
        }
    }
}

private fun clock(minuteOfDay: Int): String {
    val h = (minuteOfDay / 60) % 24
    val m = minuteOfDay % 60
    val ampm = if (h < 12) "AM" else "PM"
    val h12 = when { h == 0 -> 12; h > 12 -> h - 12; else -> h }
    return "%d:%02d %s".format(h12, m, ampm)
}

private fun daysLabel(days: Set<Int>): String = when {
    days.size == 7 -> "Every day"
    days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
    days == setOf(6, 7) -> "Weekends"
    else -> {
        val names = listOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        days.sorted().joinToString(", ") { names.getOrElse(it) { "" } }
    }
}

@Composable
private fun SeeRow(icon: ImageVector, title: String, detail: String, last: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = NAVY2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = NAVY, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(detail, color = MUTED, fontSize = 12.sp)
        }
    }
}

@Composable
internal fun KidSeg(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) CARD else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = NAVY, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun ScreenTimeRing(usedMinutes: Int, capMinutes: Int) {
    val frac = if (capMinutes > 0) (usedMinutes.toFloat() / capMinutes).coerceIn(0f, 1f) else 0f
    val track = TRACK
    Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(96.dp)) {
            val stroke = 12.dp.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(color = track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = androidx.compose.ui.geometry.Size(d, d), style = Stroke(width = stroke))
            if (frac > 0f) {
                drawArc(color = GOLD, startAngle = -90f, sweepAngle = 360f * frac, useCenter = false, topLeft = topLeft, size = androidx.compose.ui.geometry.Size(d, d), style = Stroke(width = stroke, cap = StrokeCap.Round))
            }
        }
        Text(formatDur(usedMinutes), color = NAVY, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    }
}

private fun formatDur(min: Int): String {
    val h = min / 60
    val m = min % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

/** A short value for a narrow week bar: "45m", "2h", "1.5h". */
private fun barLabel(min: Int): String = when {
    min < 60 -> "${min}m"
    min % 60 == 0 -> "${min / 60}h"
    else -> "%.1fh".format(java.util.Locale.US, min / 60f)
}

private fun activeFocusLabel(focus: com.shahaabapps.core.model.FocusSettings): String? {
    val now = LocalDateTime.now()
    val minute = now.hour * 60 + now.minute
    val iso = now.dayOfWeek.value
    fun on(w: FocusWindow) = w.activeAt(minute, iso)
    return when {
        on(focus.school) -> "School focus time is on right now"
        on(focus.bedtime) -> "Bedtime is on — wind down"
        focus.schoolTimes.any(::on) -> "School focus time is on right now"
        focus.quietTimes.any(::on) -> "Your quiet time is on — wind down"
        else -> null
    }
}

/** Asks the child's name when the profile has none; saving it hides the card. */
@Composable
private fun NameCard(viewModel: com.shahaabapps.shield.feature.profile.ProfileViewModel = androidx.hilt.navigation.compose.hiltViewModel()) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("What's your name?", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("So your parent sees who this phone belongs to.", color = MUTED, fontSize = 13.sp)
        androidx.compose.material3.OutlinedTextField(
            value = ui.name,
            onValueChange = viewModel::onNameChange,
            placeholder = { Text("Your first name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        ui.errorMessage?.let { Text(it, color = Color(0xFFC1362B), fontSize = 13.sp) }
        Box(
            modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                .background(if (ui.name.isNotBlank() && !ui.isSaving) NAVY else NAVY.copy(alpha = 0.35f))
                .clickable(enabled = ui.name.isNotBlank() && !ui.isSaving) { viewModel.save {} },
            contentAlignment = Alignment.Center,
        ) {
            Text(if (ui.isSaving) "Saving…" else "Save", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
