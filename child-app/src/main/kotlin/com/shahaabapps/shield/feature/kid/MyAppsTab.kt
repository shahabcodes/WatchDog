package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.ask.askedAgo
import com.shahaabapps.shield.ui.TextThenAction

private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip
private val TRACK: Color @Composable get() = kidColors.track

private enum class MyAppsList(val label: String, val empty: String, val icon: ImageVector) {
    BLOCKED(str(R.string.k_closed), str(R.string.k_no_apps_are_closed), Icons.Filled.Block),
    LIMITS(str(R.string.k_has_limits), str(R.string.k_no_apps_have_a_time_limit_or_set), Icons.Filled.Schedule),
    SUPERVISED(str(R.string.k_with_screenshots), str(R.string.k_no_apps_have_screenshots_on), Icons.Filled.Visibility),
}

/** "My apps": which apps the parent blocked, gave limits to or supervises, and why. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KidMyApps(viewModel: MyAppsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var list by remember { mutableStateOf(MyAppsList.BLOCKED) }
    val apps = when (list) {
        MyAppsList.BLOCKED -> state.blocked
        MyAppsList.LIMITS -> state.restricted
        MyAppsList.SUPERVISED -> state.supervised
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp + LocalKidMenuInset.current),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(str(R.string.k_my_apps), color = NAVY, style = OkType.pageTitle)
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TRACK).padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MyAppsList.entries.forEach { l ->
                KidSeg(l.label, list == l, Modifier.weight(1f)) { list = l }
            }
        }
        if (list == MyAppsList.SUPERVISED && apps.isNotEmpty()) {
            Text(
                str(R.string.k_these_apps_work_but_your_parent),
                color = MUTED, fontSize = 13.sp,
            )
        }
        if (state.loading) {
            // Not loaded yet: say so, never "No apps are blocked." (the asks live on the real rows).
            KidLoadingCard(str(R.string.k_loading_your_apps))
        } else if (apps.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(CARD)
                    .padding(vertical = 32.dp, horizontal = 16.dp),
            ) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(CHIP), contentAlignment = Alignment.Center) {
                    Icon(list.icon, contentDescription = null, tint = NAVY2, modifier = Modifier.size(28.dp))
                }
                Text(list.empty, color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
        }
        apps.forEach { app ->
            val askable = list == MyAppsList.BLOCKED || (list == MyAppsList.LIMITS && app.hasHours)
            val waiting = when (list) {
                MyAppsList.BLOCKED -> app.asked
                MyAppsList.LIMITS -> app.askedHours
                MyAppsList.SUPERVISED -> false
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CARD)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(base64 = app.iconBase64, label = app.label, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    // The ask sits beside the text while it fits, and drops under it at
                    // large font instead of squeezing the text into a narrow column.
                    TextThenAction(
                        text = {
                            Column {
                                Text(app.label, color = NAVY, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(app.detail, color = MUTED, fontSize = 12.sp)
                            }
                        },
                        action = if (list == MyAppsList.LIMITS && askable && !waiting) {
                            { AskChip(str(R.string.k_ask_for_any_time)) { viewModel.askLiftHours(app) } }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Blocked apps: the same two asks as the block screen, under the name.
                if (list == MyAppsList.BLOCKED && !waiting) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AskChip(str(R.string.k_ask_to_allow_it)) { viewModel.askAllow(app) }
                        AskChip(str(R.string.k_ask_to_use_it_with_screenshots)) { viewModel.askSupervised(app) }
                    }
                }
                if (askable && waiting) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            str(R.string.k_x_waiting_for_your_parent, askedAgo(app.askedAtMillis)),
                            color = MUTED,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            str(R.string.k_cancel),
                            color = NAVY2,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.cancelAsk(app.askId) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                } else if (askable && app.notNow) {
                    Text(str(R.string.k_your_parent_said_not_now_you_can), color = MUTED, fontSize = 12.sp)
                }
            }
        }
        if (list == MyAppsList.LIMITS && apps.any { it.hasHours }) {
            Text(
                str(R.string.k_ask_for_any_time_asks_your_parent),
                color = MUTED, fontSize = 12.sp,
            )
        }
        if (list == MyAppsList.BLOCKED && apps.isNotEmpty()) {
            Text(
                str(R.string.k_ask_to_use_it_with_screenshots_2),
                color = MUTED, fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun AskChip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CHIP)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = NAVY2, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
