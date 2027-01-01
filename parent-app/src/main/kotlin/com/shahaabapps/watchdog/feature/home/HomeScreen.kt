package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.AskAnswers
import com.shahaabapps.watchdog.feature.guide.AppGuidePrefs
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.ui.shell.TurningSquare
import com.shahaabapps.watchdog.util.MapStyleViewModel
import com.shahaabapps.watchdog.util.Presence
import com.shahaabapps.watchdog.util.rememberPresenceClock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** One child on Home: who they are and what their phone last reported about itself. */
data class HomeKid(
    val key: String,
    val name: String,
    /** The device opened for them. */
    val phoneId: String,
    /** Every device of theirs, each with the short name it goes by. */
    val phones: List<HomePhone>,
    /** What each device last reported about its own protection, by device id. */
    val permissions: Map<String, DevicePermissions> = emptyMap(),
    /** Whether their devices answer and when one was last used; null until one has been heard from. */
    val presence: Presence? = null,
) {
    val phoneIds: List<String> get() = phones.map { it.id }
    val merged: Boolean get() = phones.size > 1
}

/** Where Home can lead. */
class HomeActions(
    /** A child's own page, by their phone. */
    val openChild: (phoneId: String) -> Unit,
    /** A child's Apps, by their phone: where a time limit is set. */
    val openApps: (phoneId: String) -> Unit,
    val openMap: () -> Unit,
    /**
     * One ask on its own page: from the notice's words, for an Allow that changes a rule
     * for good, and for an ask that is looked at before it is answered.
     */
    val openAsk: (phoneId: String, requestId: String) -> Unit,
    /** An app's rule page, in the Apps of the child whose phone this is. */
    val openApp: (phoneId: String, packageName: String) -> Unit,
    val openInbox: (phoneId: String) -> Unit,
    val openSettings: () -> Unit,
    val openGuide: () -> Unit,
    /** The walk-through over the real screens. */
    val startTour: () -> Unit,
    /** The Map's replay of a day, standing at one moment of it: where a place line of Today leads. */
    val openPlace: (phoneId: String, atMillis: Long) -> Unit = { _, _ -> },
)

