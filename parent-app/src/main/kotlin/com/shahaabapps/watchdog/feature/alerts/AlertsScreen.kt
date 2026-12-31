package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.overview.Hue
import com.shahaabapps.watchdog.feature.usage.RuleChip
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.ui.shell.pageWash
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** Who's asking: the child's name, or "Your child" before it's known. */
internal val LocalAsker = compositionLocalOf { str(R.string.p_your_child) }

/** An ask waiting for an answer, with the child who asks: the Inbox lists the whole family's. */
class InboxAsk(
    /** The ask, carrying the phone it came from. */
    val request: TimeRequest,
    val name: String,
    /** Seeds the child's face and colour. */
    val childKey: String,
)

/** Where the Inbox can lead. */
class InboxActions(
    /** An ask's own page, by the phone it came from. */
    val openAsk: (phoneId: String, requestId: String) -> Unit = { _, _ -> },
    /** An app's rule page in a child's Apps, by the phone the row came from. */
    val openApp: (phoneId: String, appPackage: String) -> Unit = { _, _ -> },
    /** The Map's replay of the day an arrival or a leaving happened on, at that minute, by the phone it came from. */
    val openPlace: (phoneId: String, atMillis: Long) -> Unit = { _, _ -> },
)

@Composable
fun AlertsScreen(
    /** The family: "Earlier" is one history for every child, each row saying whose it is. */
    family: List<HistoryKid> = emptyList(),
    /** Every child's asks waiting for an answer, newest first. */
    asks: List<InboxAsk> = emptyList(),
    /** What needs a look on the family's devices now (the notices Home shows), each with the way to its fix. */
    notices: List<InboxNotice> = emptyList(),
    actions: InboxActions = InboxActions(),
    viewModel: AlertsViewModel = hiltViewModel(),
    earlier: InboxHistoryViewModel = hiltViewModel(),
) {
    LaunchedEffect(family) { earlier.show(family) }
    AlertsScreenContent(viewModel, earlier, asks, notices, actions, several = family.size > 1)
}

