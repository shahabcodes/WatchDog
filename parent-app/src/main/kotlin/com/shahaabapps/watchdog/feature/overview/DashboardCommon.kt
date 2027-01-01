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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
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
internal fun DashSection(
    title: String,
    modifier: Modifier = Modifier,
    guide: String? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.dashReveal(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = OkWeight.Title,
                modifier = Modifier.padding(start = Spacing.xs).weight(1f),
            )
            // A section's own live guide (its "?"), where it has one.
            guide?.let { ShowMeHowButton(it) }
        }
        content()
    }
}

internal fun relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    if (millis <= 0) return str(R.string.pa_just_now)
    val diff = now - millis
    val mins = diff / MINUTE_MS
    return when {
        mins < 1 -> str(R.string.pa_just_now)
        mins < MINUTES_PER_HOUR -> str(R.string.p_x_min_ago, mins)
        mins < MINUTES_PER_DAY -> str(R.string.p_x_h_ago, mins / MINUTES_PER_HOUR)
        else -> str(R.string.p_x_d_ago, mins / MINUTES_PER_DAY)
    }
}

/**
 * "Emma's phone", or "your child's phone" before the child has a name; "Emma's tablet" or
 * "Emma's computer" once the device has said what [kind] it is.
 */
internal fun phoneOf(childName: String, kind: DeviceKind? = null): String {
    val (whose, yours) = when (kind) {
        DeviceKind.TABLET -> R.string.pr5_x_s_tablet to R.string.pr5_your_childs_tablet
        DeviceKind.COMPUTER -> R.string.pw_x_s_computer to R.string.pw_your_childs_computer
        else -> R.string.p_x_s_phone to R.string.p_your_childs_phone
    }
    return if (childName.isBlank()) str(yours) else str(whose, childName.trim())
}
