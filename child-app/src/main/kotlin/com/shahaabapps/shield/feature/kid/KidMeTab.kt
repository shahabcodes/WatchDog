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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.shield.enforcement.EnforcementSetupCard
import com.shahaabapps.shield.enforcement.PhoneChecksCard
import com.shahaabapps.shield.enforcement.ProtectionSetupCard
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupArea
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.install.InstallGuardSetupCard
import com.shahaabapps.shield.location.AlertsSetupCard
import com.shahaabapps.shield.location.BatterySetupCard
import com.shahaabapps.shield.location.LocationSetupCard

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val GOLD = KidGold
private val MUTED: Color @Composable get() = kidColors.muted

@Composable
internal fun KidMe(child: ChildAccount, onSettings: () -> Unit, onRules: () -> Unit) {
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
                Text(
                    child.profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                )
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
            SeeRow(
                Icons.Filled.Visibility,
                "Supervised apps",
                "Screenshots of these apps while you use them. New apps can be supervised too",
            )
            SeeRow(Icons.Filled.BatteryStd, "Battery level", "So they know if your phone is low")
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
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CARD)
                .clickable(onClick = onSettings)
                .padding(16.dp),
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
    val context = LocalContext.current
    val protectionVm: ProtectionStatusViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val uninstallWanted = SetupChecks.uninstallWanted(context, protection.uninstallBlocked)
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }
    val open = remember(resumes, uninstallWanted) { SetupChecks.openAreas(context, uninstallWanted) }
    // Same name Watch Dog uses when it tells the parent what to fix.
    Text("PROTECTION SETUP", color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Text("For grown-ups: these keep Shield working on this phone.", color = MUTED, fontSize = 13.sp)
    // Cards that still need something first, in order of importance; finished ones after.
    SetupArea.entries.sortedBy { it !in open }.forEach { area ->
        key(area) {
            when (area) {
                SetupArea.UNINSTALL -> ProtectionSetupCard()
                SetupArea.PHONE -> PhoneChecksCard()
                SetupArea.BLOCKING -> EnforcementSetupCard()
                SetupArea.LOCATION -> LocationSetupCard()
                SetupArea.ALERTS -> AlertsSetupCard()
                SetupArea.BATTERY -> BatterySetupCard()
                SetupArea.INSTALLS -> InstallGuardSetupCard()
            }
        }
    }
}

@Composable
private fun SeeRow(icon: ImageVector, title: String, detail: String) {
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
