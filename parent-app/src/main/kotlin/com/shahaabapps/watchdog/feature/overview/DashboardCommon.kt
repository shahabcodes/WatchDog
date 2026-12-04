package com.shahaabapps.watchdog.feature.overview

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import com.shahaabapps.watchdog.util.MINUTE_MS

/**
 * A subtle "reveal" as a card scrolls into view: fade in + a small upward slide,
 * once per appearance. Driven through graphicsLayer (layer phase, not recomposition)
 * so it stays cheap.
 */
@Composable
internal fun Modifier.dashReveal(): Modifier {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) { anim.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing)) }
    return this.graphicsLayer {
        alpha = anim.value
        translationY = (1f - anim.value) * 20.dp.toPx()
    }
}

@Composable
internal fun DashSection(title: String, guide: String? = null, content: @Composable () -> Unit) {
    Column(modifier = Modifier.dashReveal(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = AppTheme.colors.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                modifier = Modifier.padding(start = Spacing.xs).weight(1f),
            )
            // A section's own live guide (its "?"), where it has one.
            guide?.let { ShowMeHowButton(it) }
        }
        content()
    }
}

internal fun relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return "just now"
    val diff = now - millis
    val mins = diff / MINUTE_MS
    return when {
        mins < 1 -> "just now"
        mins < MINUTES_PER_HOUR -> "$mins min ago"
        mins < MINUTES_PER_DAY -> "${mins / MINUTES_PER_HOUR} h ago"
        else -> "${mins / MINUTES_PER_DAY} d ago"
    }
}

/** "Emma's phone", or "your child's phone" before the child has a name. */
internal fun phoneOf(childName: String): String =
    if (childName.isBlank()) "your child's phone" else "${childName.trim()}'s phone"

/** Waiting asks from the children not on screen (a dot on the switcher). */
internal val LocalOtherAsks = compositionLocalOf { 0 }
