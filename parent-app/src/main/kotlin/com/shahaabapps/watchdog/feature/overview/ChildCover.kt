package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkActionTile
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.FocusKind
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.home.duration
import com.shahaabapps.watchdog.feature.kids.DeviceSwitch
import com.shahaabapps.watchdog.feature.kids.LocalDeviceSwitch

/** What the cover of a child's page says and where it leads. */
internal class CoverState(
    val name: String,
    val childKey: String,
    /** "At home", "Near Main Street", "Finding…". */
    val place: String,
    /** "Online · 62%", "Offline · last seen 4:46 PM"; empty while loading. */
    val status: String,
    /** The other children (key, name), for the switch pill; empty with one child. */
    val others: List<Pair<String, String>>,
    /** Asks from this child waiting for an answer. */
    val waitingAsks: Int,
    /** Asks waiting from the other children: a dot on the switch pill. */
    val othersWaiting: Int = 0,
)

/**
 * The top of a child's page: their colour, their name and where they are, with
 * the child standing on the right. Back leads Home; the pill switches child;
 * the bell opens their Inbox; a tap on the figure changes their picture.
 */
@Composable
internal fun ChildCover(
    state: CoverState,
    onBack: () -> Unit,
    onSwitch: () -> Unit,
    onOpenAlerts: () -> Unit,
    onPicture: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = childColorOf(state.childKey)
    val ink = color.ink(false)
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(ink, lerp(ink, color.to(false), COVER_END)))),
    ) {
        // A soft disc of light behind the child.
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 40.dp, y = 30.dp)
                .size(300.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = DISC_ALPHA)),
        )
        // A character stands behind the sheet's top edge; a photo sits whole above it.
        val photo = LocalChildPhotos.current[state.childKey] != null
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = if (photo) 22.dp else 6.dp, bottom = if (photo) COVER_OVERLAP + 14.dp else 0.dp)
                .clip(if (photo) RoundedCornerShape(PHOTO_CORNER) else CircleShape)
                .clickable(role = Role.Button, onClickLabel = str(R.string.p_change_the_picture), onClick = onPicture)
                .semantics { contentDescription = str(R.string.p_x_s_picture, state.name) },
        ) {
            ChildFigure(state.childKey, if (photo) PHOTO else FIGURE, fade = false)
        }
        Column(Modifier.statusBarsPadding().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = COVER_BOTTOM)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoverButton(OkIcons.Back, str(R.string.p_back_to_home), onBack)
                if (state.others.isNotEmpty()) {
                    Box {
                        SwitchPill(state.others, state.othersWaiting, onSwitch)
                        if (state.othersWaiting > 0) {
                            Box(Modifier.align(Alignment.TopEnd).size(12.dp).clip(CircleShape).background(BADGE))
                        }
                    }
                }
                Box(Modifier.weight(1f))
                Box(Modifier.tourTarget("home.bell")) {
                    CoverButton(OkIcons.Bell, if (state.waitingAsks > 0) str(
                        R.string.p_inbox_x_waiting,
                        state.waitingAsks,
                    ) else str(R.string.p_inbox), onOpenAlerts)
                    if (state.waitingAsks > 0) {
                        Box(Modifier.align(Alignment.TopEnd).size(12.dp).clip(CircleShape).background(BADGE))
                    }
                }
            }
            Text(
                state.name,
                style = OkType.pageTitle,
                color = Color.White,
                modifier = Modifier.padding(top = 14.dp, end = NAME_ROOM).semantics { heading() },
            )
            Text(
                state.place,
                style = OkType.body.copy(fontWeight = OkWeight.Mid),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, end = NAME_ROOM).tourTarget("home.status"),
            )
            if (state.status.isNotBlank()) {
                Text(
                    state.status,
                    style = OkType.body.copy(fontWeight = OkWeight.Mid),
                    color = Color.White.copy(alpha = STATUS_ALPHA),
                    modifier = Modifier.padding(end = NAME_ROOM),
                )
            }
        }
    }
}

@Composable
private fun CoverButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = BUTTON_ALPHA))
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}

/** The other children's faces: one tap to change whose page this is. */
@Composable
private fun SwitchPill(others: List<Pair<String, String>>, waiting: Int, onSwitch: () -> Unit) {
    val one = others.singleOrNull()
    val asks = if (waiting > 0) str(R.string.p_x_waiting, waiting) else ""
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = BUTTON_ALPHA))
            .clickable(
                role = Role.Button,
                onClickLabel = (if (one != null) str(R.string.p_go_to_x, one.second) else str(R.string.p_choose_another_child)) + asks,
                onClick = onSwitch,
            )
            .padding(start = 6.dp, end = 14.dp)
            .tourTarget("home.switcher"),
    ) {
        Box {
            others.take(MAX_FACES).forEachIndexed { i, (key, name) ->
                ChildFace(name, key, size = 36.dp, modifier = Modifier.offset(x = (i * FACE_STEP).dp))
            }
        }
        Text(
            one?.second ?: str(R.string.p_t_switch),
            style = OkType.label.copy(fontSize = 15.sp, fontWeight = OkWeight.Title),
            color = Color.White,
            modifier = Modifier.padding(start = (8 + (others.size.coerceAtMost(MAX_FACES) - 1) * FACE_STEP).dp),
        )
    }
}

