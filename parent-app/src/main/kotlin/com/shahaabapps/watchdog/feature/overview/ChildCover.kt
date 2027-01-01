package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.LocalAsker
import com.shahaabapps.watchdog.feature.alerts.RequestCard
import com.shahaabapps.watchdog.feature.alerts.quickApproveLabel
import com.shahaabapps.watchdog.feature.home.ActionDrag
import com.shahaabapps.watchdog.feature.home.BackToThem
import com.shahaabapps.watchdog.feature.home.FACE
import com.shahaabapps.watchdog.feature.home.FocusKind
import com.shahaabapps.watchdog.feature.home.FocusNow
import com.shahaabapps.watchdog.feature.home.HOME_INK
import com.shahaabapps.watchdog.feature.home.MapChild
import com.shahaabapps.watchdog.feature.home.MapCredit
import com.shahaabapps.watchdog.feature.home.MapPins
import com.shahaabapps.watchdog.feature.home.MapPoint
import com.shahaabapps.watchdog.feature.home.PinSpot
import com.shahaabapps.watchdog.feature.home.QuickAction
import com.shahaabapps.watchdog.feature.home.TopButton
import com.shahaabapps.watchdog.feature.home.cameraWith
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.home.dropCard
import com.shahaabapps.watchdog.feature.home.duration
import com.shahaabapps.watchdog.feature.home.shownFocus
import com.shahaabapps.watchdog.feature.home.spotOf
import com.shahaabapps.watchdog.feature.home.streetTap
import com.shahaabapps.watchdog.feature.kids.DeviceSwitch
import com.shahaabapps.watchdog.feature.kids.LocalDeviceSwitch
import com.shahaabapps.watchdog.feature.kids.inWords
import com.shahaabapps.watchdog.feature.kids.onComputer
import com.shahaabapps.watchdog.feature.usage.MoreRow
import com.shahaabapps.watchdog.feature.usage.MoreRows
import com.shahaabapps.watchdog.feature.usage.PageNote
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.MovableStreets
import com.shahaabapps.watchdog.util.Presence
import com.shahaabapps.watchdog.util.PresenceLine
import com.shahaabapps.watchdog.util.SNAPSHOT_CROP
import com.shahaabapps.watchdog.util.StreetCamera
import com.shahaabapps.watchdog.util.StreetMap
import com.shahaabapps.watchdog.util.presenceText
import com.shahaabapps.watchdog.util.rememberPresenceClock

/** What the cover of a child's page says and where it leads. */
internal class CoverState(
    val name: String,
    val childKey: String,
    /** "At home", "Near Main Street", "Finding…". */
    val place: String,
    /** "since 4:46 PM"; empty while loading, when that is not known and when the phone does not answer. */
    val status: String,
    /** The other children (key, name), for the switch pill; empty with one child. */
    val others: List<Pair<String, String>>,
    /** Asks from this child waiting for an answer. */
    val waitingAsks: Int,
    /** Asks waiting from the other children: a dot on the switch pill. */
    val othersWaiting: Int = 0,
    /** Where the child is, for their pin; null while that is not known. */
    val here: MapPoint? = null,
    /** Nothing has been read yet: the page does not say there is no place to show. */
    val loading: Boolean = false,
    /** Whether the phone answers and when it was last used; null until it has been heard from. */
    val presence: Presence? = null,
)

/**
 * The top of a child's page: the streets around them with their pin on the right, and over them their
 * name, where they are and since when. A finger moves the map and a tap opens the live map. Back leads
 * Home; the pill switches child; the bell opens the Inbox; a tap on the pin leads to their picture.
 * Before anyone knows where they are the child stands there instead of the streets.
 */