/**
 * Home: every child at once. The map is the top of the page with each child's
 * face on it; their cards, the first thing that needs an answer, the quick
 * actions and today's events sit on a sheet below.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    kids: List<HomeKid>,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    mapStyleViewModel: MapStyleViewModel = hiltViewModel(),
) {
    val ids = remember(kids) { kids.map { HomeKidIds(it.key, it.name, it.phoneId, it.phones) } }
    LaunchedEffect(ids) { viewModel.show(ids) }
    val live by viewModel.live.collectAsStateWithLifecycle()
    val parentName by viewModel.parentName.collectAsStateWithLifecycle()
    val locating by viewModel.locating.collectAsStateWithLifecycle()
    val mapStyle by mapStyleViewModel.style.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf(HomeSheet.NONE) }
    // The child a quick action was dropped on: its sheet opens on them. Null for a tap.
    var sheetFor by rememberSaveable { mutableStateOf<String?>(null) }
    // Ring was dropped on a child: its sheet opens already ringing them.
    var ringNow by rememberSaveable { mutableStateOf(false) }
    val drag = remember { ActionDrag() }
    val see = remember { SeeScreenAsk() }
    val context = LocalContext.current

    val now = rememberPresenceClock()
    val cards = kids.map { childCardText(it, live[it.key], now) }
    val whereabouts = kids.map { kid ->
        val l = live[kid.key]
        Whereabouts(
            kid.name,
            known = l?.location != null,
            place = l?.place,
            home = l?.home == true,
            near = l?.near,
            inBed = l?.focus?.kind == FocusKind.BEDTIME,
            noPlace = kid.noPlace,
        )
    }
    // A child on the move has a ring round their pin, from the positions Home saw their device report.
    val fixes by viewModel.fixes.collectAsStateWithLifecycle()
    val moving = rememberMovingKids(kids, live, fixes)
    val onMap = kids.mapNotNull { kid ->
        live[kid.key]?.location?.let { MapChild(kid.key, kid.name, MapPoint(it.latitude, it.longitude), kid.key in moving) }
    }
    // A position from last time shows at once, with a note until the latest arrives.
    val catchingUp = kids.any { live[it.key]?.remembered == true }
    val openKid: (String) -> Unit = { key -> kids.firstOrNull { it.key == key }?.let { actions.openChild(it.phoneId) } }
    // The same three reasons HomeNotice draws a card for.
    val notice = kids.any { live[it.key]?.asks.orEmpty().isNotEmpty() } || firstGap(kids, live) != null ||
        !remember { AppGuidePrefs(context) }.walkthroughSeen
    // A family with only computers has nobody to show on a map: only the greeting stands there.
    val noMap = kids.isNotEmpty() && kids.all { it.noPlace }
    val top = if (noMap) NO_MAP else mapHeight(LocalConfiguration.current.screenHeightDp.dp, kids.size, notice)
    // When the oldest remembered position was taken, if that was today.
    val rememberedAt = kids.mapNotNull { kid -> live[kid.key]?.takeIf { it.remembered }?.location?.timestampMillis }
        .filter { it > 0 }
        .minOrNull()

    PullToRefreshBox(isRefreshing = locating, onRefresh = viewModel::locate, modifier = modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(AppTheme.colors.card)
                .verticalScroll(rememberScrollState()),
        ) {
            Box(if (noMap) Modifier.fillMaxWidth().height(top + SHEET_OVERLAP).tourTarget("fam.map") else Modifier) {
                if (!noMap) Box(Modifier.tourTarget("fam.map")) {
                    HomeMap(onMap, kids.size, mapStyle, top + SHEET_OVERLAP, actions.openMap, openKid, drag = drag)
                }
                HomeTop(greeting(LocalTime.now().hour, parentName), headline(whereabouts), actions)
                if (catchingUp) {
                    CatchingUpNote(rememberedAt, Modifier.align(Alignment.BottomCenter).padding(bottom = SHEET_OVERLAP + 30.dp))
                }
            }
            // The sheet of cards rises over the bottom of the map.
            Column(
                verticalArrangement = Arrangement.spacedBy(11.dp),
                modifier = Modifier
                    .offset(y = -SHEET_OVERLAP)
                    .fillMaxWidth()
                    .heightIn(min = if (noMap) LocalConfiguration.current.screenHeightDp.dp else 0.dp)
                    .softShadow(14.dp, SHEET_SHAPE)
                    .clip(SHEET_SHAPE)
                    .background(AppTheme.colors.card)
                    .padding(horizontal = 16.dp)
                    .padding(top = 9.dp, bottom = LocalBottomBarInset.current + 26.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 42.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(GRAB),
                )
                ChildCards(
                    cards,
                    onOpen = openKid,
                    modifier = Modifier.padding(top = 1.dp + figureRoom(kids.size)).tourTarget("fam.cards"),
                    drag = drag,
                )
                Box(Modifier.tourTarget("fam.notice")) {
                    HomeNotice(kids, live, actions) { kid, ask, allow -> viewModel.answerAsk(ask, kid.name, kid.phoneId, allow) }
                }
                Box(Modifier.tourTarget("fam.actions")) {
                    QuickActions(
                        // With every child's apps closed, or every child in bedtime, the third action opens them.
                        allClosed = kids.all { closedDevice(live[it.key]) != null || asleepPhones(live[it.key]).isNotEmpty() },
                        drag = drag,
                        onPick = { action ->
                            sheetFor = null
                            ringNow = false
                            sheet = action
                        },
                        // Dropped on a child, an action is done for them at once; where there is more to choose, its sheet opens on them.
                        onDrop = { action, key ->
                            sheetFor = key
                            ringNow = action.sheet == HomeSheet.RING
                            sheet = dropAction(action, key, kids, live, viewModel, see)
                        },
                    )
                }
                Box(Modifier.tourTarget("fam.today")) { Today(kids, live, actions) }
            }
        }
        HeldAction(drag, kids)
    }

    // A tapped action is still springing back to its tile while its sheet rises: the sheet draws it over itself.
    CompositionLocalProvider(LocalHeldOverSheet provides drag) {
        HomeActionSheet(
            sheet = sheet,
            kids = kids,
            live = live,
            viewModel = viewModel,
            onDismiss = {
                sheet = HomeSheet.NONE
                sheetFor = null
                ringNow = false
            },
            openApps = actions.openApps,
            see = see,
            first = sheetFor,
            // While a child is asking, Give time opens on them and on what they asked for.
            asking = giveStart(kids, live),
            ringing = ringNow,
        )
    }
}

/** The greeting and headline over the top of the map, with settings and help beside them. */
@Composable
private fun HomeTop(greeting: String, headline: String, actions: HomeActions) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 16.dp, top = 2.dp)) {
        Column(Modifier.padding(top = 10.dp)) {
            Text(
                greeting,
                style = OkType.body.copy(fontWeight = OkWeight.Mid),
                color = greetingInk,
                // The two round buttons sit beside the greeting, not the headline.
                modifier = Modifier.padding(end = 116.dp),
            )
            Text(
                headline,
                style = OkType.headline.copy(letterSpacing = (-0.032).em),
                color = if (AppTheme.colors.dark) Color.White else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 13.dp, end = 24.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite },
            )
        }
        Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TopButton(str(R.string.p_settings), actions.openSettings) {
                Icon(OkIcons.Settings, contentDescription = null, tint = HOME_INK, modifier = Modifier.size(TOP_ICON))
            }
            // The same button, holding the mark as a heavy letter.
            TopButton(str(R.string.p_show_me_how_it_works), actions.startTour) {
                Text("?", fontSize = 22.sp, lineHeight = 22.sp, fontWeight = OkWeight.PageTitle, color = HOME_INK)
            }
        }
    }
}

