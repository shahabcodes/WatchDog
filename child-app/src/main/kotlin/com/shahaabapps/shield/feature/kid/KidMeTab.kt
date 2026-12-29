package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.EnforcementSetupCard
import com.shahaabapps.shield.enforcement.PhoneChecksCard
import com.shahaabapps.shield.enforcement.ProtectionSetupCard
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupArea
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.location.AlertsSetupCard
import com.shahaabapps.shield.location.BatterySetupCard
import com.shahaabapps.shield.location.LocationSetupCard

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val MUTED: Color @Composable get() = kidColors.muted

@Composable
internal fun KidMe(child: ChildAccount, onSettings: () -> Unit, onRules: () -> Unit) {
    val setup = rememberSetupStatus()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp + LocalKidMenuInset.current),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(str(R.string.k_me), color = NAVY, style = OkType.pageTitle)
        // Unfinished setup goes first, not below everything else.
        if (!setup.complete) SetupCards()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
        ) {
            KidAvatar(child, size = 56.dp, initialSize = 22.sp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(child.profile.name.ifBlank { "Me" }, color = NAVY, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    if (child.linkedParents.isEmpty()) str(R.string.k_connected_to_your_family)
                    else str(
                        if (child.linkedParents.size == 1) R.string.kc_connected_to_x_parent else R.string.kc_connected_to_x_parents,
                        child.linkedParents.size,
                    ),
                    color = MUTED, fontSize = 13.sp,
                )
            }
        }
        SupervisedByCard(linkedParentIds = child.linkedParents, cardColor = CARD, titleColor = NAVY, mutedColor = MUTED)
        Text(str(R.string.k_what_your_parent_can_see), color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CARD).padding(horizontal = 14.dp),
        ) {
            SeeRow(Icons.Filled.LocationOn, str(R.string.k_where_this_phone_is), str(R.string.k_live_location_and_todays_places))
            SeeRow(Icons.Filled.Apps, str(R.string.k_apps_and_screen_time), str(R.string.k_which_apps_you_use_and_for_how))
            SeeRow(Icons.Filled.Image, str(R.string.k_your_screen_when_asked), str(R.string.k_a_screenshot_if_your_parent))
            SeeRow(
                Icons.Filled.Visibility,
                str(R.string.k_apps_with_screenshots),
                str(R.string.k_screenshots_of_these_apps_while),
            )
            SeeRow(Icons.Filled.BatteryStd, str(R.string.k_battery_level), str(R.string.k_so_they_know_if_your_phone_is_low))
        }
        Text(
            str(R.string.k_they_cant_open_your_messages_or),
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
                Text(str(R.string.k_rules_from_your_parent), color = NAVY, fontWeight = FontWeight.SemiBold)
                Text(str(R.string.k_everything_they_set_for_this_phone), color = MUTED, fontSize = 12.sp)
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
            Text(str(R.string.k_settings), color = NAVY, fontWeight = FontWeight.SemiBold)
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
    Text(str(R.string.k_protection_setup), color = MUTED, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Text(str(R.string.k_for_grown_ups_these_keep_okiddo), color = MUTED, fontSize = 13.sp)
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