@Composable
internal fun ChildCover(
    state: CoverState,
    streets: StreetMap,
    style: MapStyle,
    onOpenMap: () -> Unit,
    onBack: () -> Unit,
    onSwitch: () -> Unit,
    onOpenAlerts: () -> Unit,
    onPicture: () -> Unit,
    modifier: Modifier = Modifier,
    /** An action carried from the sheet can be let go on the pin. */
    drag: ActionDrag? = null,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val page = if (AppTheme.colors.dark) AppTheme.colors.groupedBackground else AppTheme.colors.card
    val open = str(R.string.p_open_the_live_map)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = COVER_HEIGHT)
            .clipToBounds()
            .background(AppTheme.colors.soft)
            .then(if (state.here != null) Modifier.streetTap(streets, open, onOpenMap) else Modifier),
    ) {
        val here = state.here
        if (here != null) {
            CoverStreets(state, here, streets, style, page, drag, onPicture, Modifier.matchParentSize())
        } else if (!state.loading) {
            CoverFigure(state, drag, onPicture, Modifier.align(Alignment.BottomEnd))
        }
        Column(Modifier.statusBarsPadding().padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = COVER_BOTTOM)) {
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
                style = OkType.pageTitle.copy(fontSize = 40.sp, lineHeight = 41.sp).tracked(NAME_TRACKING),
                color = ink,
                modifier = Modifier.padding(start = NAME_START, top = 12.dp, end = NAME_ROOM).semantics { heading() },
            )
            Text(
                state.place,
                style = COVER_LINE,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = NAME_START, top = 7.dp, end = NAME_ROOM).tourTarget("home.status"),
            )
            if (state.status.isNotBlank()) {
                Text(
                    state.status,
                    style = COVER_LINE,
                    color = ink,
                    modifier = Modifier.padding(start = NAME_START, end = NAME_ROOM),
                )
            }
            state.presence?.let { CoverPresence(it, ink) }
        }
    }
}

/** "Online, last used 12 min ago", under where the child is. */
@Composable
private fun CoverPresence(presence: Presence, ink: Color) {
    val now = rememberPresenceClock()
    PresenceLine(
        online = presence.online(now),
        text = presenceText(presence, now),
        style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold),
        color = ink,
        modifier = Modifier.padding(start = NAME_START, top = 5.dp, end = NAME_ROOM),
        lines = 2,
    )
}

/** The streets under the cover's words, the page's colour over them where the words stand, and the child's pin. */
@Composable
private fun CoverStreets(
    state: CoverState,
    here: MapPoint,
    streets: StreetMap,
    style: MapStyle,
    page: Color,
    drag: ActionDrag?,
    onPicture: () -> Unit,
    modifier: Modifier,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.roundToPx() }
        val h = with(density) { (maxHeight + SNAPSHOT_CROP).roundToPx() }
        val x = w * if (rtl) 1 - PIN_ACROSS else PIN_ACROSS
        val y = with(density) { (maxHeight - COVER_OVERLAP - PIN_ABOVE_SHEET).toPx() }
        val camera = remember(here, w, h, x) { cameraWith(here, x, y, w, h) } ?: return@BoxWithConstraints
        MovableStreets(streets, StreetCamera(camera.lat, camera.lng, camera.zoom), style, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().drawBehind { wordsRoom(page, rtl) })
        val label = str(R.string.p_x_s_picture, state.name)
        MapPins(
            children = listOf(MapChild(state.childKey, state.name, here)),
            face = FACE,
            drag = drag,
            spot = { point -> streets.spotOf(point.lat, point.lng)?.let { PinSpot(it.x, it.y) } ?: spotOf(point, camera, w, h) },
            onOpen = { onPicture() },
            openLabel = { label },
            onPan = streets::pan,
        )
        if (streets.moved) {
            BackToThem(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = COVER_OVERLAP + 6.dp)) { streets.comeBack() }
        }
        MapCredit(Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = COVER_OVERLAP + 1.dp))
    }
}

/** The page's colour over the streets: under the round buttons at the top, and behind the words at the start. */
private fun DrawScope.wordsRoom(page: Color, rtl: Boolean) {
    val clear = page.copy(alpha = 0f)
    val from = if (rtl) size.width else 0f
    val words = Brush.horizontalGradient(
        0f to page.copy(alpha = WORDS_ALPHA),
        WORDS_UNTIL to page.copy(alpha = WORDS_ALPHA_FAR),
        WORDS_GONE to clear,
        startX = from,
        endX = size.width - from,
    )
    drawRect(words)
    drawRect(Brush.verticalGradient(0f to page.copy(alpha = TOP_ALPHA), 1f to clear, startY = 0f, endY = TOP_ROOM.toPx()))
}

