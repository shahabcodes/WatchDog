package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.util.Locale

/*
 * "Custom": the window's two ends as two cards side by side. A tap on one opens
 * its wheels under it (hour, minute, AM or PM), with ":00 :15 :30 :45" and
 * "Type it" below. The wheels (TimeWheel.kt) only show and set the same two
 * minutes of the day the bars do; nothing is saved here.
 */

/** The minutes offered in one tap under the wheels. */
private val QUICK_MINUTES = listOf(0, 15, 30, 45)

/** "From" in a chosen card. */
private val CARD_SMALL_ON = Color(0xFFE2ECFE)

/** The two ends of a window, each a card that opens its wheels; under them how long the window lasts. */
@Composable
internal fun EndsCard(look: WindowLook, window: FocusWindow, onChange: (FocusWindow) -> Unit, modifier: Modifier = Modifier) {
    // Which end's wheels are open: 0 the start, 1 the end, none at first.
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    var typing by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(26.dp)
    val minute = if (open == 1) window.endMinute else window.startMinute
    // The ends as they were when the finger came down on a wheel: an end pushed along on the way comes back
    // when the wheel is turned back.
    var before by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    // An end moved onto or past the other pushes the other along, so the two are never the same time.
    val move: (Int) -> Unit = { next ->
        val was = before ?: (window.startMinute to window.endMinute)
        val (from, until) = pushedEnds(was.first, was.second, startMoved = open != 1, minute = next)
        onChange(window.copy(startMinute = from, endMinute = until))
    }
    val set: (Int) -> Unit = { next ->
        move(next)
        before = null
    }
    val turn: (Int) -> Unit = { next ->
        if (before == null) before = window.startMinute to window.endMinute
        move(next)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (open == null) 1.5.dp else 2.5.dp,
                color = if (open == null) AppTheme.colors.strongLine else AppTheme.colors.primary,
                shape = shape,
            )
            .padding(11.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            EndButton(str(look.ends.start), shortClock(window.startMinute), open == 0, Modifier.weight(1f)) {
                open = if (open == 0) null else 0
            }
            EndButton(str(look.ends.end), shortClock(window.endMinute), open == 1, Modifier.weight(1f)) {
                open = if (open == 1) null else 1
            }
        }
        if (open != null) {
            // Fresh wheels for each end, standing at its time from the start.
            key(open) { TimeWheel(minute, str(if (open == 1) look.ends.end else look.ends.start), onChange = set, onTurn = turn) }
            QuickMinutes(onMinute = { set(minute / MINUTES_PER_HOUR * MINUTES_PER_HOUR + it) }, onType = { typing = true })
        }
        Text(
            lengthWords(windowMinutes(window)),
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
    if (typing) {
        TimePickerDialog(initialMinute = minute, onDismiss = { typing = false }, onConfirm = { set(it); typing = false })
    }
}

/** One end: its name over its time. Chosen, it is blue with white words. */
@Composable
private fun EndButton(name: String, time: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (on) AppTheme.colors.primary else AppTheme.colors.soft)
            .selectable(selected = on, role = Role.Tab, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 13.dp, vertical = 6.dp),
    ) {
        Text(
            name,
            style = OkType.small.copy(fontSize = 14.sp, lineHeight = 16.sp),
            color = if (on) CARD_SMALL_ON else AppTheme.colors.secondaryLabel,
            maxLines = 1,
        )
        Text(
            time,
            style = OkType.label.copy(fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold),
            color = if (on) AppTheme.colors.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** ":00 :15 :30 :45" for the open end's minutes, and "Type it" for the time picker. */
@Composable
internal fun QuickMinutes(onMinute: (Int) -> Unit, onType: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        QUICK_MINUTES.forEach { minute ->
            // Read as on a clock in every language: the mark keeps the colon in front right-to-left.
            val words = "$LTR_MARK:%02d".format(Locale.US, minute)
            QuickBox(words, Modifier.weight(1f).semantics { contentDescription = str(R.string.py_rules_x_minutes_past, minute) }) {
                onMinute(minute)
            }
        }
        QuickBox(str(R.string.py_rules_type_it), Modifier.weight(TYPE_IT_SHARE), onType)
    }
}

/** Left-to-right mark: what follows keeps its order in a right-to-left line. */
private const val LTR_MARK = "\u200E"

/** "Type it" is this much wider than a minute's box. */
private const val TYPE_IT_SHARE = 1.45f

@Composable
private fun QuickBox(words: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .border(1.5.dp, AppTheme.colors.strongLine, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp),
    ) {
        Text(
            words,
            style = OkType.label.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}
