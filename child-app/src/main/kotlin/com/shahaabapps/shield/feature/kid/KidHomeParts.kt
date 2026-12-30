package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.shield.MINUTES_PER_DAY
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.profile.ProfileViewModel
import com.shahaabapps.shield.minuteOfDay
import com.shahaabapps.shield.ui.isAppDark
import com.shahaabapps.shield.ui.kidLand
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

// Smaller pieces of the child's Home tab.

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val GOLD = KidGold
private val MUTED: Color @Composable get() = kidColors.muted
private val TRACK: Color @Composable get() = kidColors.track

/** The parent answered the last ask "Not now": say so kindly, and that asking again is fine. */
@Composable
internal fun NotNowNote() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .kidLand()
            .clip(RoundedCornerShape(24.dp))
            .background(KidHues.Coral.bg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        KidIconBox(OkIcons.Heart, KidHues.Coral, fill = Color.White.copy(alpha = if (isAppDark) NOTE_ICON_DARK else NOTE_ICON_LIGHT))
        Column {
            Text(str(R.string.k_not_right_now), color = NAVY, fontWeight = OkWeight.Title, fontSize = 16.sp)
            Text(str(R.string.kz_they_answered), color = MUTED, fontSize = 14.5.sp, lineHeight = 19.sp)
        }
    }
}

private const val NOTE_ICON_LIGHT = 0.7f
private const val NOTE_ICON_DARK = 0.12f

@Composable
internal fun MiniStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = NAVY, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Text(label, color = MUTED, fontSize = 11.sp)
    }
}

/** Today's screen time in a ring. [usedMinutes] is null until it loads: an empty ring and a dash, not "0m". */
@Composable
internal fun ScreenTimeRing(usedMinutes: Int?, capMinutes: Int) {
    val frac = if (usedMinutes != null && capMinutes > 0) (usedMinutes.toFloat() / capMinutes).coerceIn(0f, 1f) else 0f
    val track = TRACK
    Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(96.dp)) {
            val stroke = 12.dp.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(d, d),
                style = Stroke(width = stroke),
            )
            if (frac > 0f) {
                drawArc(
                    color = GOLD,
                    startAngle = -90f,
                    sweepAngle = 360f * frac,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(d, d),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(usedMinutes?.let(::formatDur) ?: NOT_LOADED, color = NAVY, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    }
}

/** The kinds of rest time Home can be in. [OWN_SCHOOL] and [QUIET] are ones the child added. */
enum class RestKind { CLOSED, BEDTIME, SCHOOL, OWN_SCHOOL, QUIET }

/** A rest time that is on right now, and the minute of the day it ends. */
internal class KidRest(val kind: RestKind, val untilMinute: Int)

/**
 * The rest time that is on at [now], if any: a parent's "Close apps" first, then School, Bedtime and the child's own.
 * None while a parent has opened the apps until [liftedUntilMillis] (one more hour at bedtime, a "stay up" said yes to):
 * the apps are open then, so Home is the day's. "Close apps" is not lifted by it, as on the phone itself.
 */
internal fun restNow(
    focus: FocusSettings,
    now: LocalDateTime = LocalDateTime.now(),
    nowMillis: Long = System.currentTimeMillis(),
    liftedUntilMillis: Long = 0L,
): KidRest? {
    val minute = minuteOfDay(now.hour, now.minute)
    val iso = now.dayOfWeek.value
    fun on(w: FocusWindow) = w.activeAt(minute, iso)
    fun rest(kind: RestKind, w: FocusWindow) = KidRest(kind, w.endMinute)
    return when {
        focus.closedAt(nowMillis) -> {
            val until = Instant.ofEpochMilli(focus.closedUntilMillis).atZone(ZoneId.systemDefault())
            KidRest(RestKind.CLOSED, minuteOfDay(until.hour, until.minute))
        }
        liftedUntilMillis > nowMillis -> null
        on(focus.school) -> rest(RestKind.SCHOOL, focus.school)
        on(focus.bedtime) -> rest(RestKind.BEDTIME, focus.bedtime)
        else -> focus.schoolTimes.firstOrNull(::on)?.let { rest(RestKind.OWN_SCHOOL, it) }
            ?: focus.quietTimes.firstOrNull(::on)?.let { rest(RestKind.QUIET, it) }
    }
}

/**
 * Whether the rest time [kind] that is on closes [packageName], as the phone decides it: not the apps in
 * [keptOpen] (the home screen, the phone, keyboards), not one a parent let through ([letThrough]), and not
 * the apps a parent keeps open at Bedtime or School. "Close apps" keeps none of those open.
 */
internal fun restCloses(
    kind: RestKind,
    focus: FocusSettings,
    packageName: String,
    keptOpen: Set<String>,
    letThrough: Boolean,
): Boolean {
    if (letThrough || packageName in keptOpen) return false
    return when (kind) {
        RestKind.BEDTIME -> packageName !in focus.bedtime.allowedPackages
        RestKind.SCHOOL -> packageName !in focus.school.allowedPackages
        RestKind.CLOSED, RestKind.OWN_SCHOOL, RestKind.QUIET -> true
    }
}

/**
 * The minute of the day Bedtime starts, when it is on for that night and starts within the
 * next twelve hours; null otherwise (off, already on, or too far away to mention).
 */
internal fun bedtimeSoon(focus: FocusSettings, now: LocalDateTime = LocalDateTime.now()): Int? {
    val bed = focus.bedtime
    if (!bed.enabled) return null
    val minute = minuteOfDay(now.hour, now.minute)
    val away = (bed.startMinute - minute + MINUTES_PER_DAY) % MINUTES_PER_DAY
    if (away == 0 || away >= MINUTES_PER_DAY / 2) return null
    // It starts today, or after midnight on tomorrow's day.
    val startDay = if (bed.startMinute > minute) now.dayOfWeek else now.dayOfWeek.plus(1)
    return bed.startMinute.takeIf { startDay.value in bed.days }
}

/** Asks the child's name when the profile has none; saving it hides the card. */
@Composable
internal fun NameCard(viewModel: ProfileViewModel = hiltViewModel()) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(str(R.string.k_whats_your_name), color = NAVY, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(str(R.string.k_so_your_parent_sees_who_this_phone), color = MUTED, fontSize = 13.sp)
        OutlinedTextField(
            value = ui.name,
            onValueChange = viewModel::onNameChange,
            placeholder = { Text(str(R.string.k_your_first_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // The theme's red: the fixed light-mode one was hard to read on the dark card.
        ui.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
        Box(
            modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                .background(if (ui.name.isNotBlank() && !ui.isSaving) NAVY else NAVY.copy(alpha = 0.35f))
                .clickable(enabled = ui.name.isNotBlank() && !ui.isSaving) { viewModel.save {} },
            contentAlignment = Alignment.Center,
        ) {
            // The page colour, not white: in dark mode the button is near-white.
            Text(if (ui.isSaving) str(R.string.k_saving) else str(R.string.k_save), color = kidColors.bg, fontWeight = FontWeight.Bold)
        }
    }
}