/** A round button over the map, with [description] for its name. It stays white in the dark theme. */
@Composable
internal fun TopButton(description: String, onClick: () -> Unit, mark: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .pressBounce(interaction)
            .softShadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
    ) { mark() }
}

/** "From 6:02 PM. Getting the latest": the positions shown are from [atMillis]; without a time today, "From last time". */
@Composable
private fun CatchingUpNote(atMillis: Long?, modifier: Modifier = Modifier) {
    val at = atMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }?.takeIf { it.toLocalDate() == LocalDate.now() }
    val words = if (at == null) {
        str(R.string.p_from_last_time_getting_the_latest)
    } else {
        str(R.string.py_from_x_getting_the_latest, clock(at.hour * MINUTES_PER_HOUR + at.minute))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(NOTE_FILL)
            .padding(start = 10.dp, end = 15.dp, top = 8.dp, bottom = 8.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        // A small blue square that turns: the mark of something still arriving.
        TurningSquare(NOTE_MARK, moving = !rememberReducedMotion())
        Text(
            words,
            style = OkType.small.copy(fontSize = 14.5.sp),
            color = Color.White,
        )
    }
}

/**
 * The first thing that needs the parent: a waiting ask, else a protection that is off.
 * "No" and "Allow" answer on Home ([onAnswer]); the notice's words open the ask's own page,
 * where an Allow that changes a rule for good is chosen and an app to install is looked at first.
 */
@Composable
private fun HomeNotice(
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    actions: HomeActions,
    onAnswer: (kid: HomeKid, ask: TimeRequest, allow: Boolean) -> Unit,
) {
    val asks = waitingAsks(kids, live)
    val first = asks.firstOrNull()
    val gap = firstGap(kids, live)
    // Everything the Inbox lists as needing the parent, but for the one shown here.
    val more = asks.size + kids.sumOf { gapsOf(it, live[it.key]).size } - 1
    if (first != null) {
        val (kid, ask) = first
        // The ask carries the phone it came from, which may not be the one shown for the child.
        val phone = ask.childId.ifBlank { kid.phoneId }
        AskCard(
            ask = ask,
            childName = kid.name,
            more = more,
            onAnswer = { allow ->
                if (allow && !AskAnswers.canAnswerInOneTap(ask)) actions.openAsk(phone, ask.id) else onAnswer(kid, ask, allow)
            },
            onOpen = { actions.openAsk(phone, ask.id) },
            onMore = { actions.openInbox(phone) },
            onLook = if (ask.kind == RequestKind.ALLOW_INSTALL) ({ actions.openAsk(phone, ask.id) }) else null,
        )
        return
    }
    val context = LocalContext.current
    when {
        gap != null -> GapCard(
            gap = gap.gap,
            whose = gapWhose(gap),
            onFix = { actions.openChild(gap.phoneId) },
            more = more,
            onMore = { actions.openInbox(gap.phoneId) },
        )
        !remember { AppGuidePrefs(context) }.walkthroughSeen -> TipCard(onShow = actions.startTour)
    }
}

/**
 * What can be done for the family from Home today: give time, ring a phone,
 * close apps and see a screen. A tap opens the action's sheet ([onPick]); held
 * and carried to a child's card ([drag]), it opens there on that child ([onDrop]).
 */
@Composable
private fun QuickActions(
    allClosed: Boolean,
    drag: ActionDrag,
    onPick: (HomeSheet) -> Unit,
    onDrop: (action: QuickAction, kidKey: String) -> Unit,
) {
    val third = if (allClosed) {
        QuickAction(HomeSheet.CLOSE, str(R.string.p_open_apps), OkIcons.Sun, ChildColor.YELLOW, opens = true)
    } else {
        QuickAction(HomeSheet.CLOSE, str(R.string.p_close_apps), OkIcons.Moon, ChildColor.VIOLET)
    }
    val all = listOf(
        QuickAction(HomeSheet.GIVE, str(R.string.p_give_time), OkIcons.Clock, ChildColor.BLUE),
        QuickAction(HomeSheet.RING, str(R.string.p_ring), OkIcons.Bell, ChildColor.CORAL),
        third,
        QuickAction(HomeSheet.SCREEN, str(R.string.p_see_screen), OkIcons.Screen, ChildColor.GREEN),
    )
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        all.forEach { action ->
            ActionTile(action, drag, onClick = { onPick(action.sheet) }, onDrop = onDrop, modifier = Modifier.weight(1f))
        }
    }
}

