package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.LottieAnim

/** Lighthouse-styled "child connected" success screen after first pairing. */
@Composable
internal fun ConnectedChildScreen(childName: String?, onContinue: () -> Unit, onTour: () -> Unit) {
    val navy = Color(0xFF00133F)
    val gold = Color(0xFFF5B83D)
    val subtitle = Color(0xFFC7D3F0)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(navy)
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // The lighthouse, with a one-time tick and confetti burst over it.
        var celebrating by remember { mutableStateOf(true) }
        Box(modifier = Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.ic_lighthouse_scene),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = celebrating,
                exit = fadeOut(),
            ) {
                LottieAnim(
                    anim = Anim.CONFETTI_CHECK,
                    loop = false,
                    onFinished = { celebrating = false },
                    modifier = Modifier.size(220.dp),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("ALL SET", color = gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(
                "${childName?.ifBlank { null } ?: "Your child"} is connected",
                color = Color.White,
                fontFamily = AppFonts.lighthouse,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.7).sp,
                textAlign = TextAlign.Center,
            )
            Text(
                "Okiddo Kids is running on their phone. You can adjust their rules any time.",
                color = subtitle,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(gold)
                .clickable(onClick = onContinue),
            contentAlignment = Alignment.Center,
        ) {
            Text("Go to the dashboard", color = navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        // Borderless secondary action, white on navy (the accent text button would vanish here).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onTour),
            contentAlignment = Alignment.Center,
        ) {
            Text("Take the tour", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
