package com.shahaabapps.shield.enforcement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A second, optional ask on the block screen (supervised use, or removing set hours). */
internal class SecondAsk(val title: String, val subtitle: String, val onClick: () -> Unit)

@Composable
internal fun BlockContent(
    variant: BlockVariant,
    label: String,
    reason: String,
    dark: Boolean,
    /** When the parent last answered "Not now" (0 = not yet); resets the ask buttons. */
    notNowAt: Long,
    onAsk: () -> Unit,
    /** Blocked apps: ask to use it supervised; hours blocks: ask to remove the hours. */
    second: SecondAsk?,
    onDismiss: () -> Unit,
) {
    val navy = Color(0xFF00133F)
    val gold = Color(0xFFF5B83D)
    val bedtime = variant == BlockVariant.BEDTIME
    // Bedtime is always night-blue; the others follow Shield's light/dark setting.
    val night = bedtime || dark
    val bg = when {
        bedtime -> navy
        dark -> Color(0xFF080B14)
        else -> Color(0xFFF4F6FB)
    }
    val fg = if (night) Color.White else navy
    val sub = if (night) Color(0xFFC7D3F0) else Color(0xFF4A5878)
    val halo = if (night) Color(0xFF0A2E80) else Color(0xFFDCE6FF)
    val iconTint = if (night) gold else Color(0xFF012169)
    val secondBg = if (dark && !bedtime) Color(0xFF1E2C52) else Color(0xFFDCE6FF)
    val secondFg = if (dark && !bedtime) Color.White else navy
    val icon: ImageVector = when (variant) {
        BlockVariant.TIMESUP -> Icons.Filled.Schedule
        BlockVariant.BEDTIME -> Icons.Filled.Bedtime
        BlockVariant.SCHOOL -> Icons.Filled.School
        BlockVariant.BLOCKED -> Icons.Filled.Block
    }
    val title = blockTitle(variant, label)
    val askLabel = askLabelFor(variant)
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(notNowAt) { if (notNowAt > 0L) asked = false }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(128.dp).clip(CircleShape).background(halo),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(60.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(title, color = fg, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, lineHeight = 30.sp)
            Spacer(Modifier.height(10.dp))
            Text(blockMessage(variant, label, reason), color = sub, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
            if (notNowAt > 0L && !asked) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "Your parent said not now. You can ask again later.",
                    color = fg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (asked) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (night) Color(0xFF0A2E80) else Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Sent to your parent. Waiting…",
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (night) gold else Color(0xFF012169))
                    .clickable { asked = true; onAsk() },
                contentAlignment = Alignment.Center,
            ) {
                Text(askLabel, color = if (night) navy else Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            if (second != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(secondBg)
                        .clickable { asked = true; second.onClick() },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(second.title, color = secondFg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(second.subtitle, color = if (dark && !bedtime) Color(0xFFC7D3F0) else Color(0xFF4A5878), fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.5.dp, if (night) Color(0xFF3A5AA8) else Color(0xFFD4DDF0), RoundedCornerShape(18.dp))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Text("Go to home screen", color = fg, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
    }
}