/** One quick action: a tinted square holding its icon, with its name under it. It fades while it is being carried. */
@Composable
private fun ActionTile(
    action: QuickAction,
    drag: ActionDrag,
    onClick: () -> Unit,
    onDrop: (action: QuickAction, kidKey: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val dark = AppTheme.colors.dark
    val carried = drag.held?.sheet == action.sheet
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .pressBounce(interaction)
            .clip(RoundedCornerShape(21.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .heldAction(action, drag, icon = 60.dp) { let, key -> onDrop(let, key) }
            .alpha(if (carried) CARRIED_ALPHA else 1f),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(60.dp).clip(RoundedCornerShape(21.dp)).background(action.color.tileFill(dark)),
        ) {
            Icon(action.icon, contentDescription = null, tint = action.color.tileInk(dark), modifier = Modifier.size(31.dp))
        }
        Text(
            action.label,
            style = OkType.small.copy(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = OkWeight.Label, letterSpacing = (-0.018).em),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** What happened today across the family, newest first, with the way to the Inbox. */
@Composable
private fun Today(kids: List<HomeKid>, live: Map<String, HomeLive>, actions: HomeActions) {
    val events = kids.flatMap { live[it.key]?.today.orEmpty() }.sortedByDescending { it.atMillis }.take(TODAY_ROWS)
    val inbox = { actions.openInbox(events.firstOrNull()?.phoneId ?: kids.first().phoneId) }
    Column(Modifier.padding(horizontal = 4.dp).padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(
                str(R.string.p_today),
                style = OkType.sheetTitle.copy(fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = (-0.028).em),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = inbox),
            ) {
                val link = OkType.label.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.008).em)
                Text(str(R.string.p_see_all), style = link, color = seeAllInk)
            }
        }
        if (events.isEmpty()) {
            Text(str(R.string.p_nothing_yet), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        }
        events.forEachIndexed { i, event ->
            // A thin line between two rows, from where their words begin.
            if (i > 0) Box(Modifier.padding(start = ROW_WORDS_FROM).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
            TodayRow(event, kids.firstOrNull { it.key == event.kidKey }?.name.orEmpty(), actions)
        }
    }
}

/** One line of Today: the child's face, or the picture of the app they tried, what happened, and when. */
@Composable
private fun TodayRow(event: HomeEvent, childName: String, actions: HomeActions) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            // A line about an app opens that app's rule page, an arrival or a leaving the Map's replay
            // of the day at that minute; any other one the Inbox.
            .clickable(role = Role.Button) {
                val app = event.appPackage
                when {
                    event.place -> actions.openPlace(event.phoneId, event.atMillis)
                    app.isBlank() -> actions.openInbox(event.phoneId)
                    else -> actions.openApp(event.phoneId, app)
                }
            }
            .padding(vertical = 8.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.width(ROW_PICTURE)) {
            if (event.triedApp.isNotBlank()) {
                AppIcon(event.icon, event.triedApp, size = 36.dp)
            } else {
                ChildFace(childName, event.kidKey, size = 36.dp)
            }
        }
        Column(Modifier.weight(1f).padding(start = ROW_WORDS_FROM - ROW_PICTURE, end = 14.dp)) {
            val title = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Text(event.title, style = title.copy(letterSpacing = (-0.012).em), color = MaterialTheme.colorScheme.onSurface)
            if (event.detail.isNotBlank()) {
                val detail = OkType.body.copy(fontSize = 15.sp, lineHeight = 20.sp)
                Text(event.detail, style = detail, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
            }
        }
        val at = Instant.ofEpochMilli(event.atMillis).atZone(ZoneId.systemDefault()).toLocalTime()
        Text(
            clock(at.hour * MINUTES_PER_HOUR + at.minute),
            style = OkType.body.copy(fontSize = 14.5.sp, lineHeight = 18.sp),
            color = AppTheme.colors.secondaryLabel,
        )
    }
}

/** A Today row's picture with the room at its sides, and where the words start. */
private val ROW_PICTURE = 46.dp
private val ROW_WORDS_FROM = 60.dp
private val SHEET_SHAPE = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val GRAB = Color(0xFFD5DCE8)
private val NOTE_FILL = Color(0xFF14213D)
private val NOTE_MARK = Color(0xFF4FA6FF)
private val TOP_ICON = 24.dp
private const val TODAY_ROWS = 4

/** How faint a quick action's tile is while it is being carried. */
private const val CARRIED_ALPHA = 0.35f
private const val MINUTES_PER_HOUR = 60
