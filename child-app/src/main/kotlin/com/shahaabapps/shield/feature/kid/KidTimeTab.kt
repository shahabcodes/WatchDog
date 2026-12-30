package com.shahaabapps.shield.feature.kid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.isAppDark
import java.text.DateFormat
import java.util.Date

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val NAVY: Color @Composable get() = kidColors.ink
private val MUTED: Color @Composable get() = kidColors.muted

@Composable
internal fun KidTime(state: KidUiState) {
    var week by remember { mutableStateOf(false) }
    // What was used today, and the apps with a limit or closed by a parent (so the list says so here too).
    val rows = state.apps.filter { it.minutes > 0 || it.limitMinutes != null || it.blocked }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .kidWash()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp + LocalKidMenuInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KidPageTitle(str(R.string.k_my_time))
        KidSegRow {
            KidSeg(str(R.string.k_today), !week, Modifier.weight(1f)) { week = false }
            KidSeg(str(R.string.k_last_7_days), week, Modifier.weight(1f)) { week = true }
        }
        if (!week) {
            BigTime(if (state.loading) NOT_LOADED else longDur(state.totalMinutes), str(R.string.kz_so_far_today))
            if (state.loading) {
                // Not loaded yet is not "nothing tracked".
                KidLoadingCard(str(R.string.k_loading_your_time))
            } else if (rows.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(Shapes.listCard)
                        .background(kidColors.card)
                        .padding(vertical = 34.dp, horizontal = 20.dp),
                ) {
                    KidIconBox(OkIcons.Clock, KidHues.Blue, size = 88.dp)
                    Text(str(R.string.kz_nothing_yet_today), color = NAVY, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text(str(R.string.k_your_apps_show_up_here_as_you_use), color = MUTED, fontSize = 16.sp)
                }
            } else {
                AppBar(rows)
                val most = rows.maxOf { it.minutes }.coerceAtLeast(1)
                KidCard {
                    rows.forEachIndexed { index, app ->
                        // Each app keeps its own bar while the list changes order.
                        key(app.packageName) { TimeRow(app, most, divider = index > 0) }
                    }
                }
            }
        } else if (state.loading) {
            BigTime(NOT_LOADED, str(R.string.kz_this_week_small))
            KidLoadingCard(str(R.string.k_loading_your_week))
        } else {
            BigTime(longDur(state.weekly.sumOf { it.minutes }), str(R.string.kz_this_week_small))
            WeekBars(state.weekly)
        }
        // Bedtime and school, so the day is predictable.
        ScheduleCard(focus = state.focus.takeUnless { state.loading })
    }
}

/** The big number with a few small words after it, on one line. */
@Composable
private fun BigTime(value: String, words: String) {
    Row {
        Text(
            value,
            color = NAVY,
            fontSize = 38.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.alignByBaseline(),
        )
        Text(words, color = MUTED, fontSize = 15.sp, modifier = Modifier.padding(start = 9.dp).alignByBaseline())
    }
}

/**
 * One strip for today, a piece for each app as wide as its share and in that app's own colour
 * (the colour its icon is mostly made of). It says which apps the time went to, not how much is left.
 */
@Composable
private fun AppBar(apps: List<KidApp>) {
    val used = apps.filter { it.minutes > 0 }
    if (used.isEmpty()) return
    // Null until every icon is read: the strip keeps its place and is drawn once, in its real colours.
    val tints by produceState<List<Color>?>(initialValue = null, used) {
        var spare = 0
        value = used.map { app ->
            app.iconBase64?.let { readKidIcon(it).tint } ?: SPARE_COLORS[spare++ % SPARE_COLORS.size]
        }
    }
    Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(8.dp))) {
        tints?.let { AppBarPieces(used, it) }
    }
}

/** The pieces of the strip: they grow out from the start when first shown, and change width smoothly after that. */
@Composable
private fun AppBarPieces(used: List<KidApp>, colors: List<Color>) {
    val change: AnimationSpec<Float> = if (rememberReducedMotion()) snap() else tween(BAR_MS)
    Row(Modifier.fillMaxWidth(grown(1f)).fillMaxHeight()) {
        used.forEachIndexed { index, app ->
            key(app.packageName) {
                val share by animateFloatAsState(app.minutes.toFloat(), change, label = "appShare")
                Box(
                    Modifier
                        .weight(share.coerceAtLeast(SMALLEST_SHARE))
                        .fillMaxHeight()
                        .background(colors.getOrElse(index) { SPARE_COLORS.last() }),
                )
            }
        }
    }
}

/**
 * [target] for a bar: reached from nothing the first time it is shown and from where it was
 * after that, over [BAR_MS]. Under reduced motion it is [target] at once.
 */
