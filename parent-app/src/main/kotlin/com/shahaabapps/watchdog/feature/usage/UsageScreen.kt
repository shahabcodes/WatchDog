package com.shahaabapps.watchdog.feature.usage

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.TourScene
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.util.backEnter
import com.shahaabapps.watchdog.util.backExit
import com.shahaabapps.watchdog.util.forwardEnter
import com.shahaabapps.watchdog.util.forwardExit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How long the rule page's "saved" line (with Undo) stays, as a short snackbar does. */
private const val PAGE_NOTICE_MS = 5_000L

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
    val snackbarHostState = remember { SnackbarHostState() }
    val pageNotice = ruleNotices(viewModel, snackbarHostState)

    // Opened once, as soon as it's asked for (the page itself waits for the rule to
    // load); saved, so coming back to the tab doesn't reopen it.
    var openedApp by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openApp) {
        if (openApp == null || openApp == openedApp) return@LaunchedEffect
        openedApp = openApp
        viewModel.openRule(openApp)
    }
    // The walk-through opens the first app's rule page for its steps.
    TourScene("activity.rule") { open ->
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
                if (targetState) forwardEnter() togetherWith forwardExit() else backEnter() togetherWith backExit()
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
                        onRemove = { ready ->
                            viewModel.clearRule(ready.app.packageName)
                            viewModel.closeRule()
                        },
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
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LocalBottomBarInset.current)
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        )
    }
}

/**
 * Shows what each rule change did (what, for whom, Undo). Over the list it's a
 * snackbar; on an app's rule page it's the line under the tiles (returned here),
 * so it never covers the tiles the parent is still tapping.
 */
@Composable
private fun ruleNotices(viewModel: UsageViewModel, snackbarHostState: SnackbarHostState): MutableState<RuleNotice?> {
    val pageNotice = remember { mutableStateOf<RuleNotice?>(null) }
    LaunchedEffect(viewModel) {
        // The latest change replaces whatever is still showing.
        viewModel.notices.collectLatest { notice ->
            if (viewModel.rulePageOpen) {
                pageNotice.value = notice
                try {
                    delay(PAGE_NOTICE_MS)
                } finally {
                    if (pageNotice.value === notice) pageNotice.value = null
                }
            } else {
                val result = snackbarHostState.showSnackbar(
                    message = notice.message,
                    actionLabel = if (notice.undo != null) str(R.string.p_undo) else null,
                    withDismissAction = notice.undo == null,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) notice.undo?.invoke()
            }
        }
    }
    return pageNotice
}
