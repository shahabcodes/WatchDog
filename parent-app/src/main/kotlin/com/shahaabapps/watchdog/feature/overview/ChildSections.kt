package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.usage.AppCard
import com.shahaabapps.watchdog.feature.usage.AppRow
import com.shahaabapps.watchdog.feature.usage.MoreRow
import com.shahaabapps.watchdog.feature.usage.MoreRows
import com.shahaabapps.watchdog.feature.usage.UsageUiState

// The child's page under its summary: Apps, Needs a look, Last 7 days, Screenshots and More,
// each under a heading on the same white sheet.

/** The side room of everything on the sheet. */
internal val SHEET_SIDE = 20.dp

/** How many apps the child's page lists before "See all". */
private const val APPS_SHOWN = 5

private val LABEL = OkType.label.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title)
private val LINK = OkType.label.copy(fontSize = 15.sp, lineHeight = 19.sp)
private val SENTENCE = OkType.small.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
private val LINK_INK = Color(0xFF1B5BE0)
private val LINK_INK_DARK = Color(0xFF9CC1FF)

/** A section's heading on the sheet, with an optional link at its end ("See all 12"). At least 40 tall. */
@Composable
internal fun SheetLabel(title: String, modifier: Modifier = Modifier, link: String? = null, onLink: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 40.dp),
    ) {
        Text(
            title,
            style = LABEL,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (link != null && onLink != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onLink)
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 2.dp),
            ) {
                Text(link, style = LINK, color = if (AppTheme.colors.dark) LINK_INK_DARK else LINK_INK)
            }
        }
    }
}

/** A grey sentence under a heading. */
@Composable
internal fun SheetSentence(text: String, modifier: Modifier = Modifier) {
    Text(text, style = SENTENCE, color = AppTheme.colors.secondaryLabel, modifier = modifier)
}

/** The apps the child's page lists: one awaiting a look first, then the most used today. */
internal fun pageApps(rows: List<AppRow>): List<AppRow> = rows.sortedByDescending { it.newApp }.take(APPS_SHOWN)

/**
 * "Apps", with "See all 12": the same rows as the Apps list (icon, name, today's
 * use, and the switch that opens or closes the app), five of them.
 */
@Composable
internal fun ChildApps(
    apps: UsageUiState,
    allowedUntil: Map<String, Long>,
    onOpenApp: (packageName: String) -> Unit,
    onSetOpen: (AppRow, Boolean) -> Unit,
) {
    val shown = pageApps(apps.rows)
    Column {
        SheetLabel(
            str(R.string.p_apps),
            modifier = Modifier.padding(horizontal = SHEET_SIDE),
            link = if (apps.loading) null else str(R.string.py_see_all_x, apps.rows.size),
            onLink = { onOpenApp("") },
        )
        // The rows bring 16 of their own at each side.
        Column(Modifier.padding(horizontal = 4.dp)) {
            shown.forEach { row ->
                AppCard(
                    row = row,
                    first = row === shown.first(),
                    last = row === shown.last(),
                    allowedUntilMillis = allowedUntil[row.app.packageName] ?: 0L,
                    showInstalled = false,
                    // The rules are still on their way: a switch would show "open" for an app that may be closed.
                    switchReady = !apps.rulesLoading,
                    onClick = { onOpenApp(row.app.packageName) },
                    onSetOpen = { open -> onSetOpen(row, open) },
                )
            }
        }
    }
}

/** "2h 40m today, 20m less than yesterday.": today's use against yesterday's, when yesterday is known. */
internal fun weekSentence(todayMinutes: Int, yesterdayMinutes: Int?): String {
    val today = formatDuration(todayMinutes)
    return when {
        yesterdayMinutes == null -> str(R.string.py_x_today_sentence, today)
        todayMinutes < yesterdayMinutes ->
            str(R.string.py_x_today_x_less_than_yesterday, today, formatDuration(yesterdayMinutes - todayMinutes))
        else -> str(R.string.py_x_today_x_more_than_yesterday, today, formatDuration(todayMinutes - yesterdayMinutes))
    }
}

/** What the "More" rows at the foot of the child's page lead to; a null way leaves its row out. */
internal class MoreActions(
    val openOwnRules: (() -> Unit)?,
    val locate: () -> Unit,
    val nameAndPicture: () -> Unit,
    val quickSetup: (() -> Unit)?,
)

/**
 * "More": the child's own rules, Locate now, Name and picture, and Quick setup.
 * [ownRules] is how many rules the child made on the phone; null while that is not known.
 */
@Composable
internal fun ChildMore(childName: String, ownRules: Int?, actions: MoreActions) {
    val rows = buildList {
        actions.openOwnRules?.let { open ->
            val line = when (ownRules) {
                null -> ""
                0 -> str(R.string.px_none_yet)
                else -> str(R.string.py_x_made_on_the_phone, ownRules)
            }
            add(MoreRow(OkIcons.Edit, str(R.string.find_own_rules, childName), line, open))
        }
        add(MoreRow(OkIcons.Pin, str(R.string.py_locate_now), str(R.string.py_ask_the_phone_where_it_is), actions.locate))
        add(MoreRow(OkIcons.User, str(R.string.py_name_and_picture), str(R.string.py_change_how_they_look_here), actions.nameAndPicture))
        actions.quickSetup?.let {
            add(MoreRow(OkIcons.Tour, str(R.string.p_quick_setup), str(R.string.py_ready_made_rules_in_one_minute), it))
        }
    }
    Column(Modifier.padding(horizontal = SHEET_SIDE)) {
        SheetLabel(str(R.string.py_more))
        MoreRows(rows)
    }
}
