package com.shahaabapps.watchdog.feature.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.AppGuidePrefs
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.util.MapStyleViewModel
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
    /** The Inbox on one ask, with the answer already chosen. */
    val answerAsk: (phoneId: String, requestId: String, allow: Boolean) -> Unit,
    val openInbox: (phoneId: String) -> Unit,
    val openSettings: () -> Unit,
    val openGuide: () -> Unit,
    /** The walk-through over the real screens. */
    val startTour: () -> Unit,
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
    val context = LocalContext.current

    val cards = kids.map { childCardText(it, live[it.key]) }
    val whereabouts = kids.map { kid ->
        val l = live[kid.key]
        Whereabouts(
            kid.name,
            known = l?.location != null,
            place = l?.place,
            home = l?.home == true,
            near = l?.near,
            inBed = l?.focus?.kind == FocusKind.BEDTIME,
        )
    }
    val onMap = kids.mapNotNull { kid ->
        live[kid.key]?.location?.let { MapChild(kid.key, kid.name, MapPoint(it.latitude, it.longitude)) }
    }
    // A position from last time shows at once, with a note until the latest arrives.
    val catchingUp = kids.any { live[it.key]?.remembered == true }
    val openKid: (String) -> Unit = { key -> kids.firstOrNull { it.key == key }?.let { actions.openChild(it.phoneId) } }
    // The same three reasons HomeNotice draws a card for.
    val notice = kids.any { live[it.key]?.asks.orEmpty().isNotEmpty() } || firstGap(kids, live) != null ||
        !remember { AppGuidePrefs(context) }.walkthroughSeen
    val top = mapHeight(LocalConfiguration.current.screenHeightDp.dp, kids.size, notice)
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
            Box {
                Box(Modifier.tourTarget("fam.map")) { HomeMap(onMap, kids.size, mapStyle, top + SHEET_OVERLAP, actions.openMap, openKid) }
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
                ChildCards(cards, onOpen = openKid, modifier = Modifier.padding(top = 1.dp + figureRoom(kids.size)).tourTarget("fam.cards"))
                Box(Modifier.tourTarget("fam.notice")) { HomeNotice(kids, live, actions) }
                Box(Modifier.tourTarget("fam.actions")) {
                    QuickActions(
                        // With every child's apps closed, the third action opens them again.
                        allClosed = kids.all { closedDevice(live[it.key]) != null },
                        onGive = { sheet = HomeSheet.GIVE },
                        onClose = { sheet = HomeSheet.CLOSE },
                        onRing = { sheet = HomeSheet.RING },
                        onSeeScreen = { sheet = HomeSheet.SCREEN },
                    )
                }
                Box(Modifier.tourTarget("fam.today")) { Today(kids, live, actions) }
            }
        }
    }

    when (sheet) {
        HomeSheet.GIVE -> GiveTimeSheet(
            kids = kids,
            live = live,
            onDismiss = { sheet = HomeSheet.NONE },
            onSetLimit = { phone ->
                sheet = HomeSheet.NONE
                actions.openApps(phone)
            },
            onGive = { keys, only, apps, minutes ->
                sheet = HomeSheet.NONE
                val name = whoLabel(keys, kids).replaceFirstChar { it.uppercase() }
                val what = apps.singleOrNull()?.label ?: str(R.string.pb_every_app)
                val given = if (keys.size > 1) R.string.pb_x_have_x_more_minutes_of_x else R.string.pb_x_has_x_more_minutes_of_x
                viewModel.giveTime(keys, only, apps, minutes) { ok ->
                    val text = if (ok) str(given, name, minutes, what) else str(R.string.p_that_didnt_go_through_try_again)
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }
            },
        )
        HomeSheet.CLOSE -> CloseAppsSheet(
            kids = kids,
            live = live,
            onDismiss = { sheet = HomeSheet.NONE },
            onClose = { keys, until ->
                sheet = HomeSheet.NONE
                viewModel.closeApps(keys, until) { ok ->
                    val text = when {
                        !ok -> str(R.string.p_that_didnt_go_through_try_again)
                        until > 0 -> str(R.string.p_apps_are_closed)
                        else -> str(R.string.p_apps_are_open_again)
                    }
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }
            },
        )
        HomeSheet.RING -> RingSheet(
            kids = kids,
            onDismiss = { sheet = HomeSheet.NONE },
            onRing = { keys, message, only ->
                viewModel.ring(keys, message, only)
                sheet = HomeSheet.NONE
            },
        )
        HomeSheet.SCREEN -> SeeScreenSheet(
            kids = kids,
            onDismiss = { sheet = HomeSheet.NONE },
            onSee = { key, phone ->
                viewModel.seeScreen(key, phone)
                sheet = HomeSheet.NONE
                // The picture arrives on that device's own page.
                actions.openChild(phone)
            },
        )
        HomeSheet.NONE -> Unit
    }
}

private enum class HomeSheet { NONE, GIVE, CLOSE, RING, SCREEN }

