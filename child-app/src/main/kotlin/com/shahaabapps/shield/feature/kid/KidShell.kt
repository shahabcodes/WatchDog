package com.shahaabapps.shield.feature.kid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.shield.feature.rules.RulesScreen
import com.shahaabapps.shield.feature.settings.SettingsScreen
import com.shahaabapps.shield.feature.status.ProtectedViewModel

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val BG: Color @Composable get() = kidColors.bg
private val CARD: Color @Composable get() = kidColors.card
private val NAVY2: Color @Composable get() = kidColors.accent
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip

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
    LaunchedEffect(child.childId) { viewModel.reportState() }
    // A permission just turned on or off here: tell the parent now, not at the
    // next 2-minute report (Watch Dog kept saying it was off).
    val setupNow = rememberSetupStatus()
    LaunchedEffect(setupNow.missing) { viewModel.reportState() }

    // Kept above Settings / Rules so closing them returns to the tab they were opened from.
    var tab by rememberSaveable { mutableStateOf(KidTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    if (showSettings) {
        // System Back returns to Me (it used to close Shield).
        BackHandler { showSettings = false }
        SettingsScreen(onBack = { showSettings = false })
        return
    }
    if (showRules) {
        RulesScreen(onBack = { showRules = false })
        return
    }

    // Back from another tab returns to Home instead of closing Shield.
    BackHandler(enabled = tab != KidTab.HOME) { tab = KidTab.HOME }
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
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp)
            .selectableGroup(),
    ) {
        KidTab.entries.forEach { t ->
            val selected = t == current
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    // A tab, so TalkBack says which one is selected.
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(t) })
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
                    Icon(t.icon, contentDescription = null, tint = if (selected) NAVY2 else MUTED, modifier = Modifier.size(20.dp))
                }
                Text(
                    t.label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) NAVY2 else MUTED,
                )
            }
        }
    }
}