@Composable
private fun AlertsScreenContent(
    viewModel: AlertsViewModel,
    /** The family's history, under "Earlier". */
    earlier: InboxHistoryViewModel,
    /** The family's waiting asks. */
    requests: List<InboxAsk>,
    notices: List<InboxNotice>,
    actions: InboxActions,
    /** More than one child: each row of the history says whose it is. */
    several: Boolean,
) {
    val allHistory by earlier.history.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(InboxFilter.ALL) }
    val history = remember(allHistory, filter) { allHistory.filter { filter.shows(it.row) } }
    val loaded by earlier.loaded.collectAsStateWithLifecycle()
    val icons by earlier.appIcons.collectAsStateWithLifecycle()
    // "2 min ago" moves on while the screen is open.
    val now by remember { tickerFlow(60_000L).map { System.currentTimeMillis() } }
        .collectAsState(System.currentTimeMillis())
    LaunchedEffect(viewModel) {
        // Said in the shell's own note bar, which sits above the Menu button.
        viewModel.messages.collect { OkToasts.show(it) }
    }

    // Neither answer needs a confirm: it is held while its note with Undo is up, and Undo takes
    // it back before the child ever hears of it (see AskAnswers.answerWithNote).
    fun notNow(ask: InboxAsk) = viewModel.answerHere(ask.request, ask.name, allow = false)

    // One tap on Allow: what the child asked for, or half an hour.
    fun quickApprove(ask: InboxAsk) = viewModel.answerHere(ask.request, ask.name, allow = true)

    // An ask opened for more (the top of its card, "Look", or a notification's Approve)
    // has a page of its own, where a yes that changes a rule for good is confirmed.
    fun open(ask: InboxAsk) = actions.openAsk(ask.request.childId, ask.request.id)
    // Act on a notification's Approve / Not now straight away when arriving from
    // it, but only once, and only while the ask is still pending.
    var deepLinkHandled by rememberSaveable {
        mutableStateOf(false)
    }
    LaunchedEffect(requests) {
        if (deepLinkHandled) return@LaunchedEffect
        val id = viewModel.initialRequestId ?: return@LaunchedEffect
        val approve = when (viewModel.initialAction) {
            "APPROVE" -> true
            "REJECT" -> false
            else -> { deepLinkHandled = true; return@LaunchedEffect }
        }
        val target = requests.firstOrNull { it.request.id == id } ?: return@LaunchedEffect
        deepLinkHandled = true
        if (approve) open(target) else notNow(target)
    }

    // "Clear the list" needs no confirm: nothing is removed while its Undo is up
    // (see InboxHistoryViewModel.clearAll). It clears every child's history, as the list shows every child's.
    fun clear() {
        earlier.clearAll()
        OkToasts.show(str(R.string.pv_cleared), str(R.string.p_undo)) {
            OkToasts.show(str(if (earlier.undoClear()) R.string.pw_put_back else R.string.pv_too_late_to_undo_the_list_is_cleared))
        }
    }

    // The walk-through pages down to "Clear the list", which closes the history.
    val listState = rememberLazyListState()
    TourScroller(listState)
    // A new ask goes in above what the list already shows, so the list would keep its place
    // and leave the ask's face and sentence off the top. Bring it into view while the parent
    // is still near the top.
    val topAsk = requests.firstOrNull()?.let { it.request.childId + "/" + it.request.id }
    LaunchedEffect(topAsk, requests.size) {
        if (topAsk != null && listState.firstVisibleItemIndex <= requests.size + 1) listState.scrollToItem(0)
    }
    val side = Modifier.padding(horizontal = Spacing.lg)
    val title = inboxTitle(requests.size + notices.size, loaded)
    Box(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground).pageWash(AppTheme.colors.wash)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            val nothingYet = allHistory.isEmpty() && requests.isEmpty() && notices.isEmpty()
            if (nothingYet && !loaded) {
                InboxTitle(title, side.padding(bottom = Spacing.md))
                LoadingView()
            } else {
                val grouped = groupByToday(history, LocalDate.now()) { it.row.atMillis }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    contentPadding = PaddingValues(bottom = Spacing.xl + LocalBottomBarInset.current),
                ) {
                    // What waits for the parent in the whole family. It scrolls away with the rest.
                    item(key = "title") { InboxTitle(title, side) }
                    // Asks show under "All" and "Asks", as the prototype's do.
                    if (filter.showsAsks) {
                        items(requests, key = { it.request.childId + "/" + it.request.id }) { ask ->
                            val req = ask.request
                            val quick = AskText.quickApproveMinutes(req.kind, req.minutes)
                            // Each card names and shows the child who asks.
                            CompositionLocalProvider(LocalAsker provides ask.name.ifBlank { str(R.string.p_your_child) }) {
                                RequestCard(
                                    modifier = side.then(if (ask === requests.first()) Modifier.tourTarget("alerts.request") else Modifier),
                                    request = req,
                                    childKey = ask.childKey,
                                    now = now,
                                    approveLabel = quickApproveLabel(quick),
                                    onApprove = { if (quick > 0) quickApprove(ask) else open(ask) },
                                    onOptions = { open(ask) },
                                    onNotNow = { notNow(ask) },
                                    swipe = quick > 0,
                                )
                            }
                        }
                    }
                    // What needs a look on the family's devices, under "All" and "Alerts".
                    if (notices.isNotEmpty() && filter.showsNotices) item(key = "notices") { NoticeCard(notices, side) }
                    // "Earlier", then the chips that pick what the history shows; they run to both edges.
                    item(key = "earlier") { EarlierHeading(side) }
                    item(key = "filters") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            contentPadding = PaddingValues(horizontal = Spacing.lg),
                        ) {
                            items(InboxFilter.entries, key = { it.name }) { f ->
                                RuleChip(selected = filter == f, onClick = { filter = f }, label = f.label)
                            }
                        }
                    }
                    // "Alerts" with alerts on the card above is not empty, though nothing of the history is one.
                    val alertsShown = filter == InboxFilter.ALERTS && notices.isNotEmpty()
                    if (history.isEmpty() && !alertsShown) {
                        item(key = "none") {
                            EmptyCard(str(R.string.px_nothing_here), str(R.string.ph_inbox_empty), side)
                        }
                    }
                    // Today is split by time of day, newest part first. The walk-through
                    // points at the newest group of history.
                    val parts = grouped[true]?.let { groupByDayPart(it) { row -> row.row.atMillis } }.orEmpty()
                    parts.forEachIndexed { i, (part, rows) ->
                        item(key = "part-${part.name}") { PartLabel(part.label, side) }
                        item(key = "rows-${part.name}") {
                            val target = if (i == 0) Modifier.tourTarget("alerts.history") else Modifier
                            FeedCard(rows, icons, several, actions.openApp, side.then(target), actions.openPlace)
                        }
                    }
                    grouped[false]?.let { before ->
                        val first = grouped[true] == null
                        item { PartLabel(str(R.string.px_before_today), side) }
                        item {
                            val target = if (first) Modifier.tourTarget("alerts.history") else Modifier
                            FeedCard(before, icons, several, actions.openApp, side.then(target), actions.openPlace)
                        }
                    }
                    // "Clear the list" closes the history, as in the prototype.
                    if (history.isNotEmpty()) item(key = "clear") { ClearTheList(side) { clear() } }
                }
            }
        }
    }
}