/** Where the summary's tiles lead. */
internal class SummaryActions(
    val openApp: (packageName: String) -> Unit,
    val openApps: () -> Unit,
    val ring: () -> Unit,
    /** More minutes today for one app. */
    val give: (app: LimitedApp, minutes: Int) -> Unit,
    /** Opens the Close all apps sheet (which opens them again while they are closed). */
    val closeApps: () -> Unit,
    val seeScreen: () -> Unit,
    val openPhone: () -> Unit,
    val openPlaces: () -> Unit,
    val openBedtime: () -> Unit,
)

/**
 * The sheet under the cover: the time left today and the apps it is spread
 * over, what can be done now, and the ways into places, bedtime and the week.
 */
// One parameter for each thing the summary shows.
@Suppress("LongParameterList")
@Composable
internal fun ChildSummarySheet(
    childKey: String,
    summary: ChildSummary?,
    placesCount: Int,
    bedtime: String?,
    weekMinutes: Int?,
    actions: SummaryActions,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .softShadow(14.dp, SHEET)
            .clip(SHEET)
            .background(AppTheme.colors.card)
            .padding(start = 20.dp, end = 20.dp, top = 9.dp, bottom = 18.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 42.dp, height = 5.dp).clip(CircleShape).background(GRAB))
        // The page below is this device's: its place, battery, time used and time left.
        DeviceSwitch()
        TimeLeft(childKey, summary, actions.openApps)
        if (summary != null && summary.apps.isNotEmpty()) {
            val shown = summary.apps.take(MAX_APPS)
            var picked by rememberSaveable { mutableStateOf("") }
            val app = shown.firstOrNull { it.packageName == picked } ?: shown.first()
            // A tap picks the app for the buttons below; a tap on the picked one opens its page.
            AppTiles(shown, app.packageName) { if (it == app.packageName) actions.openApp(it) else picked = it }
            MoreTime(app, actions.give)
        }
        val dark = AppTheme.colors.dark
        Row(Modifier.fillMaxWidth()) {
            val coral = ChildColor.CORAL
            val green = ChildColor.GREEN
            val blue = ChildColor.BLUE
            val violet = ChildColor.VIOLET
            val part = Modifier.weight(1f)
            val closed = summary?.focus?.kind == FocusKind.CLOSED
            OkActionTile(str(R.string.p_ring), OkIcons.Bell, coral.from(dark), coral.ink(dark), actions.ring, part.tourTarget("home.ring"))
            OkActionTile(
                if (closed) str(R.string.p_open_apps) else str(R.string.p_close_apps),
                if (closed) OkIcons.Sun else OkIcons.Moon,
                violet.from(dark), violet.ink(dark), actions.closeApps, part,
            )
            OkActionTile(str(R.string.p_see_screen), OkIcons.Screen, green.from(dark), green.ink(dark), actions.seeScreen, part)
            OkActionTile(str(R.string.p_phone), OkIcons.Phone, blue.from(dark), blue.ink(dark), actions.openPhone, part)
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val places = if (placesCount == 1) str(R.string.pa_t_1_saved) else str(R.string.pa_x_saved, placesCount)
            val tile = Modifier.weight(1f).fillMaxHeight()
            val week = weekMinutes?.let(::duration) ?: "…"
            LinkTile(str(R.string.p_places), places, OkIcons.Pin, ChildColor.CORAL, actions.openPlaces, tile.tourTarget("home.locate"))
            LinkTile(str(
                R.string.p_bedtime,
            ), bedtime ?: "…", OkIcons.Moon, ChildColor.VIOLET, actions.openBedtime, tile.tourTarget("home.focus"))
            LinkTile(str(R.string.p_this_week), week, OkIcons.Chart, ChildColor.BLUE, actions.openApps, tile)
        }
    }
}

