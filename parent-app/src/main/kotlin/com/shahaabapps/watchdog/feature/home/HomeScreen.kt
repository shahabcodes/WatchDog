package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.ui.components.OkActionTile
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.feature.overview.OverviewViewModel
import com.shahaabapps.watchdog.feature.overview.protectionGaps
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.util.MapStyleViewModel
import java.time.LocalTime

/** One child on Home: who they are and what their phone last reported about itself. */
data class HomeKid(
    val key: String,
    val name: String,
    /** The phone opened for them. */
    val phoneId: String,
    val phoneIds: List<String>,
    val lastSeenMillis: Long,
    val permissions: DevicePermissions?,
)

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
)

/**
 * Home: every child at once. The map is the top of the page with each child's
 * face on it; their cards, the first thing that needs an answer and the quick
 * actions sit on a sheet below.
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
    val ids = remember(kids) { kids.map { HomeKidIds(it.key, it.phoneId, it.phoneIds) } }
    LaunchedEffect(ids) { viewModel.show(ids) }
    val live by viewModel.live.collectAsStateWithLifecycle()
    val parentName by viewModel.parentName.collectAsStateWithLifecycle()
    val locating by viewModel.locating.collectAsStateWithLifecycle()
    val mapStyle by mapStyleViewModel.style.collectAsStateWithLifecycle()
    var ringing by rememberSaveable { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val cards = kids.map { kid ->
        val online = kid.lastSeenMillis > 0 && now - kid.lastSeenMillis < OverviewViewModel.ONLINE_THRESHOLD_MS
        childCardText(kid, live[kid.key], online)
    }
    val whereabouts = kids.map { kid ->
        val l = live[kid.key]
        Whereabouts(kid.name, known = l?.location != null, place = l?.place, home = l?.home == true, near = l?.near)
    }
    val onMap = kids.mapNotNull { kid ->
        live[kid.key]?.location?.let { MapChild(kid.key, kid.name, MapPoint(it.latitude, it.longitude)) }
    }
    // A position from last time shows at once, with a note until the latest arrives.
    val catchingUp = kids.any { live[it.key]?.remembered == true }

    PullToRefreshBox(isRefreshing = locating, onRefresh = viewModel::locate, modifier = modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(AppTheme.colors.groupedBackground)
                .verticalScroll(rememberScrollState()),
        ) {
            Box {
                HomeMap(onMap, mapStyle, actions.openMap)
                HomeTop(greeting(LocalTime.now().hour, parentName), headline(whereabouts), actions)
                if (catchingUp) {
                    CatchingUpNote(Modifier.align(Alignment.BottomCenter).padding(bottom = SHEET_OVERLAP + 26.dp))
                }
            }
            // The sheet of cards rises over the bottom of the map.
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .offset(y = -SHEET_OVERLAP)
                    .fillMaxWidth()
                    .clip(Shapes.sheet)
                    .background(AppTheme.colors.groupedBackground)
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = LocalBottomBarInset.current + 12.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 40.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(AppTheme.colors.separator),
                )
                ChildCards(cards, onOpen = { key -> kids.firstOrNull { it.key == key }?.let { actions.openChild(it.phoneId) } })
                HomeNotice(kids, live, actions)
                QuickActions(onRing = { ringing = true }, onLocate = viewModel::locate)
            }
        }
    }

    if (ringing) {
        RingSheet(
            kids = kids,
            onDismiss = { ringing = false },
            onRing = { keys, message ->
                viewModel.ring(keys, message)
                ringing = false
            },
        )
    }
}

/** The greeting and headline over the top of the map, with settings and help beside them. */
@Composable
private fun HomeTop(greeting: String, headline: String, actions: HomeActions) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 12.dp)) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(greeting, style = OkType.small, color = AppTheme.colors.secondaryLabel)
            Text(
                headline,
                style = OkType.headline,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OkRoundButton(OkIcons.Settings, "Settings", actions.openSettings)
            OkRoundButton(OkIcons.Help, "Guide", actions.openGuide)
        }
    }
}

@Composable
private fun CatchingUpNote(modifier: Modifier = Modifier) {
    Text(
        "From last time. Getting the latest…",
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
    val gap = kids.firstNotNullOfOrNull { kid ->
        val perms = kid.permissions ?: return@firstNotNullOfOrNull null
        // Until the parent's own setting has loaded, uninstall protection is not called missing.
        protectionGaps(perms, live[kid.key]?.uninstallWanted == true).firstOrNull()?.let { kid to it }
    }
    if (gap != null) {
        GapCard(gap.second, gap.first.name, onFix = { actions.openChild(gap.first.phoneId) })
    }
}

/**
 * What can be done for the family from Home today: ring a phone, and ask every
 * phone where it is. Give time, Close apps and See screen join them when they are built.
 */
@Composable
private fun QuickActions(onRing: () -> Unit, onLocate: () -> Unit) {
    val dark = AppTheme.colors.dark
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        val ring = ChildColor.CORAL
        OkActionTile("Ring", OkIcons.Bell, ring.from(dark), ring.ink(dark), onRing)
        val locate = ChildColor.GREEN
        OkActionTile("Locate", OkIcons.Pin, locate.from(dark), locate.ink(dark), onLocate)
    }
    Spacer(Modifier.height(4.dp))
}

private const val NOTE_ALPHA = 0.88f