@Composable
private fun grown(target: Float): Float {
    val still = rememberReducedMotion()
    val value = remember { Animatable(0f) }
    LaunchedEffect(target, still) {
        if (still) value.snapTo(target) else value.animateTo(target, tween(BAR_MS))
    }
    return if (still) target else value.value
}

/** How much of an app's time is used, as a bar on its track. */
@Composable
private fun TimeBar(part: Float, limited: Boolean) {
    Box(
        Modifier
            .padding(top = 7.dp)
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (isAppDark) kidColors.line else BAR_TRACK),
    ) {
        Box(
            Modifier
                .fillMaxWidth(grown(part).coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(if (limited) BLUE else NO_LIMIT),
        )
    }
}

@Composable
private fun TimeRow(app: KidApp, most: Int, divider: Boolean) {
    val limit = app.limitMinutes
    val left = limit?.let { (it - app.minutes).coerceAtLeast(0) }
    // What is used of the limit; with no limit, how it compares with the most-used app.
    val part = if (limit != null && limit > 0) app.minutes.toFloat() / limit else app.minutes.toFloat() / most
    val line = when {
        app.allowedUntilMillis > 0L -> {
            val until = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(app.allowedUntilMillis))
            str(R.string.k_x_allowed_until_x, longDur(app.minutes), until)
        }
        // The block screen's words ("YouTube is closed for now"), not "blocked".
        app.blocked -> OFF_FOR_NOW.replaceFirstChar { it.uppercaseChar() }
        left == null -> null
        left == 0 -> str(R.string.kz_all_used_today)
        else -> str(R.string.kz_x_left_of_x, longDur(left), longDur(limit ?: 0))
    }
    Column {
        if (divider) HorizontalDivider(color = kidColors.line, modifier = Modifier.padding(start = 60.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
        ) {
            KidAppIcon(app.iconBase64, app.label, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        app.label,
                        color = NAVY,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        lineHeight = 21.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    // Always show the minutes so the list adds up to the total above.
                    Text(longDur(app.minutes), color = MUTED, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 1)
                }
                TimeBar(part.coerceIn(0f, 1f), limited = limit != null)
                if (line != null) Text(line, color = MUTED, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** The last seven days as bars, today in blue, with a dashed line at the average. */
@Composable
private fun WeekBars(days: List<KidDay>) {
    val most = (days.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(WEEK_FLOOR_MINUTES)
    val average = if (days.isEmpty()) 0 else days.sumOf { it.minutes } / days.size
    val averageUp = LABEL_ROOM + BAR_ROOM * (average.toFloat() / most)
    val dashes = kidColors.line2
    Box(
        Modifier
            .fillMaxWidth()
            .height(WEEK_HEIGHT)
            .drawBehind {
                val y = size.height - averageUp.toPx()
                drawLine(
                    dashes,
                    Offset(0f, y),
                    Offset(size.width - AVERAGE_ROOM.toPx(), y),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx())),
                )
            },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxSize().padding(end = AVERAGE_ROOM)) {
            days.forEach { d ->
                // Bars stand on one line above the labels, whatever their height.
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((BAR_ROOM * (d.minutes.toFloat() / most)).coerceAtLeast(4.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (d.isToday) BLUE else dashes),
                    )
                    Text(
                        d.label,
                        color = if (d.isToday) NAVY else MUTED,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = if (d.isToday) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            formatDur(average),
            color = MUTED,
            fontSize = 14.5.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.align(Alignment.BottomEnd).offset(y = -(averageUp - AVERAGE_HALF)),
        )
    }
}

private val WEEK_HEIGHT = 134.dp
private val BAR_ROOM = 96.dp
private val LABEL_ROOM = 26.dp
private val AVERAGE_ROOM = 48.dp
private val AVERAGE_HALF = 10.dp
private val DASH = 5.dp
/** The tallest bar stands for at least this much, so a few minutes still show as a bar. */
private const val WEEK_FLOOR_MINUTES = 15
private val BLUE = Color(0xFF2F7BFF)
private val NO_LIMIT = Color(0xFFA9BBD6)
private val BAR_TRACK = Color(0xFFE7ECF4)

/** A bar takes this long to grow, and to change when its number does. */
private const val BAR_MS = 400

/** A piece of the strip is never given less room than this while it changes. */
private const val SMALLEST_SHARE = 0.01f

/** For an app with no icon, or an icon with no colour of its own. No red: red would read as "used up". */
private val SPARE_COLORS = listOf(
    Color(0xFF7A5AF0),
    Color(0xFF3B82F6),
    Color(0xFF0FA874),
    Color(0xFF6CB51A),
    Color(0xFFA9BBD6),
)
