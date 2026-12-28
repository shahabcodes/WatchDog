package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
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
import com.shahaabapps.shield.feature.profile.ProfileViewModel
import com.shahaabapps.shield.minuteOfDay
import java.time.LocalDateTime

// Smaller pieces of the child's Home tab.

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val NAVY2: Color @Composable get() = kidColors.accent
private val GOLD = KidGold
private val MUTED: Color @Composable get() = kidColors.muted
private val CHIP: Color @Composable get() = kidColors.chip
private val TRACK: Color @Composable get() = kidColors.track

/** The parent answered the last ask "Not now": say so kindly, and that asking again is fine. */
@Composable
internal fun NotNowNote(what: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CHIP).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Filled.Schedule, contentDescription = null, tint = NAVY2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Not right now", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Your parent said not now when you asked $what. You can ask again later.", color = MUTED, fontSize = 13.sp)
        }
    }
}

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

internal fun activeFocusLabel(focus: FocusSettings): String? {
    val now = LocalDateTime.now()
    val minute = minuteOfDay(now.hour, now.minute)
    val iso = now.dayOfWeek.value
    fun on(w: FocusWindow) = w.activeAt(minute, iso)
    return when {
        focus.closedAt(System.currentTimeMillis()) -> "Your parent closed your apps for now"
        on(focus.school) -> "School focus time is on right now"
        on(focus.bedtime) -> "Bedtime is on — wind down"
        focus.schoolTimes.any(::on) -> "School focus time is on right now"
        focus.quietTimes.any(::on) -> "Your quiet time is on — wind down"
        else -> null
    }
}

/** Asks the child's name when the profile has none; saving it hides the card. */
@Composable
internal fun NameCard(viewModel: ProfileViewModel = hiltViewModel()) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(CARD).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("What's your name?", color = NAVY, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("So your parent sees who this phone belongs to.", color = MUTED, fontSize = 13.sp)
        OutlinedTextField(
            value = ui.name,
            onValueChange = viewModel::onNameChange,
            placeholder = { Text("Your first name") },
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
            Text(if (ui.isSaving) "Saving…" else "Save", color = kidColors.bg, fontWeight = FontWeight.Bold)
        }
    }
}
