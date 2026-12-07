package com.shahaabapps.watchdog.feature.guide

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseColors
import com.shahaabapps.watchdog.R

// ---- Navy hero pages and controls ---------------------------------------------------

// How many navy guide pages are showing; two overlap while one replaces the other.
private var navyPages = 0

/**
 * White status-bar icons while a navy guide page shows, whatever the app's theme:
 * dark icons on the navy header hid the clock and battery. When the last navy page
 * goes, the icons follow the app's theme again.
 */
@Composable
internal fun NavyStatusBar() {
    val view = LocalView.current
    val themeLight = MaterialTheme.colorScheme.background.luminance() >= HALF
    DisposableEffect(view, themeLight) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        navyPages++
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            navyPages--
            if (navyPages == 0) controller?.isAppearanceLightStatusBars = themeLight
        }
    }
}

private const val HALF = 0.5f

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * The full-navy hero page (as on Welcome and the Connected screen): lighthouse
 * scene, gold eyebrow, big white headline, subtitle, and the CTAs at the bottom.
 * Scrolls when the screen is short or the font is large.
 */
@Composable
internal fun GuideHeroPage(
    eyebrow: String,
    headline: String,
    subtitle: String,
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String?,
    onSecondary: () -> Unit,
    onClose: () -> Unit,
) {
    NavyStatusBar()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LighthouseColors.NavyDeep),
    ) {
        val wide = maxWidth >= 600.dp
        val minHeight = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    NavyCircleButton(Icons.Filled.Close, contentDescription = "Close the guide", onClick = onClose)
                }
                GuideLighthouseScene(Modifier.fillMaxWidth().height(260.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(eyebrow, color = AppTheme.colors.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(
                        headline,
                        color = Color.White,
                        style = if (wide) {
                            MaterialTheme.typography.displayLarge
                        } else {
                            MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp, lineHeight = 36.sp)
                        },
                        letterSpacing = (-0.8).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(subtitle, color = LighthouseColors.Subtitle, fontSize = 15.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.weight(1f))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NavyGoldButton(primaryText, onPrimary)
                    if (secondaryText != null) NavyOutlineButton(secondaryText, onSecondary)
                }
            }
        }
    }
}

/**
 * The lighthouse scene with its beams glowing 0.18↔0.42 over 1.6s, as on Welcome.
 * Holds a still mid-glow (0.32) when animations are off.
 */
@Composable
private fun GuideLighthouseScene(modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val beamAlpha = if (reduced) {
        0.32f
    } else {
        rememberInfiniteTransition(label = "guideBeam").animateFloat(
            initialValue = 0.18f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "guideBeamAlpha",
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

/** 56dp gold CTA on navy; shrinks to 0.96 while pressed (no ripple), like the auth GoldButton. */
@Composable
private fun NavyGoldButton(text: String, onClick: () -> Unit) {
    val reduced = rememberReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && !reduced) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "guideCtaScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.colors.gold)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
    ) {
        Text(text, color = AppTheme.colors.onGold, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** 56dp outline button on navy (1.5dp border, white text), like "I already have an account". */
@Composable
private fun NavyOutlineButton(text: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(1.5.dp, LighthouseColors.Outline), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
    ) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** The 44dp outlined circle button used on navy headers (back, list, close). */
@Composable
internal fun NavyCircleButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(BorderStroke(1.5.dp, LighthouseColors.Outline), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}