/** The child on their own, while nobody knows where they are: a character behind the sheet's edge, a photo whole above it. */
@Composable
private fun CoverFigure(state: CoverState, drag: ActionDrag?, onPicture: () -> Unit, modifier: Modifier) {
    val photo = LocalChildPhotos.current[state.childKey] != null
    val label = str(R.string.p_x_s_picture, state.name)
    Box(
        modifier
            .padding(end = if (photo) 22.dp else 2.dp, bottom = if (photo) COVER_OVERLAP + 14.dp else 0.dp)
            .dropCard(drag, state.childKey, NO_EDGE)
            .clip(if (photo) RoundedCornerShape(PHOTO_CORNER) else CircleShape)
            .clickable(role = Role.Button, onClickLabel = str(R.string.p_change_the_picture), onClick = onPicture)
            .semantics { contentDescription = label },
    ) {
        ChildFigure(state.childKey, if (photo) PHOTO else FIGURE, fade = false)
    }
}

/** A round button over the map, white in both themes as on Home. */
@Composable
private fun CoverButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    TopButton(description, onClick) { Icon(icon, contentDescription = null, tint = HOME_INK, modifier = Modifier.size(22.dp)) }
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
            .softShadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(
                role = Role.Button,
                onClickLabel = (if (one != null) str(R.string.p_go_to_x, one.second) else str(R.string.p_choose_another_child)) + asks,
                onClick = onSwitch,
            )
            .padding(start = 5.dp, end = 15.dp)
            .tourTarget("home.switcher"),
    ) {
        Box {
            others.take(MAX_FACES).forEachIndexed { i, (key, name) ->
                ChildFace(name, key, size = 36.dp, modifier = Modifier.offset(x = (i * FACE_STEP).dp))
            }
        }
        Text(
            one?.second ?: str(R.string.p_t_switch),
            style = OkType.label.copy(fontSize = 15.sp),
            color = HOME_INK,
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
    /** Opens the page of every screenshot of this child's device; null leaves its row out. */
    val openShots: (() -> Unit)? = null,
    /** Shows the last seven days, further down the page. */
    val openWeek: () -> Unit = openApps,
    /** Takes 15 minutes off the extra time one app has running. */
    val shorten: (app: LimitedApp) -> Unit = {},
    /** Opens the apps for one more hour at bedtime. */
    val openAtBedtime: () -> Unit = {},
    /** Opens Quick setup for this child; null (no button) until it is known what the child has set. */
    val quickSetup: (() -> Unit)? = null,
    /** The action being carried from its tile to the child's figure. */
    val drag: ActionDrag = ActionDrag(),
    /** Does the action that was let go on the child's figure. */
    val drop: (QuickAction) -> Unit = {},
)

/**
 * A child with no time limit on any app, and nothing closing the apps right now: the sheet then says what
 * was used today and offers the first rules in one go. False until the rules have been read.
 */
internal fun noLimitsYet(summary: ChildSummary?, focus: FocusNow?): Boolean =
    summary != null && focus == null && summary.apps.isEmpty()

/**
 * The sheet under the cover: the time left today and the apps it is spread
 * over, what can be done now, and the ways into places, bedtime and the week.
 */
// One parameter for each thing the summary shows.
@Suppress("LongParameterList")
@Composable
internal fun ChildSummarySheet(
    childName: String,
    summary: ChildSummary?,
    /** How many places the child stayed at today; null until the day has been read. */
    placesToday: Int?,
    bedtime: String?,
    weekMinutes: Int?,
    actions: SummaryActions,
    modifier: Modifier = Modifier,
    grants: GrantsNow? = null,
    /** What stands first on the sheet: the child's waiting asks. */
    top: @Composable () -> Unit = {},
    /** The screen time on this device today, for a child with no limits; null until it has been read. */
    usedMinutes: Int? = null,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(SHEET)
            .background(AppTheme.colors.card)
            .padding(start = 20.dp, end = 20.dp, top = 9.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 42.dp, height = 5.dp).clip(CircleShape).background(GRAB))
        // The page below is this device's: its place, battery, time used and time left.
        DeviceSwitch()
        top()
        // A bedtime a parent opened for an hour is not on: the sheet says the time left again, with its tiles.
        val focus = shownFocus(summary?.focus, opened = grants?.stayUp == true)
        TimeLeft(summary, focus, usedMinutes, actions.openApps)
        // No limits yet: say so, and offer the first rules in one go.
        if (noLimitsYet(summary, focus)) {
            PageNote(str(R.string.qg_x_has_no_time_limits_yet, childName), OkIcons.Clock)
            actions.quickSetup?.let { OkButton(str(R.string.qg_set_up_in_one_minute), it) }
        }
        val closed = focus?.kind == FocusKind.CLOSED
        // While the apps are closed the design offers one thing: opening them again.
        if (closed) OkButton(str(R.string.px_open_x_s_apps, childName), actions.closeApps)
        // Bedtime, and no hour given yet (only once that is known): one more hour, in one tap.
        val asleep = focus?.kind == FocusKind.BEDTIME && grants?.stayUp == false
        if (asleep) OkButton(str(R.string.ph2_open_the_apps_for_one_more_hour), actions.openAtBedtime)
        // Bedtime, school or closed: the day's minutes are not what is in the way, so the tiles stay out.
        if (summary != null && focus == null && summary.apps.isNotEmpty()) {
            val shown = summary.apps.take(MAX_APPS)
            var picked by rememberSaveable { mutableStateOf("") }
            val app = shown.firstOrNull { it.packageName == picked } ?: shown.first()
            // A tap picks the app for the buttons below; a tap on the picked one opens its page.
            AppTiles(shown, app.packageName) { if (it == app.packageName) actions.openApp(it) else picked = it }
            // "- 15 min" only while the app has extra time running that it can take from.
            val running = grants?.shortenable?.contains(app.packageName) == true
            MoreTime(app, actions.give, actions.shorten, canShorten = running)
        }
        ChildActionRow(closed, actions)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val places = placesToday?.let { str(R.string.qk_kid_x_today, it) } ?: "…"
            val tile = Modifier.weight(1f).fillMaxHeight()
            val week = weekMinutes?.let(::duration) ?: "…"
            if (!onComputer) {
                LinkTile(str(R.string.p_places), places, OkIcons.Pin, Hue.CORAL, actions.openPlaces, tile.tourTarget("home.locate"))
            }
            // The tile says when bedtime starts, which the walk-through also points at.
            val bed = tile.tourTarget("home.focus").tourTarget("home.bedtime")
            LinkTile(str(R.string.p_bedtime), bedtime ?: "…", OkIcons.Moon, Hue.VIOLET, actions.openBedtime, bed)
            LinkTile(str(R.string.p_this_week), week, OkIcons.Chart, Hue.BLUE, actions.openWeek, tile)
        }
        actions.openShots?.let { open ->
            MoreRows(listOf(MoreRow(OkIcons.Camera, str(R.string.sm_every_screenshot), str(R.string.sm_see_all_by_day_and_app), open)))
        }
    }
}

