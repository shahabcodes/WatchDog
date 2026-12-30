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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.WhichChildRow
import com.shahaabapps.watchdog.feature.overview.PendingAsksViewModel
import com.shahaabapps.watchdog.feature.usage.RuleChip
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.ui.IconEmpty
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Who's asking: the child's name, or "Your child" before it's known. */
internal val LocalAsker = compositionLocalOf { str(R.string.p_your_child) }

@Composable
fun AlertsScreen(
    /** The family and the child shown, for the row that picks whose Inbox this is. */
    children: List<ChildChoice> = emptyList(),
    selectedChildId: String = "",
    onSelectChild: (String) -> Unit = {},
    /** What needs a look on this child's devices now (the notices Home shows), each with the way to its fix. */
    notices: List<InboxNotice> = emptyList(),
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val name by viewModel.childName.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalAsker provides name.ifBlank { str(R.string.p_your_child) }) {
        // Asks waiting for the other children too: a dot on their face, and counted in the title.
        val asksVm: PendingAsksViewModel = hiltViewModel()
        val ids = children.map { it.id }
        val waiting by remember(ids) { asksVm.counts(ids) }.collectAsStateWithLifecycle(emptyMap())
        val elsewhere = waiting.filterKeys { it != selectedChildId }
        AlertsScreenContent(viewModel, name, elsewhere.values.sum(), notices) {
            WhichChildRow(children, selectedChildId, onSelectChild, waiting = elsewhere)
        }
    }
}

