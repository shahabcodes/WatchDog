package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.DAY_STRIP_FROM_MINUTE
import com.shahaabapps.watchdog.feature.geofence.DAY_STRIP_TO_MINUTE
import com.shahaabapps.watchdog.feature.geofence.DayRibbon
import com.shahaabapps.watchdog.feature.geofence.dayStrip
import com.shahaabapps.watchdog.feature.geofence.momentIn
import com.shahaabapps.watchdog.feature.geofence.staysWithin
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.kids.LocalDeviceKind
import com.shahaabapps.watchdog.feature.kids.onComputer
import com.shahaabapps.watchdog.feature.travel.TravelHistoryViewModel
import com.shahaabapps.watchdog.feature.usage.AppCard
import com.shahaabapps.watchdog.feature.usage.AppRow
import com.shahaabapps.watchdog.feature.usage.MoreRow
import com.shahaabapps.watchdog.feature.usage.MoreRows
import com.shahaabapps.watchdog.feature.usage.UsageUiState
import com.shahaabapps.watchdog.util.MINUTE_MS
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

// The child's page under its summary: Apps, Needs a look, Last 7 days, Screenshots and More,
// each under a heading on the same white sheet.

/** The side room of everything on the sheet. */
internal val SHEET_SIDE = 20.dp

/** How many apps the child's page lists before "See all". */
private const val APPS_SHOWN = 5

private val LABEL = OkType.label.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title)
private const val LABEL_TRACKING = -0.028f
private val LINK = OkType.label.copy(fontSize = 15.sp, lineHeight = 19.sp)
private val SENTENCE = OkType.small.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
private val LINK_INK = Color(0xFF1B5BE0)
private val LINK_INK_DARK = Color(0xFF9CC1FF)

/** Above every heading on the sheet, and between a heading and what stands under it. */
private val LABEL_ABOVE = 20.dp
private val LABEL_GAP = 14.dp

/** A section's heading on the sheet, with an optional link at its end ("See all 12"), and [gap] under it. At least 40 tall. */
@Composable
internal fun SheetLabel(
    title: String,
    modifier: Modifier = Modifier,
    link: String? = null,
    gap: Dp = LABEL_GAP,
    onLink: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(top = LABEL_ABOVE, bottom = gap).heightIn(min = 40.dp),
    ) {
        Text(
            title,
            style = LABEL.tracked(LABEL_TRACKING),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (link != null && onLink != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onLink)
                    .heightIn(min = 48.dp)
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
            // The first row brings the rest of the room above itself.
            gap = 8.dp,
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

/**
 * "Today's places", with "Replay": the day from 6 AM to 11 PM as one strip, a block for each
 * place the child stayed at and their face at this moment. The stays are the ones the Map's
 * Today view shows, read from the same view model. Nothing is drawn while the day is still
 * being read, or on a day with no stay yet.
 */
@Composable
internal fun TodayPlaces(childKey: String, onReplay: () -> Unit, viewModel: TravelHistoryViewModel = hiltViewModel()) {
    val strip = remember { dayStrip(LocalDate.now(), ZoneId.systemDefault()) }
    val stays by remember(viewModel, strip) {
        viewModel.day.map { day -> if (day.loading) emptyList() else staysWithin(day.stops, strip) }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(emptyList())
    if (stays.isEmpty()) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MINUTE_MS)
            now = System.currentTimeMillis()
        }
    }
    Column(Modifier.padding(horizontal = SHEET_SIDE)) {
        SheetLabel(str(R.string.py_todays_places), link = str(R.string.py_replay), gap = 9.dp, onLink = onReplay)
        DayRibbon(
            stops = stays,
            startMs = strip.startMs,
            rangeMs = strip.rangeMs,
            progress = { momentIn(strip, now) },
            accent = AppTheme.colors.accentFill,
            enabled = true,
            onScrub = {},
            faceKey = childKey,
            still = true,
            track = AppTheme.colors.soft,
            icons = true,
            modifier = Modifier.padding(bottom = 18.dp),
        )
        // Time runs left to right under the strip too, whatever the language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                listOf(DAY_STRIP_FROM_MINUTE, STRIP_MIDDLE_MINUTE, DAY_STRIP_TO_MINUTE).forEach { minute ->
                    Text(clock(minute), style = STRIP_TIME, color = AppTheme.colors.secondaryLabel)
                }
            }
        }
    }
}

