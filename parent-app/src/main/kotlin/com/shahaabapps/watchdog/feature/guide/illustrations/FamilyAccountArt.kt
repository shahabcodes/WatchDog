package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.watchdog.feature.guide.GuideWords

/** Three notification cards arriving in turn: arrival, request, protection. */
@Composable
internal fun AlertsArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 3600)
    val items = listOf(
        Triple(Success, "$name arrived at School", "now"),
        Triple(Gold, "$name is asking for more time", "2m"),
        Triple(Destructive, GuideWords.of("Okiddo Kids protection changed"), "5m"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.width(256.dp)) {
        items.forEachIndexed { i, (dot, text, time) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val t = (p.value * 4f - i).coerceIn(0f, 1f)
                        alpha = t
                        translationY = (1f - t) * -12.dp.toPx()
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(8.dp))
                Text(
                    text,
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(time, color = Muted, fontSize = 10.sp)
            }
        }
    }
}

/** Two parents linked to one child, with People and restore (QR) badges. */
@Composable
internal fun ManageChildrenArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 1200, hold = 0f)
    Box(Modifier.size(250.dp, 150.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val child = Offset(190.dp.toPx(), 75.dp.toPx())
            val on = 6.dp.toPx()
            val off = 5.dp.toPx()
            listOf(Offset(40.dp.toPx(), 40.dp.toPx()), Offset(40.dp.toPx(), 110.dp.toPx())).forEach { parent ->
                drawLine(
                    Gold,
                    parent,
                    child,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(on, off), phase = -p.value * (on + off)),
                )
            }
        }
        Avatar(name = "Alex", photoUrl = null, size = 48.dp, modifier = Modifier.offset(16.dp, 16.dp))
        Avatar(name = "Jo", photoUrl = null, size = 48.dp, modifier = Modifier.offset(16.dp, 86.dp))
        Box(Modifier.offset(160.dp, 45.dp)) {
            Avatar(name = name, photoUrl = null, size = 60.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(6.dp, 6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Gold)
                    .border(2.dp, NavyDeep, CircleShape),
            ) {
                Icon(Icons.Filled.People, contentDescription = null, tint = NavyDeep, modifier = Modifier.size(14.dp))
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(8.dp, (-6).dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, NavyDeep, CircleShape),
            ) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = Navy, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** The System / Light / Dark track (thumb stepping across) above three map swatches. */
@Composable
internal fun SettingsArt(reduced: Boolean) {
    val p = loop(reduced, 4500, hold = 0f)
    val index by remember(p) { derivedStateOf { (p.value * 3f).toInt().coerceIn(0, 2) } }
    val thumbX by animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = if (reduced) tween(0) else tween(320, easing = FastOutSlowInEasing),
        label = "guideSegment",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            Modifier
                .size(240.dp, 40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .padding(3.dp),
        ) {
            Box(
                Modifier
                    .graphicsLayer { translationX = thumbX * 78.dp.toPx() }
                    .size(78.dp, 34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
            )
            Row(Modifier.fillMaxSize()) {
                listOf(GuideWords.of("System"), GuideWords.of("Light"), GuideWords.of("Dark")).forEachIndexed { i, label ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            color = if (i == index) NavyDeep else Subtitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MapSwatch(GuideWords.of("Standard"), Color(0xFFE8EEF8), Color.White, Navy, selected = true)
            MapSwatch(GuideWords.of("Bright"), Color(0xFFF6F1E4), Color(0xFFFFD98A), Navy)
            MapSwatch(GuideWords.of("Dark"), Night, Outline, NavyLight)
        }
    }
}

@Composable
private fun MapSwatch(label: String, ground: Color, road: Color, pin: Color, selected: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier
                .size(68.dp, 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, if (selected) Gold else Color.Transparent, RoundedCornerShape(12.dp)),
        ) {
            drawRect(ground)
            drawLine(road, Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.25f), 5.dp.toPx())
            drawLine(road, Offset(size.width * 0.3f, 0f), Offset(size.width * 0.45f, size.height), 4.dp.toPx())
            drawCircle(pin, radius = 5.dp.toPx(), center = Offset(size.width * 0.62f, size.height * 0.48f))
        }
        Text(label, color = Subtitle, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A VerifiedUser glyph over six OTP boxes filling in, beside masked backup codes. */
@Composable
internal fun SecurityArt(reduced: Boolean) {
    val p = loop(reduced, 3000)
    val filled by remember(p) { derivedStateOf { (p.value * 7f).toInt().coerceAtMost(6) } }
    val digits = "482915"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Gold, modifier = Modifier.size(40.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(6) { i ->
                    val on = reduced || i < filled
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(24.dp, 30.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.5.dp, if (on) Gold else NavyLight.copy(alpha = 0.6f), RoundedCornerShape(7.dp)),
                    ) {
                        if (on) Text(digits[i].toString(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(5) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(2) {
                        Text(
                            "••••",
                            color = Subtitle,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

/** A six-line diagnostics log with red, amber and grey level dots, written line by line. */
@Composable
internal fun DiagnosticsArt(reduced: Boolean) {
    val p = loop(reduced, 3000)
    val levels = listOf(Destructive, Grey, LogAmber, Grey, Grey, LogAmber)
    val widths = listOf(0.9f, 0.65f, 0.8f, 0.5f, 0.72f, 0.6f)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(250.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        levels.forEachIndexed { i, dot ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = (p.value * 7f - i).coerceIn(0f, 1f) },
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(8.dp))
                Text("12:0${9 - i}", color = Subtitle, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth(widths[i])
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f)),
                )
            }
        }
    }
}
