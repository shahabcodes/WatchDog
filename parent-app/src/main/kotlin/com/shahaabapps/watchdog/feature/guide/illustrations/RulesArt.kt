package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.watchdog.feature.guide.GuideWords
import kotlin.math.cos
import kotlin.math.sin

/** A Timer in a gold circle with a ticking ring, above the daily-limit chips. */
@Composable
internal fun AppRulesArt(reduced: Boolean) {
    val p = loop(reduced, 3000)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val sw = 4.dp.toPx()
                val inset = sw / 2f
                drawCircle(Color.White.copy(alpha = 0.14f), radius = size.minDimension / 2f - inset, style = Stroke(sw))
                drawArc(
                    Gold,
                    startAngle = -90f,
                    sweepAngle = 360f * p.value,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - sw, size.height - sw),
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(58.dp).clip(CircleShape).background(Gold),
            ) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = NavyDeep, modifier = Modifier.size(30.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("15m", "30m", "1h").forEach { label ->
                val selected = label == "1h"
                Text(
                    label,
                    color = if (selected) NavyDeep else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) NavyLight else Color.White.copy(alpha = 0.10f))
                        .border(1.dp, if (selected) NavyLight else Color.White.copy(alpha = 0.18f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }
    }
}

/** A child's request card with a gently pulsing gold Approve. */
@Composable
internal fun RequestsArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 1400, hold = 0f, reverse = true, easing = FastOutSlowInEasing)
    WhiteCard(width = 252.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(34.dp).clip(CircleShape).background(Navy.copy(alpha = 0.12f)),
            ) {
                Text(name.first().uppercaseChar().toString(), color = Navy, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "$name is asking…",
                    color = Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(GuideWords.of("15 more minutes · YouTube"), color = Muted, fontSize = 11.sp, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .graphicsLayer {
                        val s = 1f + 0.05f * p.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(Gold),
            ) {
                Text(GuideWords.of("Approve"), color = NavyDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, FieldLine, CircleShape),
            ) {
                Text(GuideWords.of("Not now"), color = Navy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The Bedtime banner: a lilac moon in a 24h ring, gold from 9 PM to 7 AM. */
@Composable
internal fun FocusModesArt(reduced: Boolean) {
    val p = loop(reduced, 3000, easing = FastOutSlowInEasing)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Night)
            .padding(16.dp),
    ) {
        Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val sw = 9.dp.toPx()
                val inset = sw / 2f
                val arcSize = Size(size.width - sw, size.height - sw)
                drawArc(Color.White.copy(alpha = 0.10f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw))
                // 24h dial: midnight at the top, 15° per hour. 9 PM = 225°, 10 hours = 150°.
                val start = -90f + 21 * 15f
                drawArc(Gold, start, 150f, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                val angle = Math.toRadians((start + 150f * p.value).toDouble())
                val r = (size.minDimension - sw) / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    Color.White,
                    radius = 5.dp.toPx(),
                    center = Offset(c.x + r * cos(angle).toFloat(), c.y + r * sin(angle).toFloat()),
                )
            }
            Icon(Icons.Filled.Bedtime, contentDescription = null, tint = Lilac, modifier = Modifier.size(34.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(GuideWords.of("Bedtime"), color = Lilac, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Text("9:00 PM – 7:00 AM", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                "MTWTFSS".forEach { d ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(16.dp).clip(CircleShape).background(Lilac),
                    ) {
                        Text(d.toString(), color = Night, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** A gold Lock inside a shield outline, beside three switches (the last one flips on). */
@Composable
internal fun ProtectionArt(reduced: Boolean) {
    val p = loop(reduced, 2400, reverse = true, easing = FastOutSlowInEasing)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Box(Modifier.size(104.dp, 120.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val sw = 2.dp.toPx()
                val path = shieldPath(size.width - sw, size.height - sw, sw / 2f, sw / 2f)
                drawPath(path, Color.White.copy(alpha = 0.06f))
                drawPath(path, Subtitle, style = Stroke(width = sw))
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.offset(y = (-4).dp).size(56.dp).clip(CircleShape).background(Gold),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = NavyDeep, modifier = Modifier.size(28.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(3) { i ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp, 6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
                    Spacer(Modifier.width(10.dp))
                    SwitchTrack { if (i == 2) p.value else 1f }
                }
            }
        }
    }
}

@Composable
private fun SwitchTrack(on: () -> Float) {
    Box(
        Modifier
            .size(44.dp, 26.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = on()
            drawRoundRect(
                lerp(Color.White.copy(alpha = 0.2f), NavyLight, t),
                cornerRadius = CornerRadius(size.height / 2f),
            )
            val r = size.height / 2f - 3.dp.toPx()
            val x0 = size.height / 2f
            val x1 = size.width - size.height / 2f
            drawCircle(Color.White, radius = r, center = Offset(x0 + (x1 - x0) * t, size.height / 2f))
        }
    }
}

/** An install arrow dropping into a phone, beside a slashed red APK tile. */
@Composable
internal fun AppInstallsArt(reduced: Boolean) {
    val p = loop(reduced, 1800, easing = FastOutSlowInEasing)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Box(Modifier.size(84.dp, 156.dp)) {
            PhoneOutline(70.dp, 110.dp, Modifier.align(Alignment.BottomCenter))
            Icon(
                Icons.Filled.GetApp,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = p.value * 60.dp.toPx()
                        alpha = 0.4f + 0.6f * p.value
                    }
                    .size(40.dp),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(66.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.5.dp, Destructive, RoundedCornerShape(16.dp)),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Android, contentDescription = null, tint = NavyLight, modifier = Modifier.size(26.dp))
                Text("APK", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Canvas(Modifier.fillMaxSize()) {
                val m = 9.dp.toPx()
                drawLine(Destructive, Offset(m, m), Offset(size.width - m, size.height - m), 3.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}
