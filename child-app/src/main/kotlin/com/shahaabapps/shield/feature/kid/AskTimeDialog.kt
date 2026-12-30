package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkPlainSheet
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.isAppDark

/** The amounts a child can ask for from Home. */
internal val ASK_MINUTE_CHOICES = listOf(15, 30, 60)
private const val DEFAULT_ASK_MINUTES = 15
private const val ONE_HOUR = 60

/** How many apps the chooser offers besides "Every app" (the most-used limited ones). */
private const val MAX_ASK_APPS = 5
private const val ASK_TILES_PER_ROW = 3

/** The apps a child can ask more time for: those with a daily limit, most used first. */
internal fun askableApps(apps: List<KidApp>): List<KidApp> =
    apps.filter { it.limitMinutes != null && !it.blocked && it.packageName.isNotBlank() }
        .sortedByDescending { it.minutes }
        .take(MAX_ASK_APPS)

/** "15 min", "30 min", "1 hour". */
private fun minutesLabel(minutes: Int): String =
    if (minutes == ONE_HOUR) str(R.string.kz_1_hour) else str(R.string.kc_x_min, minutes)

/**
 * "Ask for more time": pick how long and which app, then send. It opens on [first]
 * when that app can be asked for, else on the app whose time is up, or on "Every app".
 * Opened from the tile of an app whose time is used up, it is about that app alone ([AskOneAppSheet]).
 */
@Composable
internal fun AskTimeSheet(
    apps: List<KidApp>,
    first: KidApp? = null,
    onSend: (minutes: Int, app: KidApp?) -> Unit,
    onDismiss: () -> Unit,
) {
    val choices = remember(apps) { askableApps(apps) }
    val now = remember { System.currentTimeMillis() }
    val only = choices.firstOrNull { it.packageName == first?.packageName }?.takeIf { homeAppTimeUp(it, now) }
    if (only != null) {
        AskOneAppSheet(only, onSend = { onSend(it, only) }, onDismiss = onDismiss)
        return
    }
    var minutes by remember { mutableIntStateOf(DEFAULT_ASK_MINUTES) }
    var app by remember {
        mutableStateOf(
            choices.firstOrNull { it.packageName == first?.packageName }
                ?: choices.firstOrNull { it.minutes >= (it.limitMinutes ?: Int.MAX_VALUE) },
        )
    }
    OkSheet(str(R.string.k_ask_for_more_time), onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HowLong(minutes) { minutes = it }
            if (choices.isNotEmpty()) {
                KidLabel(str(R.string.kz_for_which_app), size = 17.5.sp)
                // Three to a row; a last row of two shares the width, as a last row of one does.
                val tiles: List<KidApp?> = choices + null
                Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.selectableGroup()) {
                    tileRows(tiles).forEach { row ->
                        // Every tile in a row is as tall as the tallest ("Every app" has no second line).
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        ) {
                            row.forEach { a ->
                                val line = if (a == null) null else homeAppLine(a, now, inAskSheet = true)
                                AppChoice(a, line, app == a, Modifier.weight(1f).fillMaxHeight()) { app = a }
                            }
                        }
                    }
                }
            }
            OkButton(
                str(R.string.kz_ask_for_x, longDur(minutes)),
                onClick = { onSend(minutes, app) },
                icon = OkIcons.Send,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                str(R.string.kz_parents_can_say),
                color = kidColors.muted,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** "How long?" over the three amounts. */
@Composable
private fun HowLong(minutes: Int, onPick: (Int) -> Unit) {
    KidLabel(str(R.string.kz_how_long), size = 17.5.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
        ASK_MINUTE_CHOICES.forEach { m ->
            MinutesChip(minutesLabel(m), selected = minutes == m, modifier = Modifier.weight(1f)) { onPick(m) }
        }
    }
}

/**
 * The ask for one app whose time for today is used up: its tile beside "That's all your YouTube
 * for today", how long to ask for, and the button. It sends the same ask as the sheet above.
 */
@Composable
private fun AskOneAppSheet(app: KidApp, onSend: (minutes: Int) -> Unit, onDismiss: () -> Unit) {
    var minutes by remember { mutableIntStateOf(DEFAULT_ASK_MINUTES) }
    OkPlainSheet(onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(bottom = 4.dp).semantics(mergeDescendants = true) { heading() },
            ) {
                KidAppIcon(app.iconBase64, app.label, size = 60.dp)
                Column {
                    Text(
                        str(R.string.kw_thats_all_your_x_for_today, app.label),
                        color = kidColors.ink,
                        fontSize = 19.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        str(R.string.kc3_you_used_your_x, longDur(app.limitMinutes ?: 0)),
                        color = kidColors.muted,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
            HowLong(minutes) { minutes = it }
            OkButton(
                str(R.string.kz_ask_for_x, longDur(minutes)),
                onClick = { onSend(minutes) },
                icon = OkIcons.Send,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Rows of three; five tiles make three then two, four make two and two. */
internal fun <T> tileRows(tiles: List<T>): List<List<T>> {
    val rows = tiles.chunked(ASK_TILES_PER_ROW).toMutableList()
    val last = rows.lastOrNull() ?: return rows
    if (last.size == 1 && rows.size > 1) {
        // Never a lone tile under a full row: move one down to keep it company.
        val above = rows[rows.size - 2]
        rows[rows.size - 2] = above.dropLast(1)
        rows[rows.size - 1] = listOf(above.last()) + last
    }
    return rows
}

@Composable
private fun MinutesChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(Shapes.secondButton)
            .background(if (selected) CHOSEN else kidColors.card)
            .then(if (selected) Modifier else Modifier.border(1.5.dp, kidColors.line2, Shapes.secondButton))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp),
    ) {
        Text(
            text,
            color = if (selected) Color.White else kidColors.ink,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

/** One app to ask for, or "Every app" when [app] is null. */
@Composable
private fun AppChoice(app: KidApp?, line: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 96.dp)
            .clip(Shapes.tile)
            .background(if (selected) kidColors.chip else kidColors.soft)
            .then(if (selected) Modifier.border(3.dp, CHOSEN, Shapes.tile) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = 4.dp, end = 4.dp, top = 11.dp, bottom = 10.dp),
    ) {
        if (app == null) {
            KidIconBox(OkIcons.Grid, KidHues.Violet, size = 44.dp, fill = if (isAppDark) kidColors.track else kidColors.card)
        } else {
            KidAppIcon(app.iconBase64, app.label, size = 44.dp)
        }
        Text(
            app?.label ?: str(R.string.kz_every_app),
            color = kidColors.ink,
            fontSize = 15.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp),
        )
        if (line != null) {
            Text(line, color = kidColors.muted, fontSize = 14.5.sp, lineHeight = 17.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val CHOSEN = Color(0xFF2468EE)