/**
 * The child's waiting asks at the top of their sheet, on the Inbox's own cards:
 * "Not now" and "Allow 15 min" answer here ([onAnswer]), as on Home. An ask with
 * no one-tap answer says "Look", and that and a tap on a card open it in the Inbox ([onOpen]).
 */
@Composable
internal fun WaitingAsks(
    asks: List<TimeRequest>,
    childName: String,
    childKey: String,
    onAnswer: (ask: TimeRequest, allow: Boolean) -> Unit,
    onOpen: (ask: TimeRequest) -> Unit,
) {
    if (asks.isEmpty()) return
    val now = remember(asks) { System.currentTimeMillis() }
    CompositionLocalProvider(LocalAsker provides childName) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            asks.forEach { ask ->
                key(ask.childId, ask.id) {
                    val quick = AskText.quickApproveMinutes(ask.kind, ask.minutes)
                    RequestCard(
                        request = ask,
                        childKey = childKey,
                        now = now,
                        approveLabel = quickApproveLabel(quick),
                        onApprove = { if (quick > 0) onAnswer(ask, true) else onOpen(ask) },
                        onOptions = if (quick > 0) ({ onOpen(ask) }) else null,
                        onNotNow = { onAnswer(ask, false) },
                    )
                }
            }
        }
    }
}

