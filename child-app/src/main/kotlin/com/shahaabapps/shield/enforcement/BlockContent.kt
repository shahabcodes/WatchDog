package com.shahaabapps.shield.enforcement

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/** The body once the ask is sent (it used to keep saying "You can ask them below"). */
private fun waitingMessage(): String = str(R.string.kw_waiting_for_your_parent)

/** After "Not now". The ask buttons are live again, so it doesn't say "later". */
private fun notNowMessage(): String = str(R.string.kw_your_parent_said_not_now)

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
    /** False where there is nothing to ask the parent for: no ask buttons. */
    canAsk: Boolean = true,
    /** An ask for this screen is already waiting for the parent (sent here or before). */
    waitingAsk: Boolean,
    /** Withdraws the waiting ask; null until it reaches the server. */
    onCancel: (() -> Unit)?,
    /** Blocked apps: ask to use it supervised; hours blocks: ask to remove the hours. */
    second: SecondAsk?,
    onDismiss: () -> Unit,
    /** The child's picture, drawn over the title; null shows the plain icon instead. */
    face: (@Composable () -> Unit)? = null,
    /** Apps the child can open instead ("Still open for you"); the card stays away when empty. */
    stillOpen: List<OpenApp> = emptyList(),
) {
    val navy = Color(0xFF00133F)
    val gold = Color(0xFFF5B83D)
    val bedtime = variant == BlockVariant.BEDTIME
    // Bedtime is always night-blue; the others follow Shield's light/dark setting.
    val night = bedtime || dark
    val bg = when {
        bedtime -> navy
        dark -> Color(0xFF080B14)
        else -> Color(0xFFF3F6FC)
    }
    val fg = if (night) Color.White else navy
    val sub = if (night) Color(0xFFC7D3F0) else Color(0xFF4A5878)
    val halo = if (night) Color(0xFF0A2E80) else Color(0xFFE0EAFF)
    val iconTint = if (night) gold else Color(0xFF1D4ED8)
    // The main button and the Cancel link: blue on every screen, lighter at night so it reads on dark.
    val button = if (night) Color(0xFF2563EB) else Color(0xFF1D4ED8)
    val link = if (night) Color(0xFF8AB4FF) else Color(0xFF1D4ED8)
    val secondBg = if (dark && !bedtime) Color(0xFF1E2C52) else Color(0xFFE0EAFF)
    val secondFg = if (dark && !bedtime) Color.White else navy
    val icon: ImageVector = when (variant) {
        BlockVariant.TIMESUP -> Icons.Filled.Schedule
        BlockVariant.BEDTIME -> Icons.Filled.Bedtime
        BlockVariant.SCHOOL -> Icons.Filled.School
        BlockVariant.BLOCKED, BlockVariant.CLOSED_NOW -> Icons.Filled.Block
    }
    val title = blockTitle(variant, label)
    val askLabel = askLabelFor(variant)
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(notNowAt) { if (notNowAt > 0L) tapped = false }
    // Waiting from the tap until the parent answers or the child cancels; an ask
    // already waiting from earlier counts too.
    val asked = tapped || waitingAsk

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
            if (face != null) {
                // The child's own character, with what closed the app as a small badge.
                Box(modifier = Modifier.size(136.dp)) {
                    face()
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (night) Color(0xFF0A2E80) else Color.White)
                            .border(2.dp, halo, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
                    }
                }
            } else {
                Box(
                    modifier = Modifier.size(128.dp).clip(CircleShape).background(halo),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(60.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(title, color = fg, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, lineHeight = 30.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                // "You can ask … below" is stale once the ask is sent.
                if (asked) waitingMessage() else blockMessage(variant, label, reason),
                color = sub,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
            )
            if (notNowAt > 0L && !asked) {
                Spacer(Modifier.height(14.dp))
                Text(
                    notNowMessage(),
                    color = fg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (asked) {
            // A status, not a button: a dot and words, with Cancel as the only action.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {},
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(gold))
                Spacer(Modifier.width(10.dp))
                Text(str(R.string.kw_sent_to_your_parent), color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            if (onCancel != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(role = Role.Button) {
                            tapped = false
                            onCancel()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(str(R.string.kw_cancel_ask), color = link, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        } else if (canAsk) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(button)
                    .clickable { tapped = true; onAsk() }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    askLabel,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                )
            }
            if (second != null) {
                Spacer(Modifier.height(10.dp))
                // Two lines: grows with the font instead of cutting the subtitle in half.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(secondBg)
                        .clickable { tapped = true; second.onClick() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(second.title, color = secondFg, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
                        Text(
                            second.subtitle,
                            color = if (dark && !bedtime) Color(0xFFC7D3F0) else Color(0xFF4A5878),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        // Only where there is room for it: on a short screen the title and the ask come first.
        if (stillOpen.isNotEmpty() && LocalConfiguration.current.screenHeightDp >= ROOMY_HEIGHT_DP) {
            Spacer(Modifier.height(12.dp))
            StillOpenCard(stillOpen, night)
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
            Text(str(R.string.kw_go_to_home_screen), color = fg, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Screens at least this tall have room for "Still open for you" under the ask buttons. */
private const val ROOMY_HEIGHT_DP = 700
