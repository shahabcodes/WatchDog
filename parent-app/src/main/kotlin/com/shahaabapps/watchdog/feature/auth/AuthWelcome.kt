package com.shahaabapps.watchdog.feature.auth

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/**
 * The lighthouse scene with its two gold beams glowing and dimming, matching the
 * prototype's slow pulse (opacity ~0.18↔0.42 over ~3.2s). The beams live in their
 * own drawable overlaid exactly on the static scene so only they animate. A still,
 * mid-glow frame is shown when the system has animations disabled.
 */
@Composable
private fun LighthouseScene(modifier: Modifier = Modifier) {
    val reduceMotion = remember {
        try {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ValueAnimator.getDurationScale() == 0f
        } catch (_: Throwable) {
            false
        }
    }
    val beamAlpha = if (reduceMotion) {
        0.32f
    } else {
        val transition = rememberInfiniteTransition(label = "beam")
        transition.animateFloat(
            initialValue = 0.18f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 1600,
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "beamAlpha",
        ).value
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.ic_lighthouse_scene),
            contentDescription = "A lighthouse shining over the sea at night",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Image(
            painter = painterResource(R.drawable.ic_lighthouse_beams),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alpha = beamAlpha,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun WelcomeScreen(onCreateAccount: () -> Unit, onSignIn: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NAVY_DEEP)
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LighthouseScene(modifier = Modifier.fillMaxWidth().height(290.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("WATCH DOG", color = GOLD, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(
                "A guiding light\nfor your family.",
                color = Color.White,
                fontFamily = AppFonts.lighthouse,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 36.sp,
                letterSpacing = (-0.8).sp,
                textAlign = TextAlign.Center,
            )
            Text(
                "See where they are, guide their screen time, and know they got home safe.",
                color = SUBTITLE,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
        GoldButton(text = "Create an account", enabled = true, loading = false, onClick = onCreateAccount)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(BorderStroke(1.5.dp, NAVY_BORDER), RoundedCornerShape(16.dp))
                .clickable(onClick = onSignIn),
            contentAlignment = Alignment.Center,
        ) {
            Text("I already have an account", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "Setting up a child's phone? Open the Shield app on it.",
            color = SUBTITLE,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}
