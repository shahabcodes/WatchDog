package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.shortDuration
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.MapRoundButton
import com.shahaabapps.watchdog.feature.geofence.PIN_RED
import com.shahaabapps.watchdog.feature.usage.AppCard
import com.shahaabapps.watchdog.feature.usage.AppRow

/** A circular place around a School pin, a drawn 4-point area, and the Map's Places and Add tools. */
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
            val c = Offset(size.width * 0.24f, size.height * 0.5f)
            val r = 44.dp.toPx()
            drawCircle(NavyLight.copy(alpha = 0.2f), radius = r, center = c)
            drawCircle(NavyLight, radius = r, center = c, style = Stroke(width = 1.5.dp.toPx()))
            drawCircle(
                NavyLight.copy(alpha = 0.5f * (1f - p.value)),
                radius = r * (1f + 0.3f * p.value),
                center = c,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            val pts = listOf(
                Offset(size.width * 0.52f, size.height * 0.28f),
                Offset(size.width * 0.74f, size.height * 0.22f),
                Offset(size.width * 0.76f, size.height * 0.72f),
                Offset(size.width * 0.55f, size.height * 0.8f),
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
                .offset(x = w * 0.24f - 16.dp, y = h * 0.5f - 16.dp)
                .size(32.dp)
                .clip(CircleShape)
                .background(Gold),
        ) {
            Icon(OkIcons.School, contentDescription = null, tint = NavyDeep, modifier = Modifier.size(18.dp))
        }
        // The Map's own tools, at its end edge: saved places, and adding one.
        Art(width = 62.dp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp), scale = RAIL_SCALE) {
            MapRoundButton(OkIcons.Pin, str(R.string.p_places), onClick = {}, label = str(R.string.p_places), tint = PIN_RED)
            MapRoundButton(OkIcons.Plus, str(R.string.p_add_a_place), onClick = {}, label = str(R.string.px_add))
        }
    }
}

private const val RAIL_SCALE = 0.78f

/** A day's route drawing itself in green, numbered stops, a dashed gap, and the day strip under the map. */
@Composable
internal fun TodayHistoryArt(reduced: Boolean) {
    val p = loop(reduced, 3200, easing = FastOutSlowInEasing)
    val measurer = rememberTextMeasurer()
    val card = AppTheme.colors.card
    val way = AppTheme.colors.strongLine
    val stay = AppTheme.colors.accent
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
        // The day as one strip: a block for each stay, a thin line for the way between, and the handle.
        val left = w * 0.04f
        val right = w * 0.96f
        val stripH = 20.dp.toPx()
        drawRoundRect(
            card,
            topLeft = Offset(left, trackY - stripH / 2f),
            size = Size(right - left, stripH),
            cornerRadius = CornerRadius(stripH / 2f),
        )
        drawLine(way, Offset(left + stripH / 2f, trackY), Offset(right - stripH / 2f, trackY), 3.dp.toPx(), cap = StrokeCap.Round)
        STAYS.forEach { (from, to) ->
            drawRoundRect(
                stay,
                topLeft = Offset(left + (right - left) * from, trackY - STAY_HEIGHT.toPx() / 2f),
                size = Size((right - left) * (to - from), STAY_HEIGHT.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
        val progressX = left + (right - left) * (STRIP_FROM + STRIP_RUN * p.value)
        drawCircle(card, radius = 12.dp.toPx(), center = Offset(progressX, trackY))
        drawCircle(stay, radius = 8.dp.toPx(), center = Offset(progressX, trackY))
    }
}

/** Where the stays lie along the strip, as shares of the day shown. */
private val STAYS = listOf(0.06f to 0.3f, 0.42f to 0.6f, 0.78f to 0.94f)
private val STAY_HEIGHT = 12.dp
private const val STRIP_FROM = 0.08f
private const val STRIP_RUN = 0.5f

/** The Apps page in small: today's total, the bar sliced by app, and one app with its switch. */
@Composable
internal fun ActivityArt(reduced: Boolean) {
    val p = loop(reduced, 2600, easing = FastOutSlowInEasing)
    val dark = AppTheme.colors.dark
    val app = AppRow(
        app = InstalledApp(packageName = "com.google.android.youtube", label = "YouTube"),
        minutes = SAMPLE_USED_MINUTES,
        rule = AppRule(packageName = "com.google.android.youtube", appLabel = "YouTube", dailyLimitMinutes = SAMPLE_LIMIT_MINUTES),
    )
    Art(width = 400.dp) {
        ArtCard {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    shortDuration(SAMPLE_TOTAL_MINUTES),
                    style = OkType.bigNumber.copy(fontSize = 38.sp, lineHeight = 40.sp, fontWeight = OkWeight.Title),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    str(R.string.pz_today_small),
                    style = OkType.body.copy(fontSize = 15.sp),
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(start = 9.dp, bottom = 5.dp),
                )
            }
            // The day's bar, as Apps draws it: a slice for each app, growing in.
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .graphicsLayer {
                        scaleX = p.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(RoundedCornerShape(8.dp)),
            ) {
                SLICES.forEachIndexed { i, share ->
                    Box(Modifier.weight(share).fillMaxHeight().background(ChildColor.at(i).ink(dark)))
                }
            }
        }
        AppCard(
            row = app,
            first = true,
            last = true,
            allowedUntilMillis = 0L,
            showInstalled = false,
            switchReady = true,
            onClick = {},
            onSetOpen = {},
        )
    }
}

private const val SAMPLE_TOTAL_MINUTES = 192
private const val SAMPLE_USED_MINUTES = 41
private const val SAMPLE_LIMIT_MINUTES = 60
private val SLICES = listOf(0.34f, 0.26f, 0.2f, 0.12f, 0.08f)