/** "Time left today 1h 45m", or what closes the apps right now. */
@Composable
private fun TimeLeft(childKey: String, summary: ChildSummary?, onOpenApps: () -> Unit) {
    val focus = summary?.focus
    val label = if (focus != null) str(R.string.p_right_now) else str(R.string.p_time_left_today)
    val big = when {
        summary == null -> "…"
        focus != null -> when (focus.kind) {
            FocusKind.BEDTIME -> str(R.string.p_bedtime)
            FocusKind.SCHOOL -> str(R.string.p_school_time)
            FocusKind.QUIET -> str(R.string.p_quiet_time)
            FocusKind.CLOSED -> str(R.string.p_apps_closed)
        }
        summary.apps.isEmpty() -> str(R.string.p_no_limits)
        summary.leftMinutes > 0 -> duration(summary.leftMinutes)
        else -> str(R.string.p_no_time_left)
    }
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = str(R.string.p_open_apps_2),
                onClick = onOpenApps,
            )
            .semantics(mergeDescendants = true) { }
            .tourTarget("home.screentime"),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = OkType.body.copy(fontSize = 15.sp, fontWeight = OkWeight.Mid), color = AppTheme.colors.secondaryLabel)
            Text(big, style = OkType.bigNumber.copy(fontSize = 40.sp, lineHeight = 46.sp), color = MaterialTheme.colorScheme.onSurface)
        }
        if (focus != null) {
            Text(
                str(R.string.pa_until_x, clock(focus.untilMinute)),
                style = OkType.label.copy(fontSize = 15.sp),
                color = childColorOf(childKey).ink(AppTheme.colors.dark),
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppTheme.colors.selected)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}

/** "+ 15 min" and "+ 30 min" for the picked app, and a line saying what they do. */
@Composable
private fun MoreTime(app: LimitedApp, onGive: (LimitedApp, Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MORE_MINUTES.forEach { minutes ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppTheme.colors.primary)
                        .clickable(role = Role.Button, onClickLabel = str(R.string.p_give_x_x_more_minutes_today, app.label, minutes)) {
                            onGive(app, minutes)
                        },
                ) {
                    Text(str(R.string.p_x_min, minutes), style = OkType.label, color = Color.White)
                }
            }
        }
        Text(
            // With several devices the minutes go to the one this page shows: each counts its own time.
            LocalDeviceSwitch.current?.let { sw -> sw.devices.firstOrNull { it.id == sw.selectedId }?.label }
                ?.let { str(R.string.p_for_x_on_the_x_only_today, app.label, it) } ?: str(R.string.p_for_x_only_today, app.label),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private val MORE_MINUTES = listOf(15, 30)

/** Up to four apps with a daily limit, the one closest to its limit first; the [picked] one is outlined. */
@Composable
private fun AppTiles(apps: List<LimitedApp>, picked: String, onOpen: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        apps.forEach { app ->
            val shape = RoundedCornerShape(18.dp)
            val interaction = remember { MutableInteractionSource() }
            val up = app.leftMinutes <= 0
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pressBounce(interaction)
                    .clip(shape)
                    .background(if (app.packageName == picked) AppTheme.colors.selected else AppTheme.colors.soft)
                    .then(if (app.packageName == picked) Modifier.border(2.dp, AppTheme.colors.primary, shape) else Modifier)
                    .selectable(
                        selected = app.packageName == picked,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                    ) { onOpen(app.packageName) }
                    .semantics(mergeDescendants = true) { }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
            ) {
                AppIcon(app.icon, app.label, size = 36.dp)
                Text(
                    app.label,
                    style = OkType.small.copy(fontWeight = OkWeight.Label),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    if (up) str(R.string.p_time_is_up) else str(R.string.pa_x_left, duration(app.leftMinutes)),
                    style = OkType.small,
                    color = if (up) AppTheme.colors.blocked else AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        // Tiles keep a quarter of the row each, so one app is a tile and not a banner.
        repeat(MAX_APPS - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun LinkTile(
    title: String,
    detail: String,
    icon: ImageVector,
    color: ChildColor,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = AppTheme.colors.dark
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressBounce(interaction)
            .clip(RoundedCornerShape(22.dp))
            .background(color.from(dark))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color.ink(dark), modifier = Modifier.size(26.dp))
        Text(
            title,
            style = OkType.label.copy(fontSize = 15.5.sp, fontWeight = OkWeight.Title),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(detail, style = OkType.small, color = if (dark) AppTheme.colors.secondaryLabel else TILE_SECOND)
    }
}

/** How far the summary sheet rises over the bottom of the cover. */
internal val COVER_OVERLAP = 34.dp
private val COVER_BOTTOM = COVER_OVERLAP + 26.dp
private val FIGURE = 200.dp
private val PHOTO = 118.dp
private val PHOTO_CORNER = 38.dp
private val NAME_ROOM = 170.dp
private val SHEET = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val GRAB = Color(0xFFD5DCE8)
private val BADGE = Color(0xFFFFC53D)
private val TILE_SECOND = Color(0xFF46526B)
private const val COVER_END = 0.55f
private const val DISC_ALPHA = 0.12f
private const val BUTTON_ALPHA = 0.22f
private const val STATUS_ALPHA = 0.85f
private const val MAX_FACES = 3
private const val FACE_STEP = 22
private const val MAX_APPS = 4
