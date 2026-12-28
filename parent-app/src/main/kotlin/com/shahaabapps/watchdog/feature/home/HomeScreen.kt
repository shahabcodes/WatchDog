package com.shahaabapps.watchdog.feature.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkActionTile
import com.shahaabapps.core.ui.components.OkRoundButton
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
    val top = mapHeight(LocalConfiguration.current.screenHeightDp.dp)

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
                    CatchingUpNote(Modifier.align(Alignment.BottomCenter).padding(bottom = SHEET_OVERLAP + 34.dp))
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
                    .padding(top = 9.dp, bottom = LocalBottomBarInset.current + 12.dp),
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
            onGive = { keys, only, apps, minutes ->
                sheet = HomeSheet.NONE
                val name = whoLabel(keys, kids).replaceFirstChar { it.uppercase() }
                val what = apps.singleOrNull()?.label ?: "every app"
                val has = if (keys.size > 1) "have" else "has"
                viewModel.giveTime(keys, only, apps, minutes) { ok ->
                    val text = if (ok) str(
                        R.string.p_x_x_x_more_minutes_of_x,
                        name,
                        has,
                        minutes,
                        what,
                    ) else str(R.string.p_that_didnt_go_through_try_again)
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
                style = OkType.headline,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 13.dp, end = 24.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite },
            )
        }
        Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OkRoundButton(OkIcons.Settings, str(R.string.p_settings), actions.openSettings)
            OkRoundButton(OkIcons.Help, str(R.string.p_show_me_how_it_works), actions.startTour)
        }
    }
}

@Composable
private fun CatchingUpNote(modifier: Modifier = Modifier) {
    Text(
        str(R.string.p_from_last_time_getting_the_latest),
        style = OkType.small,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = NOTE_ALPHA))
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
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
private fun QuickActions(onGive: () -> Unit, onClose: () -> Unit, onRing: () -> Unit, onSeeScreen: () -> Unit) {
    val dark = AppTheme.colors.dark
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        val give = ChildColor.BLUE
        OkActionTile(str(R.string.p_give_time), OkIcons.Clock, give.from(dark), give.ink(dark), onGive, Modifier.weight(1f))
        val ring = ChildColor.CORAL
        OkActionTile(str(R.string.p_ring), OkIcons.Bell, ring.from(dark), ring.ink(dark), onRing, Modifier.weight(1f))
        val close = ChildColor.VIOLET
        OkActionTile(str(R.string.p_close_apps), OkIcons.Moon, close.from(dark), close.ink(dark), onClose, Modifier.weight(1f))
        val screen = ChildColor.GREEN
        OkActionTile(str(R.string.p_see_screen), OkIcons.Screen, screen.from(dark), screen.ink(dark), onSeeScreen, Modifier.weight(1f))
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
                style = OkType.sheetTitle.copy(fontSize = 20.sp, lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = inbox),
            ) {
                Text(str(R.string.p_see_all), style = OkType.label, color = AppTheme.colors.accent)
            }
        }
        if (events.isEmpty()) {
            Text(str(R.string.p_nothing_yet), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        }
        events.forEach { event ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clickable(role = Role.Button) { actions.openInbox(event.phoneId) },
            ) {
                ChildFace(kids.firstOrNull { it.key == event.kidKey }?.name.orEmpty(), event.kidKey, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text(event.title, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
                    if (event.detail.isNotBlank()) Text(event.detail, style = OkType.small, color = AppTheme.colors.secondaryLabel)
                }
                val at = Instant.ofEpochMilli(event.atMillis).atZone(ZoneId.systemDefault()).toLocalTime()
                Text(
                    clock(at.hour * MINUTES_PER_HOUR + at.minute),
                    style = OkType.small,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
        }
    }
}

private val SHEET_SHAPE = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val GRAB = Color(0xFFD5DCE8)
private const val NOTE_ALPHA = 0.88f
private const val TODAY_ROWS = 4
private const val MINUTES_PER_HOUR = 60
