package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.School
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.watchdog.feature.guide.GuideWords

/** A circular geofence around a School pin, and a drawn 4-point area. */
@Composable
internal fun MapPlacesArt(reduced: Boolean) {
    val p = loop(reduced, 2000, hold = 0f)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            val step = 26.dp.toPx()
            val gridColor = Color.White.copy(alpha = 0.06f)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                y += step
            }
            val c = Offset(size.width * 0.32f, size.height * 0.5f)
            val r = 50.dp.toPx()
            drawCircle(NavyLight.copy(alpha = 0.2f), radius = r, center = c)
            drawCircle(NavyLight, radius = r, center = c, style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(
                NavyLight.copy(alpha = 0.5f * (1f - p.value)),
                radius = r * (1f + 0.3f * p.value),
                center = c,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            val pts = listOf(
                Offset(size.width * 0.62f, size.height * 0.28f),
                Offset(size.width * 0.88f, size.height * 0.22f),
                Offset(size.width * 0.9f, size.height * 0.72f),
                Offset(size.width * 0.66f, size.height * 0.8f),
            )
            val poly = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(poly, Gold.copy(alpha = 0.12f))
            drawPath(poly, Gold, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))
            pts.forEach {
                drawCircle(Color.White, radius = 4.5.dp.toPx(), center = it)
                drawCircle(Gold, radius = 4.5.dp.toPx(), center = it, style = Stroke(width = 1.5.dp.toPx()))
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = w * 0.32f - 16.dp, y = h * 0.5f - 16.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(Gold),
        ) {
            Icon(Icons.Filled.School, contentDescription = null, tint = NavyDeep, modifier = Modifier.size(18.dp))
        }
    }
}

/** A day's route drawing itself in green, numbered stops, a dashed gap and a playback bar. */
@Composable
internal fun TodayHistoryArt(reduced: Boolean) {
    val p = loop(reduced, 3200, easing = FastOutSlowInEasing)
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        val w = size.width
        val trackY = size.height - 24.dp.toPx()
        val top = 18.dp.toPx()
        val hh = trackY - 24.dp.toPx() - top
        fun pt(fx: Float, fy: Float) = Offset(w * fx, top + hh * fy)
        val s0 = pt(0.07f, 0.8f)
        val s1 = pt(0.3f, 0.15f)
        val s2 = pt(0.52f, 0.72f)
        val g = pt(0.66f, 0.42f)
        val s3 = pt(0.9f, 0.18f)
        val travelled = Path().apply {
            moveTo(s0.x, s0.y)
            cubicTo(w * 0.12f, top + hh * 0.2f, w * 0.2f, top, s1.x, s1.y)
            cubicTo(w * 0.38f, top + hh * 0.3f, w * 0.42f, top + hh * 0.9f, s2.x, s2.y)
        }
        val ahead = Path().apply {
            moveTo(g.x, g.y)
            cubicTo(w * 0.74f, top + hh * 0.2f, w * 0.8f, top + hh * 0.5f, s3.x, s3.y)
        }
        val line = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(travelled, NavyLight, style = line)
        drawPath(ahead, NavyLight, style = line)
        drawLine(
            Grey,
            s2,
            g,
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
        )
        val measure = PathMeasure().apply { setPath(travelled, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * p.value, drawn, true)
        drawPath(drawn, Success, style = line)
        drawCircle(Color.White, radius = 5.dp.toPx(), center = s0)
        listOf(s1, s2, s3).forEachIndexed { i, s ->
            drawCircle(Gold, radius = 11.dp.toPx(), center = s)
            drawCircle(NavyDeep, radius = 11.dp.toPx(), center = s, style = Stroke(width = 1.5.dp.toPx()))
            val label = measurer.measure("${i + 1}", TextStyle(color = NavyDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            drawText(label, topLeft = Offset(s.x - label.size.width / 2f, s.y - label.size.height / 2f))
        }
        // Playback bar with white stop ticks.
        val left = w * 0.04f
        val right = w * 0.96f
        val barH = 6.dp.toPx()
        drawRoundRect(
            Color.White.copy(alpha = 0.22f),
            topLeft = Offset(left, trackY - barH / 2f),
            size = Size(right - left, barH),
            cornerRadius = CornerRadius(barH / 2f),
        )
        val progressX = left + (right - left) * 0.55f * p.value
        drawRoundRect(
            Gold,
            topLeft = Offset(left, trackY - barH / 2f),
            size = Size(progressX - left, barH),
            cornerRadius = CornerRadius(barH / 2f),
        )
        listOf(0.22f, 0.5f, 0.82f).forEach { f ->
            val tx = left + (right - left) * f
            drawLine(Color.White, Offset(tx, trackY - 6.dp.toPx()), Offset(tx, trackY + 6.dp.toPx()), 2.dp.toPx(), cap = StrokeCap.Round)
        }
        drawCircle(Color.White, radius = 7.dp.toPx(), center = Offset(progressX, trackY))
    }
}

/** Home's screen-time card: five usage bars in the usage palette, growing in. */
@Composable
internal fun ActivityArt(reduced: Boolean) {
    val p = loop(reduced, 2600, easing = FastOutSlowInEasing)
    val fractions = listOf(0.92f, 0.7f, 0.5f, 0.34f, 0.18f)
    WhiteCard(width = 240.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                GuideWords.of("Screen time today"),
                color = Muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text("3h 12m", color = Navy, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fractions.forEachIndexed { i, f ->
                val color = UsagePalette[i % UsagePalette.size]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(18.dp).clip(RoundedCornerShape(6.dp)).background(color))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(FieldLine.copy(alpha = 0.6f))) {
                        Box(
                            Modifier
                                .fillMaxWidth(f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = p.value
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .clip(CircleShape)
                                .background(color),
                        )
                    }
                }
            }
        }
    }
}
