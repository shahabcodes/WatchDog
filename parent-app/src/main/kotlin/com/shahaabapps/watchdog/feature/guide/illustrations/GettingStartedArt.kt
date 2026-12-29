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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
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
import com.shahaabapps.watchdog.R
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

/** Sign-up card: two fields, the 4-step strength meter filling, and six OTP boxes. */
@Composable
internal fun AccountArt(reduced: Boolean) {
    val p = loop(reduced, 2400)
    val filled by remember(p) { derivedStateOf { (p.value * 4f).toInt().coerceIn(1, 4) } }
    val strength = listOf(Destructive, Warn, StrengthAmber, Success)
    WhiteCard(width = 214.dp) {
        repeat(2) { i ->
            Box(
                Modifier
                    .fillMaxWidth(if (i == 0) 1f else 0.85f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(FieldFill)
                    .border(1.dp, FieldLine, RoundedCornerShape(7.dp)),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            strength.forEachIndexed { i, c ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (i < filled) c else FieldLine),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(6) { i ->
                Box(
                    Modifier
                        .size(24.dp, 28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (i == 0) Gold else FieldFill)
                        .border(1.dp, if (i == 0) Gold else FieldLine, RoundedCornerShape(7.dp)),
                )
            }
        }
    }
}

/** The Pair screen's QR viewport with a gold line sweeping, beside Shield's phone. */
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
                ShieldMark(Modifier.size(30.dp, 34.dp))
                Spacer(Modifier.height(6.dp))
                Text("Okiddo Kids", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Shield's SET UP checklist, each row turning into a green "On" chip in turn. */
@Composable
internal fun ChildPhoneArt(reduced: Boolean) {
    val p = loop(reduced, 4000)
    val done by remember(p) { derivedStateOf { (p.value * 5f).toInt() } }
    val rows = listOf(GuideWords.of("Usage access"), GuideWords.of("Accessibility"), GuideWords.of("Location"), GuideWords.of("Battery"))
    WhiteCard(width = 232.dp) {
        rows.forEachIndexed { i, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    color = Ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (reduced || i < done) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clip(CircleShape).background(Success).padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                        Text(" On", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        GuideWords.of("Enable"),
                        color = Navy,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, Navy, CircleShape)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/** An app's round icon inside a drawn phone: the mark on blue (Okiddo) or on orange (Okiddo Kids). */
@Composable
private fun AppDot(fill: Color) {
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