/**
 * "Time left today 1h 45m", or what closes the apps right now. A child with no limits has no time left
 * to count: "Used today 1h 20m" ([usedMinutes]; "…" until it has been read).
 */
@Composable
private fun TimeLeft(summary: ChildSummary?, focus: FocusNow?, usedMinutes: Int?, onOpenApps: () -> Unit) {
    val noLimits = noLimitsYet(summary, focus)
    val label = when {
        focus != null -> str(R.string.p_right_now)
        noLimits -> str(R.string.qg_used_today)
        else -> str(R.string.p_time_left_today)
    }
    val big = when {
        summary == null -> "…"
        focus != null -> when (focus.kind) {
            FocusKind.BEDTIME -> str(R.string.p_bedtime)
            FocusKind.SCHOOL -> str(R.string.p_school_time)
            FocusKind.QUIET -> str(R.string.p_quiet_time)
            FocusKind.CLOSED -> str(R.string.p_apps_are_closed)
        }
        noLimits -> usedMinutes?.let(::duration) ?: "…"
        // "0m" when nothing is left, as the design writes it.
        else -> duration(summary.leftMinutes.coerceAtLeast(0))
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
            Text(label, style = OkType.body.copy(fontWeight = OkWeight.Mid), color = AppTheme.colors.secondaryLabel)
            // The number is 47; "Apps are closed" is a sentence and is set smaller.
            val number = if (focus?.kind == FocusKind.CLOSED) BIG_WORDS.tracked(WORDS_TRACKING) else BIG_NUMBER.tracked(NUMBER_TRACKING)
            Text(big, style = number, color = MaterialTheme.colorScheme.onSurface)
        }
        if (focus != null) {
            Text(
                str(R.string.pa_until_x, clock(focus.untilMinute)),
                style = OkType.label.copy(fontSize = 15.5.sp),
                color = Hue.BLUE.chip(AppTheme.colors.dark),
                maxLines = 1,
                modifier = Modifier
                    .padding(start = 10.dp, bottom = 5.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Hue.BLUE.fill(AppTheme.colors.dark))
                    .padding(horizontal = 13.dp, vertical = 10.dp),
            )
        }
    }
}

/**
 * "- 15 min", "+ 15 min" and "+ 30 min" for the picked app, and a line saying what they do.
 * "- 15 min" takes from extra time that is running: it is always there, as in the design, and
 * pale and still while the app has none ([canShorten] false).
 */
@Composable
private fun MoreTime(app: LimitedApp, onGive: (LimitedApp, Int) -> Unit, onShorten: (LimitedApp) -> Unit, canShorten: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.weight(1f)) {
                val less = str(R.string.ph2_take_15_minutes_off_x, app.label)
                TimeButton(str(R.string.ph2_minus_15_min), less, filled = false, enabled = canShorten) { onShorten(app) }
            }
            MORE_MINUTES.forEach { minutes ->
                Box(Modifier.weight(1f)) {
                    val more = str(R.string.p_give_x_x_more_minutes_today, app.label, minutes)
                    TimeButton(str(R.string.p_x_min, minutes), more, filled = true, enabled = true) { onGive(app, minutes) }
                }
            }
        }
        Text(
            // With several devices the minutes go to the one this page shows: each counts its own time.
            LocalDeviceSwitch.current?.let { sw -> sw.devices.firstOrNull { it.id == sw.selectedId }?.inWords() }
                ?.let { str(R.string.p_for_x_on_the_x_only_today, app.label, it) } ?: str(R.string.p_for_x_only_today, app.label),
            style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** One of the three buttons under the app tiles: 56 tall, blue when it gives, soft when it takes, pale when it cannot. */
@Composable
private fun TimeButton(text: String, does: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val ink = if (filled) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pressBounce(interaction, enabled)
            .clip(RoundedCornerShape(18.dp))
            .background(if (filled) AppTheme.colors.primary else AppTheme.colors.soft.copy(alpha = if (enabled) 1f else OFF_FILL))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = does,
                onClick = onClick,
            ),
    ) {
        Text(text, style = OkType.label.copy(fontSize = 16.5.sp), color = if (enabled) ink else ink.copy(alpha = OFF_INK), maxLines = 1)
    }
}