/**
 * "2 things need you": the page's title. The Menu and the phone's Back lead away, as on the
 * other pages the Menu opens.
 */
@Composable
private fun InboxTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = OkType.pageTitle.tracked(TITLE_TRACKING),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 2,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .heightIn(min = 50.dp)
            .wrapContentHeight()
            .tourTarget("alerts.title")
            .semantics { heading() },
    )
}

private const val TITLE_TRACKING = -0.035f
private const val HEADING_TRACKING = -0.028f

/** "Earlier": the heading over the history and its chips. */
@Composable
private fun EarlierHeading(modifier: Modifier = Modifier) {
    Text(
        str(R.string.p_earlier),
        style = OkType.sheetTitle.copy(fontSize = 20.sp, lineHeight = 25.sp).tracked(HEADING_TRACKING),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(top = 6.dp).semantics { heading() },
    )
}

/** "Afternoon", "Morning": the small grey name over one part of the history. */
@Composable
private fun PartLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 15.5.sp),
        color = AppTheme.colors.secondaryLabel,
        modifier = modifier.padding(top = 2.dp).semantics { heading() },
    )
}

/** "Clear the list", in grey words under the last card; a note with Undo follows. */
@Composable
private fun ClearTheList(modifier: Modifier = Modifier, onClear: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .tourTarget("alerts.clear")
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClickLabel = str(R.string.p_clear_the_history), onClick = onClear),
    ) {
        Text(str(R.string.px_clear_the_list), style = OkType.label.copy(fontSize = 17.sp), color = AppTheme.colors.secondaryLabel)
    }
}

/** Nothing to show, on a card: a mark on its tile (stars on pale yellow), a title and a line under it, all in the middle. */
@Composable
internal fun EmptyCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = OkIcons.Stars,
    color: Hue = Hue.YELLOW,
) {
    val dark = AppTheme.colors.dark
    Surface(shape = RoundedCornerShape(26.dp), color = AppTheme.colors.card, modifier = modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 34.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(28.dp)).background(color.fill(dark)),
            ) {
                Icon(icon, contentDescription = null, tint = color.ink(dark), modifier = Modifier.size(46.dp))
            }
            Text(
                title,
                style = OkType.label.copy(fontSize = 19.sp, lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(body, style = OkType.body, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center)
        }
    }
}
