package com.shahaabapps.shield.feature.kid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.LocalChildCharacters
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MILLIS_PER_MINUTE
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.ask.grantedMinutes
import kotlinx.coroutines.delay

// "More time arrives": a parent said yes (or gave time unasked) while Okiddo Kids is open.
// It only tells the child; what is allowed is decided elsewhere.

/** How long the news stays up when it is not tapped away. */
private const val GIFT_SHOWN_MS = 3_000L

/** The page fades in over this long. */
private const val GIFT_FADE_MS = 250

/** Whether [grant] still gives something at [nowMillis]: old news is not shown as new. */
internal fun giftStillOn(grant: TimeRequest, nowMillis: Long): Boolean {
    val from = if (grant.respondedAtMillis > 0) grant.respondedAtMillis else grant.createdAtMillis
    return from + grantedMinutes(grant) * MILLIS_PER_MINUTE > nowMillis
}

/** The second line: which app opened again, that the child can stay up, or that it is for every app. */
internal fun giftLine(grant: TimeRequest): String = when {
    grant.kind == RequestKind.EXTEND_BEDTIME -> str(R.string.kv_you_can_stay_up)
    grant.appLabel.isNotBlank() -> str(R.string.kv_x_is_open_again, grant.appLabel)
    else -> str(R.string.kv_for_your_apps)
}

/** The whole screen in blue: the child, the app, "+30 min" and what it is for. A tap, or a few seconds, closes it. */
@Composable
internal fun KidGift(grant: TimeRequest, look: KidLook, app: KidApp?, onDone: () -> Unit) {
    LaunchedEffect(grant.id) {
        delay(GIFT_SHOWN_MS)
        onDone()
    }
    // It fades in over the page that was open; at once when the phone asks for less motion.
    val still = rememberReducedMotion()
    val shown = remember(grant.id) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(grant.id) { shown.animateTo(1f, tween(GIFT_FADE_MS)) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown.value }
            .background(Brush.verticalGradient(listOf(GIFT_TOP, GIFT_END)))
            .clickable(onClickLabel = str(R.string.k_close), onClick = onDone)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Box(Modifier.size(width = 330.dp, height = 300.dp)) {
            CompositionLocalProvider(
                LocalChildPhotos provides (look.photo?.let { mapOf(look.childId to it) } ?: emptyMap()),
                LocalChildCharacters provides mapOf(look.childId to look.character),
            ) {
                ChildFigure(childKey = look.childId, width = 310.dp, modifier = Modifier.align(Alignment.TopCenter))
            }
            if (app != null) {
                KidAppIcon(
                    app.iconBase64,
                    app.label,
                    size = 92.dp,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp).softShadow(10.dp, GIFT_ICON),
                )
            }
        }
        Text(
            str(R.string.kv_plus_x, longDur(grantedMinutes(grant))),
            color = Color.White,
            fontSize = 62.sp,
            lineHeight = 64.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 44.dp),
        )
        Text(
            giftLine(grant),
            color = Color.White,
            fontSize = 21.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )
    }
}

private val GIFT_TOP = Color(0xFF2F7BFF)
private val GIFT_END = Color(0xFF7DB8FF)
private val GIFT_ICON = RoundedCornerShape(26.dp)
