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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.watchdog.feature.guide.GuideWords

/** A mini Home hero: map grid, pulsing child dot, name pill and the bell with its dot. */
@Composable
internal fun HomeArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 1600, hold = 0f)
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 36.dp, bottomEnd = 36.dp)
    Box(
        Modifier
            .size(260.dp, 150.dp)
            .clip(shape)
            .background(Color(0xFFE8EEF8)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 22.dp.toPx()
            var x = 0f
            while (x < size.width) { drawLine(Color(0xFFCBD6EC), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx()); x += step }
            var y = 0f
            while (y < size.height) { drawLine(Color(0xFFCBD6EC), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += step }
            drawLine(Color.White, Offset(0f, size.height * 0.8f), Offset(size.width, size.height * 0.3f), 7.dp.toPx())
            drawLine(Color.White, Offset(size.width * 0.35f, 0f), Offset(size.width * 0.55f, size.height), 6.dp.toPx())
            val c = Offset(size.width * 0.5f, size.height * 0.56f)
            drawCircle(Navy.copy(alpha = 0.45f * (1f - p.value)), radius = 8.dp.toPx() + p.value * 20.dp.toPx(), center = c)
            drawCircle(Color.White, radius = 9.dp.toPx(), center = c)
            drawCircle(Navy, radius = 6.dp.toPx(), center = c)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, FieldLine, CircleShape)
                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).clip(CircleShape).background(Navy.copy(alpha = 0.16f)),
            ) {
                Text(name.first().uppercaseChar().toString(), color = Navy, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                " $name ▾",
                color = Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = MaxNameWidth),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.White),
        ) {
            Icon(Icons.Filled.Notifications, contentDescription = null, tint = Navy, modifier = Modifier.size(16.dp))
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Warn),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(44.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                    ),
                ),
        )
        Text(
            GuideWords.of("At Home"),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 10.dp),
        )
    }
}

/** Keeps a long child name from pushing the bell off the mini hero. */
private val MaxNameWidth = 96.dp

/** The four quick-action tiles; Ring sends out two expanding gold waves. */
@Composable
internal fun QuickActionsArt(reduced: Boolean) {
    val p = loop(reduced, 1800, hold = 0.35f)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(64.dp)) {
                repeat(2) { k ->
                    val q = (p.value + k * 0.5f) % 1f
                    drawCircle(
                        Gold.copy(alpha = (1f - q) * 0.6f),
                        radius = size.minDimension / 2f + q * 22.dp.toPx(),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
            QuickTile(GuideWords.of("Ring"), Icons.Filled.NotificationsActive, primary = true)
        }
        QuickTile(GuideWords.of("Locate"), Icons.Filled.MyLocation)
        QuickTile(GuideWords.of("Refresh"), Icons.Filled.Refresh)
        QuickTile(GuideWords.of("Focus times"), Icons.Filled.Bedtime)
    }
}

@Composable
private fun QuickTile(label: String, icon: ImageVector, primary: Boolean = false) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(64.dp)
            .clip(shape)
            .background(if (primary) Navy else Color.White)
            .border(1.dp, if (primary) Outline else FieldLine, shape),
    ) {
        Icon(icon, contentDescription = null, tint = if (primary) Gold else Navy, modifier = Modifier.size(22.dp))
        Text(label, color = if (primary) Color.White else Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Three StatusChip-style health pills; the location dot breathes. */
@Composable
internal fun PhoneHealthArt(reduced: Boolean) {
    val p = loop(reduced, 1400, reverse = true, easing = FastOutSlowInEasing)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HealthPill(Icons.Filled.CheckCircle, SuccessOnNavy, GuideWords.of("Location"), GuideWords.of("Updating")) { p.value }
        HealthPill(Icons.Filled.BatteryStd, Gold, GuideWords.of("Battery"), "82%")
        HealthPill(Icons.Filled.Thermostat, NavyLight, GuideWords.of("Temperature"), GuideWords.of("Normal"))
    }
}

@Composable
private fun HealthPill(
    icon: ImageVector,
    color: Color,
    label: String,
    value: String,
    dotAlpha: () -> Float = { 1f },
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .width(236.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Box(
            Modifier
                .size(7.dp)
                .graphicsLayer { alpha = 0.35f + 0.65f * dotAlpha() }
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(8.dp))
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Three tilted screenshots; the front one flashes like a fresh capture. */
@Composable
internal fun ScreenCaptureArt(reduced: Boolean) {
    val p = loop(reduced, 2200)
    Box(Modifier.size(220.dp, 160.dp), contentAlignment = Alignment.Center) {
        listOf(Triple(-6f, -30.dp, 0.45f), Triple(6f, 30.dp, 0.65f)).forEach { (angle, dx, a) ->
            Box(
                Modifier
                    .offset(x = dx)
                    .graphicsLayer { rotationZ = angle }
                    .size(78.dp, 136.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = a)),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(78.dp, 136.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White),
        ) {
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(6.dp)).background(NavyLight.copy(alpha = 0.35f)))
                Box(Modifier.fillMaxWidth(0.8f).height(5.dp).clip(CircleShape).background(FieldLine))
                Box(Modifier.fillMaxWidth(0.6f).height(5.dp).clip(CircleShape).background(FieldLine))
            }
            Icon(Icons.Filled.Screenshot, contentDescription = null, tint = Navy, modifier = Modifier.padding(top = 34.dp).size(26.dp))
            // Capture flash: bright for the first sixth of the loop, then gone.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val v = p.value
                        alpha = if (v < 0.16f) (1f - v / 0.16f) * 0.9f else 0f
                    }
                    .background(Color.White),
            )
        }
        Text(
            "just now",
            color = NavyDeep,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 34.dp, bottom = 6.dp)
                .clip(CircleShape)
                .background(Gold)
                .padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}
