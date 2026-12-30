package com.shahaabapps.watchdog.feature.usage

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.util.backMove
import com.shahaabapps.watchdog.util.forwardMove
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How long the rule page's "saved" line stays, and how long while it offers Undo (as a note with Undo does anywhere else). */
private const val PAGE_NOTICE_MS = 5_000L
private const val PAGE_UNDO_MS = 10_000L

/**
 * The Apps tab: the child's apps with today's use, and (tap one) that app's rule
 * on a page of its own in place of the list.
 */
@Composable
fun UsageScreen(
    onBack: () -> Unit,
    embedded: Boolean = false,
    /** Package whose rule page to open once (from a blocked-app alert). */
    openApp: String? = null,
    /** Opens the watched-app screenshots, for one app or (null) all of them. */
    onOpenWatched: (packageName: String?) -> Unit = {},
    /** The family and the child shown, for the row that picks whose apps these are. */
    children: List<ChildChoice> = emptyList(),
    selectedChildId: String = "",
    onSelectChild: (String) -> Unit = {},
    viewModel: UsageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val page by viewModel.rulePage.collectAsStateWithLifecycle()
    val allowedUntil by viewModel.allowedUntil.collectAsStateWithLifecycle()
    val child by viewModel.child.collectAsStateWithLifecycle()
    val hoursAsks by viewModel.hoursAsks.collectAsStateWithLifecycle()
    val shotsByApp by viewModel.shotsTodayByApp.collectAsStateWithLifecycle()
    // Bedtime and school time, for the ready-made hours on an app's page.
    val restModel: HoursRestViewModel = hiltViewModel()
    LaunchedEffect(selectedChildId) { restModel.show(selectedChildId) }
    val rest by restModel.rest.collectAsStateWithLifecycle()
    // The app being looked at ("Look" on a new app): its page is the four answers, until it closes.
    var looking by rememberSaveable { mutableStateOf<String?>(null) }
    var deciding by remember { mutableStateOf(false) }
    var touring by remember { mutableStateOf(false) }
    (page as? RulePageState.Ready)?.let { ready ->
        if (ready.reviewing && !touring && looking != ready.app.packageName) SideEffect { looking = ready.app.packageName }
    }
    val isLook: (RulePageState) -> Boolean = { shown ->
        shown is RulePageState.Ready && !touring && (shown.reviewing || looking == shown.app.packageName)
    }
    // On the four answers there is no line at the foot: what happened is said in the app's own note.
    val pageNotice = ruleNotices(viewModel) { viewModel.rulePageOpen && looking == null }

    // Opened once, as soon as it's asked for (the page itself waits for the rule to
    // load); saved, so coming back to the tab doesn't reopen it.
    var openedApp by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openApp) {
        if (openApp == null || openApp == openedApp) return@LaunchedEffect
        openedApp = openApp
        looking = null
        viewModel.openRule(openApp)
    }
    // The walk-through opens the first app's rule page for its steps.
    TourScene("activity.rule") { open ->
        // The walk-through points at the full page's controls, so it gets that page whatever the app.
        touring = open
        looking = null
        if (open) state.rows.firstOrNull()?.let { viewModel.openRule(it.app.packageName) } else viewModel.closeRule()
    }
    val listState = rememberListKeptAtTop(state)
    val focusManager = LocalFocusManager.current

    Box(modifier = Modifier.fillMaxSize()) {
        // The page shown last, so it can slide away after it has been closed.
        val lastPage = remember { mutableStateOf(page) }
        page?.let { lastPage.value = it }
        AnimatedContent(
            targetState = page != null,
            transitionSpec = {
                // The app's page lies over the list, going in and coming out.
                if (targetState) forwardMove() else backMove()
            },
            label = str(R.string.p_app_rule_page),
        ) { open ->
            val current = if (open) page ?: lastPage.value else null
            if (current == null) {
                AppsList(
                    state = state,
                    child = child,
                    embedded = embedded,
                    allowedUntil = allowedUntil,
                    listState = listState,
                    actions = AppsListActions(
                        onBack = onBack,
                        onQuery = viewModel::setQuery,
                        onFilter = viewModel::setFilter,
                        onSort = viewModel::setSort,
                        onOpenApp = { packageName ->
                            // The search box goes with the list: let go of it (and its keyboard) first.
                            focusManager.clearFocus()
                            looking = null
                            viewModel.openRule(packageName)
                        },
                        onOpenWatched = { onOpenWatched(null) },
                        onSetOpen = viewModel::setOpen,
                        children = children,
                        selectedChildId = selectedChildId,
                        onSelectChild = onSelectChild,
                    ),
                )
            } else {
                // System Back closes the page, as its arrow does. Every change has
                // already saved, so there is nothing to lose (or to ask about).
                BackHandler { viewModel.closeRule() }
                val packageName = (current as? RulePageState.Ready)?.app?.packageName
                if (current is RulePageState.Ready && isLook(current)) {
                    NewAppLook(
                        page = current,
                        childName = child?.name ?: str(R.string.p_your_child),
                        busy = deciding,
                        onBack = viewModel::closeRule,
                        onAnswer = { answer ->
                            deciding = true
                            viewModel.decide(current, answer) { saved ->
                                deciding = false
                                // Saved: back to the list, where the note says so. Not saved: the page stays, to try again.
                                if (saved) viewModel.closeRule()
                            }
                        },
                    )
                    return@AnimatedContent
                }
                RulePage(
                    page = current,
                    child = RulePageChild(
                        name = child?.name ?: str(R.string.p_your_child),
                        key = child?.kidKey,
                        shotsToday = shotsByApp?.let { counts -> packageName?.let { counts[it] ?: 0 } },
                        rest = rest,
                    ),
                    hoursAsk = (current as? RulePageState.Ready)?.let { ready ->
                        hoursAsks[packageName]?.takeIf { ready.rule?.schedule?.isNotEmpty() == true || ready.rule?.hasPhoneHours == true }
                    },
                    notice = pageNotice.value,
                    actions = RulePageActions(
                        onBack = viewModel::closeRule,
                        onSave = { ready, draft, onFailed ->
                            viewModel.saveRule(ready.app, draft, clearReview = ready.newApp, onFailed = onFailed)
                        },
                        // The page stays: it now shows the app with no rule, and its foot offers Undo.
                        onRemove = { ready -> viewModel.clearRule(ready.app.packageName) },
                        onViewShots = { pkg ->
                            viewModel.closeRule()
                            onOpenWatched(pkg)
                        },
                        onLiftHours = { request ->
                            viewModel.liftHours(request)
                            viewModel.closeRule()
                        },
                        onKeepHours = viewModel::declineHoursAsk,
                        onRemovePhoneHours = { ready -> viewModel.removePhoneHours(ready.app.packageName) },
                        onUndo = { notice ->
                            pageNotice.value = null
                            notice.undo?.invoke()
                        },
                        onGiveNow = { ready -> viewModel.giveNow(ready.app) },
                    ),
                )
            }
        }
    }
}