/**
 * Where the child is, in numbers, under the day's strip: a pin, the coordinates to five places
 * and a small arrow. A tap opens the Map on the child. The numbers read left to right in every language.
 */
@Composable
internal fun PlaceCoordinates(latitude: Double, longitude: Double, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val numbers = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    val grey = AppTheme.colors.secondaryLabel
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = str(R.string.qk_kid_open_the_map), onClick = onOpen)
                .heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) { contentDescription = str(R.string.qk_kid_coordinates_x, numbers) },
        ) {
            Icon(OkIcons.Pin, contentDescription = null, tint = Hue.CORAL.ink(AppTheme.colors.dark), modifier = Modifier.size(19.dp))
            Text(numbers, style = STRIP_TIME.copy(fontWeight = FontWeight.Medium), color = grey)
            // The small "opens elsewhere" arrow: up and to the right.
            Canvas(Modifier.size(11.dp)) {
                val wide = ARROW_STROKE.dp.toPx()
                val tip = Offset(size.width, 0f)
                drawLine(grey, Offset(0f, size.height), tip, wide, StrokeCap.Round)
                drawLine(grey, Offset(size.width * ARROW_HEAD, 0f), tip, wide, StrokeCap.Round)
                drawLine(grey, Offset(size.width, size.height * (1f - ARROW_HEAD)), tip, wide, StrokeCap.Round)
            }
        }
    }
}

private const val ARROW_STROKE = 1.6f

/** Where the arrow's head begins, as a part of its width. */
private const val ARROW_HEAD = 0.4f

/** The time written under the middle of the strip: 2 PM. */
private const val STRIP_MIDDLE_MINUTE = 14 * 60
private val STRIP_TIME = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal)

/** What the "More" rows at the foot of the child's page lead to; a null way leaves its row out. */
internal class MoreActions(
    val openOwnRules: (() -> Unit)?,
    val locate: () -> Unit,
    val nameAndPicture: () -> Unit,
    val quickSetup: (() -> Unit)?,
    /** Opens the sites this computer's browsers looked up; null (or a non-computer) leaves the row out. */
    val openWebsites: (() -> Unit)? = null,
)

/**
 * "More": the child's own rules, Locate now, Name and picture, and Quick setup.
 * [ownRules] is how many rules the child made on the phone; null while that is not known.
 */
@Composable
internal fun ChildMore(childName: String, ownRules: Int?, actions: MoreActions) {
    val tablet = LocalDeviceKind.current == DeviceKind.TABLET
    val computer = onComputer
    val rows = buildList {
        actions.openOwnRules?.let { open ->
            val line = when (ownRules) {
                null -> ""
                0 -> str(R.string.px_none_yet)
                else -> str(if (computer) R.string.pw_x_made_on_the_computer else R.string.py_x_made_on_the_phone, ownRules)
            }
            add(MoreRow(OkIcons.Edit, str(R.string.find_own_rules, childName), line, open))
        }
        if (computer) {
            actions.openWebsites?.let {
                add(MoreRow(OkIcons.Globe, str(R.string.px_websites), str(R.string.px_sites_their_browsers_looked_up_short), it))
            }
        }
        val ask = if (tablet) R.string.pr5_ask_the_tablet_where_it_is else R.string.py_ask_the_phone_where_it_is
        if (!computer) add(MoreRow(OkIcons.Pin, str(R.string.py_locate_now), str(ask), actions.locate))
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
