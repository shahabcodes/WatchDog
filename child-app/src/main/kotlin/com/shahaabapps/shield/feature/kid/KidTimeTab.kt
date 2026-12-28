package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassEmpty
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.R
import java.text.DateFormat
import java.util.Date

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val GOLD = KidGold
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip
private val TRACK: Color @Composable get() = kidColors.track

@Composable
internal fun KidTime(state: KidUiState) {
    var week by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp + LocalKidMenuInset.current),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(str(R.string.k_my_time), color = NAVY, style = OkType.pageTitle)
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TRACK).padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            KidSeg(str(R.string.k_today), !week, Modifier.weight(1f)) { week = false }
            KidSeg(str(R.string.k_this_week), week, Modifier.weight(1f)) { week = true }
        }
        if (!week) {
            Column {
                Text(
                    if (state.loading) NOT_LOADED else formatDur(state.totalMinutes),
                    color = NAVY,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp,
                )
                Text(str(R.string.k_on_your_apps_today), color = MUTED, fontSize = 13.sp)
            }
            if (state.loading) {
                // Not loaded yet is not "nothing tracked".
                KidLoadingCard(str(R.string.k_loading_your_time))
            } else if (state.apps.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(CARD)
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                ) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(CHIP),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.HourglassEmpty, contentDescription = null, tint = NAVY2, modifier = Modifier.size(28.dp))
                    }
                    Text(str(R.string.k_nothing_tracked_yet_today), color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(str(R.string.k_your_apps_show_up_here_as_you_use), color = MUTED, fontSize = 13.sp)
                }
            }
            state.apps.forEach { app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CARD)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    AppIcon(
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
                                app.allowedUntilMillis > 0L -> {
                                    val until = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(app.allowedUntilMillis))
                                    str(R.string.k_x_allowed_until_x, formatDur(app.minutes), until)
                                }
                                // The block screen's words ("YouTube is off for now"), not "blocked".
                                app.blocked -> "${formatDur(app.minutes)} · $OFF_FOR_NOW"
                                app.limitMinutes != null -> "${formatDur(app.minutes)} of ${formatDur(app.limitMinutes)}"
                                else -> formatDur(app.minutes)
                            },
                            color = MUTED, fontSize = 12.sp,
                        )
                    }
                }
            }
        } else if (state.loading) {
            Text(str(R.string.k_last_7_days), color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            KidLoadingCard(str(R.string.k_loading_your_week))
        } else {
            val maxM = (state.weekly.maxOfOrNull { it.minutes } ?: 1).coerceAtLeast(1)
            Text(str(R.string.k_last_7_days), color = NAVY, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
                                // "14h 39m" as Watch Dog writes it, hours over minutes to fit a narrow bar.
                                Text(
                                    formatDur(d.minutes).replace(' ', '\n'),
                                    color = MUTED,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    softWrap = false,
                                )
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
