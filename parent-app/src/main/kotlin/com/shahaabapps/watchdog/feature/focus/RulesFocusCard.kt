package com.shahaabapps.watchdog.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.MINUTES_PER_DAY
import com.shahaabapps.watchdog.util.MINUTES_PER_HOUR
import java.time.LocalTime

/** The strip starts at 4 AM, so a night's bedtime shows in one piece. */
private const val STRIP_FROM = 4 * MINUTES_PER_HOUR

/** A band this wide or wider, as a share of the strip, has room for its name. */
private const val NAMED_SHARE = 0.18f

private val STRIP_FREE = Color(0xFFDCEBFF)
private val STRIP_FREE_DARK = Color(0xFF3A5BA8)
private val STRIP_SCHOOL = Color(0xFFFFC23D)
private val STRIP_SCHOOL_INK = Color(0xFF14213D)
private val STRIP_BEDTIME = Color(0xFF22356B)
private val STRIP_NOW = Color(0xFFE8513B)

/**
 * The card at the top of Rules: the day at a glance, then Bedtime and School,
 * each opening its own page and each with its switch, which saves at once
 * through [onSwitch]. Before the times have been read the strip is empty, the
 * rows say so and no switch is drawn; nothing is shown as off.
 */
@Composable
fun RulesFocusCard(
    settings: FocusSettings?,
    onOpenBedtime: () -> Unit,
    onOpenSchool: () -> Unit,
    onSwitch: (FocusKind, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    RulesFocusRows(
        strip = settings,
        bedtime = windowLine(settings?.bedtime),
        school = windowLine(settings?.school),
        onOpenBedtime = onOpenBedtime,
        onOpenSchool = onOpenSchool,
        onSwitch = onSwitch,
        modifier = modifier,
    )
}

/**
 * What one of the card's two rows shows: the line under its name, and its
 * switch ([on] null draws "…" in its place: not read, or not to be switched here).
 */
internal class WindowLine(val words: String, val on: Boolean?, val open: Boolean = true)

/** The row of one child's window: its hours when on, "Off" when off, and "Checking…" until it is read. */
internal fun windowLine(window: FocusWindow?): WindowLine = WindowLine(
    words = when {
        window == null -> str(R.string.p_checking)
        window.enabled -> str(R.string.pa_x_to_x, shortClock(window.startMinute), shortClock(window.endMinute))
        else -> str(R.string.p_off)
    },
    on = window?.enabled,
)

/**
 * The same card with its rows given in words, for Rules shown for every child at
 * once. [strip] is the day to draw, or null to leave the strip out (the
 * children's days are not the same, so no one day would be true).
 */
@Composable
internal fun RulesFocusRows(
    strip: FocusSettings?,
    bedtime: WindowLine,
    school: WindowLine,
    onOpenBedtime: () -> Unit,
    onOpenSchool: () -> Unit,
    onSwitch: (FocusKind, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showStrip: Boolean = true,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(AppTheme.colors.card)
            .padding(start = 14.dp, end = 14.dp, top = if (showStrip) 14.dp else 4.dp, bottom = 4.dp),
    ) {
        if (showStrip) RulesDayStrip(strip)
        Column {
            WindowRow(bedtimeLook(), bedtime, onOpenBedtime) { onSwitch(FocusKind.Bedtime, it) }
            // Under the words, not under the icon.
            HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(start = 60.dp))
            WindowRow(schoolLook(), school, onOpenSchool) { onSwitch(FocusKind.School, it) }
        }
    }
}

/**
 * Bedtime or School: its icon, its name and its hours open its page; the switch
 * at the end turns it on or off. Until the window has been read there is "…"
 * where the switch will be.
 */
@Composable
private fun WindowRow(look: WindowLook, line: WindowLine, onOpen: () -> Unit, onSwitch: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(15.dp))
                .clickable(enabled = line.open, role = Role.Button, onClick = onOpen)
                .heightIn(min = 62.dp),
        ) {
            HueIcon(look.icon, look.hue, off = line.on == false)
            RowWords(look.title, line.words, Modifier.weight(1f))
        }
        if (line.on == null) {
            StatusChip("…", AppTheme.colors.secondaryLabel)
        } else {
            CupertinoSwitch(
                checked = line.on,
                onCheckedChange = onSwitch,
                modifier = Modifier.padding(start = 8.dp).semantics { contentDescription = look.title },
            )
        }
    }
}

/**
 * The day from 4 AM to 4 AM: school in yellow, bedtime in navy, the rest free,
 * and a red line for now. It shows the set times, whichever days they are on.
 */
@Composable
private fun RulesDayStrip(settings: FocusSettings?) {
    val now = remember { LocalTime.now().let { it.hour * MINUTES_PER_HOUR + it.minute } }
    Column(Modifier.clearAndSetSemantics { }) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (AppTheme.colors.dark) STRIP_FREE_DARK else STRIP_FREE),
        ) {
            val width = maxWidth
            if (settings != null) {
                stripParts(settings.school).forEach { (from, to) ->
                    val name = str(R.string.p_school).takeIf { to - from > NAMED_SHARE }
                    Band(width * from, width * (to - from), STRIP_SCHOOL, STRIP_SCHOOL_INK, name)
                }
                stripParts(settings.bedtime).forEach { (from, to) ->
                    val name = str(R.string.p_bedtime).takeIf { to - from > NAMED_SHARE }
                    Band(width * from, width * (to - from), STRIP_BEDTIME, Color.White, name)
                }
            }
            val at = Math.floorMod(now - STRIP_FROM, MINUTES_PER_DAY) / MINUTES_PER_DAY.toFloat()
            Box(Modifier.offset(x = width * at).width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(STRIP_NOW))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(
                "4 ${str(R.string.time_am)}",
                str(R.string.time_noon_label),
                "8 ${str(R.string.time_pm)}",
                "4 ${str(R.string.time_am)}",
            ).forEach {
                Text(it, style = OkType.small.copy(fontSize = 14.5.sp), color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}

/** One stretch of the strip, with its name in the middle when there is room. */
@Composable
private fun Band(start: Dp, width: Dp, fill: Color, ink: Color, name: String?) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.offset(x = start).width(width).fillMaxHeight().background(fill)) {
        if (name != null) {
            val style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text(name, style = style, color = ink, maxLines = 1, softWrap = false)
        }
    }
}