@Composable
private fun AlertsScreenContent(
    viewModel: AlertsViewModel,
    name: String,
    /** Asks waiting for the other children. */
    waitingElsewhere: Int,
    notices: List<InboxNotice>,
    whichChild: @Composable () -> Unit,
) {
    val allHistory by viewModel.history.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(InboxFilter.ALL) }
    val history = remember(allHistory, filter) { allHistory.filter(filter::shows) }
    val requests by viewModel.pendingRequests.collectAsStateWithLifecycle()
    val loaded by viewModel.loaded.collectAsStateWithLifecycle()
    val icons by viewModel.appIcons.collectAsStateWithLifecycle()
    val childKey by viewModel.childKey.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // "2 min ago" moves on while the screen is open.
    val now by remember { tickerFlow(60_000L).map { System.currentTimeMillis() } }
        .collectAsState(System.currentTimeMillis())
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it, withDismissAction = true) }
    }

    // "Not now" needs no confirm: it's gentle, and Undo takes it back while
    // the answer is still held (see AlertsViewModel.notNow).
    fun notNow(req: TimeRequest) {
        viewModel.notNow(req)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                str(R.string.pb_told_x_not_now, name.ifBlank { str(R.string.pb_your_child) }),
                actionLabel = str(R.string.p_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoNotNow(req.id)
        }
    }

    // One tap on Approve: what the child asked for, or half an hour.
    fun quickApprove(req: TimeRequest) {
        val minutes = AskText.quickApproveMinutes(req.kind, req.minutes)
        viewModel.respond(req.id, true, System.currentTimeMillis() + minutes * 60_000L)
    }

    // The ask whose approve options are open (from "Other options", an Approve
    // that changes a rule for good, or a notification's Approve button).
    var approveReq by remember { mutableStateOf<TimeRequest?>(null) }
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
        val target = requests.firstOrNull { it.id == id } ?: return@LaunchedEffect
        if (approve) approveReq = target else notNow(target)
        deepLinkHandled = true
    }

    approveReq?.let { req ->
        ApproveDialogs(request = req, viewModel = viewModel, onDone = { approveReq = null })
    }

    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        ClearHistoryDialog(
            name = name,
            onConfirm = {
                confirmClear = false
                viewModel.clearAll()
            },
            onDismiss = { confirmClear = false },
        )
    }

    // The walk-through pages down to "Clear the list", which closes the history.
    val listState = rememberLazyListState()
    TourScroller(listState)
    // A new ask goes in above what the list already shows, so the list would keep its place
    // and leave the ask's face and sentence off the top. Bring it into view while the parent
    // is still near the top.
    val topAsk = requests.firstOrNull()?.let { it.childId + "/" + it.id }
    LaunchedEffect(topAsk, requests.size) {
        if (topAsk != null && listState.firstVisibleItemIndex <= requests.size) listState.scrollToItem(0)
    }
    val side = Modifier.padding(horizontal = Spacing.lg)
    Box(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            // Header: what waits for the parent, then whose Inbox this is. The Menu and
            // the phone's Back lead away, as on the other pages the Menu opens.
            Text(
                inboxTitle(requests.size + waitingElsewhere + notices.size, loaded),
                style = OkType.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                modifier = side
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .padding(top = Spacing.sm, bottom = Spacing.md)
                    .tourTarget("alerts.title")
                    .semantics { heading() },
            )
            Box(side.padding(bottom = Spacing.md)) { whichChild() }

            val nothingYet = allHistory.isEmpty() && requests.isEmpty() && notices.isEmpty()
            if (nothingYet && !loaded) {
                LoadingView()
            } else {
                val grouped = groupByToday(history, LocalDate.now()) { it.atMillis }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    contentPadding = PaddingValues(bottom = Spacing.xl + LocalBottomBarInset.current),
                ) {
                    // Asks show under "All" and "Asks", as the prototype's do.
                    if (filter.showsAsks) {
                        items(requests, key = { it.childId + "/" + it.id }) { req ->
                            val quick = AskText.quickApproveMinutes(req.kind, req.minutes)
                            RequestCard(
                                modifier = side.then(if (req === requests.first()) Modifier.tourTarget("alerts.request") else Modifier),
                                request = req,
                                childKey = childKey,
                                now = now,
                                approveLabel = quickApproveLabel(quick),
                                onApprove = { if (quick > 0) quickApprove(req) else approveReq = req },
                                onOptions = if (quick > 0) ({ approveReq = req }) else null,
                                onNotNow = { notNow(req) },
                            )
                        }
                    }
                    // What needs a look on the child's devices, under "All" and "Alerts".
                    if (notices.isNotEmpty() && filter.showsNotices) item(key = "notices") { NoticeCard(notices, side) }
                    // "Earlier", then the chips that pick what the history shows; they run to both edges.
                    item(key = "earlier") { EarlierHeading(side) }
                    item(key = "filters") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = 2.dp),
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
                    val parts = grouped[true]?.let { groupByDayPart(it) { row -> row.atMillis } }.orEmpty()
                    parts.forEachIndexed { i, (part, rows) ->
                        item(key = "part-${part.name}") { PartLabel(part.label, side) }
                        item(key = "rows-${part.name}") {
                            FeedCard(rows, icons, childKey, side.then(if (i == 0) Modifier.tourTarget("alerts.history") else Modifier))
                        }
                    }
                    grouped[false]?.let { earlier ->
                        val first = grouped[true] == null
                        item { PartLabel(str(R.string.px_before_today), side) }
                        item {
                            FeedCard(earlier, icons, childKey, side.then(if (first) Modifier.tourTarget("alerts.history") else Modifier))
                        }
                    }
                    // "Clear the list" closes the history, as in the prototype.
                    if (history.isNotEmpty()) item(key = "clear") { ClearTheList(side) { confirmClear = true } }
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = LocalBottomBarInset.current)
                .padding(Spacing.lg),
        )
    }
}

/** "Earlier": the heading over the history and its chips. */
@Composable
private fun EarlierHeading(modifier: Modifier = Modifier) {
    Text(
        str(R.string.p_earlier),
        style = OkType.sheetTitle.copy(fontSize = 20.sp, lineHeight = 25.sp),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(top = Spacing.sm).semantics { heading() },
    )
}

/** "Afternoon", "Morning": the small grey name over one part of the history. */
@Composable
private fun PartLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 15.5.sp),
        color = AppTheme.colors.secondaryLabel,
        modifier = modifier.padding(top = Spacing.sm).semantics { heading() },
    )
}

/** "Clear the list", in grey words under the last card; it asks first. */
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

/** "Clear all" wipes the history for every parent, with no way back: ask first. */
@Composable
private fun ClearHistoryDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = if (name.isBlank()) str(R.string.pb_clear_your_childs_history) else str(R.string.pb_clear_x_s_history, name),
        message = str(R.string.p_place_alerts_answered_asks_and),
        confirmText = str(R.string.p_clear),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** The empty state on a card: stars, a title and a line under it. */
@Composable
private fun EmptyCard(title: String, body: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(26.dp), color = AppTheme.colors.card, modifier = modifier.fillMaxWidth()) {
        IconEmpty(icon = OkIcons.Stars, title = title, body = body, modifier = Modifier.padding(20.dp))
    }
}
