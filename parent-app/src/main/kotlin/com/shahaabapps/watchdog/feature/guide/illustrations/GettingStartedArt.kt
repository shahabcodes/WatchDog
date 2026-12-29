package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.components.OkSmallButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.RowWords
import com.shahaabapps.watchdog.feature.guide.GuideWords

/** The Okiddo and Okiddo Kids phones linked by a locked gold arc. */
@Composable
internal fun WelcomeArt(reduced: Boolean) {
    val dash = loop(reduced, 1400, hold = 0f)
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f + 12.dp.toPx()
            val dx = 85.dp.toPx()
            val arc = Path().apply {
                moveTo(cx - dx, cy - 52.dp.toPx())
                quadraticTo(cx, cy - 110.dp.toPx(), cx + dx, cy - 52.dp.toPx())
            }
            val on = 6.dp.toPx()
            val off = 5.dp.toPx()
            drawPath(
                arc,
                Gold,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(on, off), phase = -dash.value * (on + off)),
                ),
            )
        }
        Row(
            modifier = Modifier.align(Alignment.Center).offset(y = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhoneOutline(58.dp, 96.dp) { AppDot(Navy) }
            Spacer(Modifier.size(64.dp))
            PhoneOutline(58.dp, 96.dp) { AppDot(KidsOrange) }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 10.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(NavyDeep)
                .border(1.5.dp, Gold, CircleShape),
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Gold, modifier = Modifier.size(12.dp))
        }
    }
}

/** Making the account: the email field over the Create account button. */
@Composable
internal fun AccountArt() {
    Art(width = 360.dp) {
        ArtCard {
            OkField(label = str(R.string.p_email), value = "sam@example.com", onValueChange = {})
            OkButton(str(R.string.p_create_account), onClick = {}, big = false)
        }
    }
}

/** The Pair screen's QR viewport with a gold line sweeping, beside the phone with Okiddo Kids. */
@Composable
internal fun AddChildArt(reduced: Boolean) {
    val p = loop(reduced, 1800, reverse = true, easing = FastOutSlowInEasing)
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(140.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(NavyDeep)
                .border(1.dp, Outline, RoundedCornerShape(28.dp)),
        ) {
            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(64.dp))
            Box(Modifier.size(96.dp).border(4.dp, NavyLight, RoundedCornerShape(16.dp)))
            Box(Modifier.size(96.dp)) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp, start = 10.dp, end = 10.dp)
                        .graphicsLayer { translationY = p.value * 81.dp.toPx() }
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Gold),
                )
            }
        }
        PhoneOutline(64.dp, 108.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppDot(KidsOrange)
                Spacer(Modifier.height(6.dp))
                Text("Okiddo Kids", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Okiddo Kids' Setup list: a light and a name for each step, "Why" once it is on and "Turn on" until then. */
@Composable
internal fun ChildPhoneArt(reduced: Boolean) {
    val p = loop(reduced, 4000)
    val done by remember(p) { derivedStateOf { if (reduced) SETUP_STEPS.size else 1 + (p.value * SETUP_STEPS.size).toInt() } }
    Art(width = 400.dp) {
        ListCard {
            SETUP_STEPS.forEachIndexed { i, (title, why) ->
                if (i > 0) HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(horizontal = 16.dp))
                SetupRow(GuideWords.of(title), GuideWords.of(why), on = i < done)
            }
        }
    }
}

/** The first steps of the list, as Okiddo Kids names them. */
private val SETUP_STEPS = listOf(
    "Closing apps" to "Accessibility",
    "Screen time" to "Usage access",
    "Location, all the time" to "So they know you got there",
)

@Composable
private fun SetupRow(title: String, why: String, on: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (on) LIGHT_ON else LIGHT_OFF))
        RowWords(title, why, Modifier.weight(1f))
        if (on) {
            OkSmallButton(GuideWords.of("Why"), onClick = {})
        } else {
            OkSmallButton(GuideWords.of("Turn on"), onClick = {}, filled = true)
        }
    }
}

/** A step's light: green once it is on, red until then. */
private val LIGHT_ON = Color(0xFF0C8F72)
private val LIGHT_OFF = Color(0xFFE8513B)

/** An app's round icon inside a drawn phone: the mark on blue (Okiddo) or on orange (Okiddo Kids). */
@Composable
internal fun AppDot(fill: Color) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(32.dp).clip(CircleShape).background(fill)) {
        Image(
            painter = painterResource(R.drawable.ic_okiddo_mark),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(22.dp),
        )
    }
}

private val KidsOrange = Color(0xFFF08A24)