private val MORE_MINUTES = listOf(15, 30)

/** How faint the words of a button that cannot be used are. */
private const val OFF_INK = 0.38f
private const val OFF_FILL = 0.55f

/** Up to four apps with a daily limit, the one closest to its limit first; the [picked] one is outlined. */
@Composable
private fun AppTiles(apps: List<LimitedApp>, picked: String, onOpen: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        apps.forEach { app ->
            val shape = RoundedCornerShape(20.dp)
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
                    .then(if (app.packageName == picked) Modifier.border(3.dp, AppTheme.colors.chosen, shape) else Modifier)
                    .selectable(
                        selected = app.packageName == picked,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                    ) { onOpen(app.packageName) }
                    .semantics(mergeDescendants = true) { }
                    .padding(start = 2.dp, end = 2.dp, top = 10.dp, bottom = 9.dp),
            ) {
                AppIcon(app.icon, app.label, size = 42.dp)
                Text(
                    app.label,
                    style = TILE_NAME,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 7.dp),
                )
                // The minutes alone ("31m"): the heading above already says they are what is left.
                Text(
                    if (up) str(R.string.p_time_is_up) else duration(app.leftMinutes),
                    style = if (up) TILE_LEFT.copy(fontWeight = OkWeight.Label) else TILE_LEFT,
                    color = if (up) AppTheme.colors.blocked else AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun LinkTile(
    title: String,
    detail: String,
    icon: ImageVector,
    color: Hue,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = AppTheme.colors.dark
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .heightIn(min = 106.dp)
            .pressBounce(interaction)
            .clip(RoundedCornerShape(24.dp))
            .background(color.fill(dark))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { }
            .padding(start = 14.dp, end = 14.dp, top = 13.dp, bottom = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color.ink(dark), modifier = Modifier.size(29.dp))
        // The icon stays at the top and the words at the foot, however tall the row makes the tile.
        Spacer(Modifier.weight(1f))
        Text(
            title,
            style = OkType.label.copy(fontWeight = OkWeight.Title, lineHeight = 19.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(detail, style = TILE_DETAIL, color = if (dark) AppTheme.colors.secondaryLabel else TILE_SECOND)
    }
}

/** How far the summary sheet rises over the bottom of the cover. */
internal val COVER_OVERLAP = 38.dp
private val COVER_BOTTOM = COVER_OVERLAP + 31.dp
private val FIGURE = 210.dp
private val PHOTO = 118.dp
private val PHOTO_CORNER = 38.dp
private val NAME_ROOM = 170.dp
private val SHEET = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val GRAB = Color(0xFFD5DCE8)
private val BADGE = Color(0xFFFFC53D)
private val TILE_SECOND = Color(0xFF46526B)
private const val NAME_TRACKING = -0.04f
private const val NUMBER_TRACKING = -0.05f
private const val WORDS_TRACKING = -0.04f

/** The cover is at least this tall; the sheet's overlap is part of it. */
private val COVER_HEIGHT = 300.dp

/** The child's pin: this far across the cover, its tip this far above the sheet. */
private const val PIN_ACROSS = 0.78f
private val PIN_ABOVE_SHEET = 44.dp

/** How strong the page's colour is behind the words, where they end and where it is gone; and under the buttons. */
private const val WORDS_ALPHA = 0.94f
private const val WORDS_ALPHA_FAR = 0.82f
private const val WORDS_UNTIL = 0.45f
private const val WORDS_GONE = 0.8f
private const val TOP_ALPHA = 0.9f
private val TOP_ROOM = 120.dp

/** Where the name and the lines under it start: further in than the round buttons above them. */
private val NAME_START = 10.dp

/** The lines under the name: where the child is, and whether the phone answers. */
private val COVER_LINE = OkType.body.copy(fontSize = 16.5.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)

/** "1h 45m" at the top of the sheet. */
private val BIG_NUMBER = OkType.bigNumber.copy(fontSize = 47.sp, lineHeight = 50.sp, fontWeight = FontWeight(790))
private val BIG_WORDS = OkType.bigNumber.copy(fontSize = 31.sp, lineHeight = 37.sp, fontWeight = FontWeight(790))
private val TILE_NAME = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
private val TILE_LEFT = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal)
private val TILE_DETAIL = OkType.small.copy(fontSize = 15.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Normal)

/**
 * The design's tints for tiles and the squares behind icons: a pale fill and the
 * colour of the icon on it, for light and for dark. [chip] is the darker blue of
 * words on the fill.
 */
internal class Hue(
    private val fillLight: Color,
    private val inkLight: Color,
    private val fillDark: Color,
    private val inkDark: Color,
) {
    fun fill(dark: Boolean): Color = if (dark) fillDark else fillLight
    fun ink(dark: Boolean): Color = if (dark) inkDark else inkLight
    fun chip(dark: Boolean): Color = if (dark) CHIP_INK_DARK else CHIP_INK

    companion object {
        val BLUE = Hue(Color(0xFFE3EEFF), Color(0xFF2468EE), Color(0xFF1D3566), Color(0xFF86B4FF))
        val CORAL = Hue(Color(0xFFFFE9E3), Color(0xFFE8513B), Color(0xFF4A2A33), Color(0xFFFF9A8A))
        val VIOLET = Hue(Color(0xFFECE8FF), Color(0xFF6A54E8), Color(0xFF322F66), Color(0xFFB9ACFF))
        val GREEN = Hue(Color(0xFFDBF6EC), Color(0xFF0C8F72), Color(0xFF17443F), Color(0xFF5FD9B6))
        val YELLOW = Hue(Color(0xFFFFF0CC), Color(0xFFC77700), Color(0xFF463A1E), Color(0xFFFFC75A))
        val GREY = Hue(Color(0xFFEAEFF6), Color(0xFF5B6780), Color(0xFF27365F), Color(0xFFA9B6D2))
    }
}

private val CHIP_INK = Color(0xFF1B5BE0)
private val CHIP_INK_DARK = Color(0xFF9CC1FF)

/** The cover's three colours for each child colour, in the order of the child colours. */
private val COVERS = listOf(
    listOf(Color(0xFF1F5FE6), Color(0xFF3B82F6), Color(0xFF7CC6FF)),
    listOf(Color(0xFFCF4534), Color(0xFFEE6D58), Color(0xFFFFA593)),
    listOf(Color(0xFF0A7560), Color(0xFF12957A), Color(0xFF5FD3B0)),
    listOf(Color(0xFF5440CF), Color(0xFF7560EC), Color(0xFFB3A4FF)),
    listOf(Color(0xFF8A5A00), Color(0xFFB97A06), Color(0xFFFFC23D)),
    listOf(Color(0xFFB72465), Color(0xFFDC3F7E), Color(0xFFF98CB6)),
)

/** The cover colours of the child with [color]: their own page, and the page of an ask of theirs. */
internal fun coverColors(color: ChildColor): List<Color> = COVERS[color.ordinal % COVERS.size]

/** The gradient runs down and a little across (155 degrees), its middle colour at 62 %. */
private const val COVER_DX = 0.4226f
private const val COVER_DY = 0.9063f
private const val COVER_MID = 0.62f

internal fun coverBrush(colors: List<Color>, size: Size): Brush {
    val half = (size.width * COVER_DX + size.height * COVER_DY) / 2f
    val centre = Offset(size.width / 2f, size.height / 2f)
    val reach = Offset(COVER_DX * half, COVER_DY * half)
    return Brush.linearGradient(
        0f to colors[0],
        COVER_MID to colors[1],
        1f to colors[2],
        start = centre - reach,
        end = centre + reach,
    )
}
private const val MAX_FACES = 3
private const val FACE_STEP = 22
private const val MAX_APPS = 4