/** The greeting and headline over the top of the map, with settings and help beside them. */
@Composable
private fun HomeTop(greeting: String, headline: String, actions: HomeActions) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 16.dp, top = 2.dp)) {
        Column(Modifier.padding(top = 10.dp)) {
            Text(
                greeting,
                style = OkType.body.copy(fontWeight = OkWeight.Mid),
                color = AppTheme.colors.secondaryLabel,
                // The two round buttons sit beside the greeting, not the headline.
                modifier = Modifier.padding(end = 116.dp),
            )
            Text(
                headline,
                style = OkType.headline.copy(letterSpacing = (-0.032).em),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 13.dp, end = 24.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite },
            )
        }
        Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OkRoundButton(OkIcons.Settings, str(R.string.p_settings), actions.openSettings)
            HelpButton(str(R.string.p_show_me_how_it_works), actions.startTour)
        }
    }
}

/** The round "?" beside Settings: the same button, holding the mark as a heavy letter. */
@Composable
private fun HelpButton(description: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .pressBounce(interaction)
            .softShadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(AppTheme.colors.card)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Text("?", fontSize = 22.sp, lineHeight = 22.sp, fontWeight = OkWeight.PageTitle, color = MaterialTheme.colorScheme.onSurface)
    }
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
        // A small blue square on its corner: the mark of something still arriving.
        Box(Modifier.padding(3.dp).size(18.dp).rotate(NOTE_MARK_TURN).clip(RoundedCornerShape(3.dp)).background(NOTE_MARK))
        Text(
            words,
            style = OkType.small.copy(fontSize = 14.5.sp),
            color = Color.White,
        )
    }
}

/** The first thing that needs the parent: a waiting ask, else a protection that is off. */
@Composable
private fun HomeNotice(kids: List<HomeKid>, live: Map<String, HomeLive>, actions: HomeActions) {
    val asks = kids.flatMap { kid -> live[kid.key]?.asks.orEmpty().map { kid to it } }.sortedByDescending { it.second.createdAtMillis }
    val first = asks.firstOrNull()
    if (first != null) {
        val (kid, ask) = first
        // The ask carries the phone it came from, which may not be the one shown for the child.
        val phone = ask.childId.ifBlank { kid.phoneId }
        AskCard(
            ask = ask,
            childName = kid.name,
            more = asks.size - 1,
            onAnswer = { allow -> actions.answerAsk(phone, ask.id, allow) },
            onMore = { actions.openInbox(asks[1].second.childId.ifBlank { asks[1].first.phoneId }) },
        )
        return
    }
    val gap = firstGap(kids, live)
    val context = LocalContext.current
    when {
        gap != null -> GapCard(gap.gap, gapWhose(gap), onFix = { actions.openChild(gap.phoneId) })
        !remember { AppGuidePrefs(context) }.walkthroughSeen -> TipCard(onShow = actions.startTour)
    }
}

/**
 * What can be done for the family from Home today: give time, ring a phone,
 * close apps and see a screen.
 */
@Composable
private fun QuickActions(allClosed: Boolean, onGive: () -> Unit, onClose: () -> Unit, onRing: () -> Unit, onSeeScreen: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        ActionTile(str(R.string.p_give_time), OkIcons.Clock, ChildColor.BLUE, onGive, Modifier.weight(1f))
        ActionTile(str(R.string.p_ring), OkIcons.Bell, ChildColor.CORAL, onRing, Modifier.weight(1f))
        if (allClosed) {
            ActionTile(str(R.string.p_open_apps), OkIcons.Sun, ChildColor.YELLOW, onClose, Modifier.weight(1f))
        } else {
            ActionTile(str(R.string.p_close_apps), OkIcons.Moon, ChildColor.VIOLET, onClose, Modifier.weight(1f))
        }
        ActionTile(str(R.string.p_see_screen), OkIcons.Screen, ChildColor.GREEN, onSeeScreen, Modifier.weight(1f))
    }
}

/** One quick action: a tinted square holding its icon, with its name under it. */
@Composable
private fun ActionTile(label: String, icon: ImageVector, color: ChildColor, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val dark = AppTheme.colors.dark
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .pressBounce(interaction)
            .clip(RoundedCornerShape(21.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(60.dp).clip(RoundedCornerShape(21.dp)).background(color.from(dark)),
        ) {
            Icon(icon, contentDescription = null, tint = color.ink(dark), modifier = Modifier.size(31.dp))
        }
        Text(
            label,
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
                Text(str(R.string.p_see_all), style = link, color = AppTheme.colors.accent)
            }
        }
        if (events.isEmpty()) {
            Text(str(R.string.p_nothing_yet), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        }
        events.forEach { event ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clickable(role = Role.Button) { actions.openInbox(event.phoneId) },
            ) {
                ChildFace(kids.firstOrNull { it.key == event.kidKey }?.name.orEmpty(), event.kidKey, size = 38.dp)
                Column(Modifier.weight(1f)) {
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
                    style = OkType.body.copy(fontSize = 14.sp, lineHeight = 18.sp),
                    color = AppTheme.colors.secondaryLabel,
                )
            }
        }
    }
}

private val SHEET_SHAPE = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val GRAB = Color(0xFFD5DCE8)
private val NOTE_FILL = Color(0xFF14213D)
private val NOTE_MARK = Color(0xFF4FA6FF)
private const val NOTE_MARK_TURN = 45f
private const val TODAY_ROWS = 4
private const val MINUTES_PER_HOUR = 60