/**
 * Shows what each rule change did (what, for whom, Undo). Over the list it's the
 * app's own note at the foot of the page; on an app's rule page it's the line under
 * the tiles (returned here), so it never covers the tiles the parent is still tapping.
 * Either stays ten seconds while it offers Undo, and Undo answers "Put back".
 */
@Composable
private fun ruleNotices(viewModel: UsageViewModel, onPage: () -> Boolean): MutableState<RuleNotice?> {
    val pageNotice = remember { mutableStateOf<RuleNotice?>(null) }
    var undoNote by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(viewModel) {
        // The latest change replaces whatever is still showing.
        viewModel.notices.collectLatest { notice ->
            if (onPage()) {
                pageNotice.value = notice
                try {
                    delay(if (notice.undo != null) PAGE_UNDO_MS else PAGE_NOTICE_MS)
                } finally {
                    if (pageNotice.value === notice) pageNotice.value = null
                }
            } else {
                OkToasts.show(notice.message, notice.undo?.let { str(R.string.p_undo) }, notice.undo)
                undoNote = if (notice.undo != null) OkToasts.now.value?.id else null
            }
        }
    }
    // Undo is done by this page's model: once the page is left, a note that still offers it is taken down.
    DisposableEffect(viewModel) {
        onDispose { undoNote?.let(OkToasts::clear) }
    }
    return pageNotice
}
