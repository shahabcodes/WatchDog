package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.common.flow.tickerFlow
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.AnimatedEmpty
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Who's asking: the child's name, or "Your child" before it's known. */
internal val LocalAsker = compositionLocalOf { "Your child" }

@Composable
fun AlertsScreen(
    onBack: () -> Unit,
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val name by viewModel.childName.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalAsker provides name.ifBlank { "Your child" }) {
        AlertsScreenContent(onBack, viewModel, name)
    }
}

@Composable
private fun AlertsScreenContent(
    onBack: () -> Unit,
    viewModel: AlertsViewModel,
    name: String,
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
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
                "Told ${name.ifBlank { "your child" }} not now",
                actionLabel = "Undo",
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

    Box(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = Spacing.lg),
        ) {
            // Header: back circle, "Notifications" and whose they are.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg, bottom = Spacing.md),
            ) {
                Surface(
                    shape = CircleShape,
                    color = AppTheme.colors.card,
                    border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
                    modifier = Modifier.size(44.dp).clickable(onClick = onBack),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.size(14.dp))
                Column(modifier = Modifier.weight(1f).tourTarget("alerts.title")) {
                    // One line always: at a large font the title shrinks rather than
                    // breaking mid-word ("Notificatio / ns").
                    var titleSize by remember { mutableStateOf(TITLE_SIZE) }
                    Text(
                        "Notifications",
                        fontFamily = AppFonts.display,
                        fontSize = titleSize,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        softWrap = false,
                        onTextLayout = { layout ->
                            if (layout.hasVisualOverflow && titleSize > MIN_TITLE_SIZE) titleSize *= SHRINK_STEP
                        },
                    )
                    // The bell is per child: say whose it is.
                    if (name.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(name, null, size = 18.dp, childId = childKey)
                            Spacer(Modifier.size(6.dp))
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = AppTheme.colors.secondaryLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                ShowMeHowButton(FeatureGuides.BELL)
            }

            if (history.isEmpty() && requests.isEmpty()) {
                if (loaded) EmptyAlerts(name) else LoadingView()
            } else {
                val grouped = groupByToday(history, LocalDate.now()) { it.atMillis }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    if (requests.isNotEmpty()) {
                        item { SectionLabel("REQUESTS") }
                        items(requests, key = { it.childId + "/" + it.id }) { req ->
                            val quick = AskText.quickApproveMinutes(req.kind, req.minutes)
                            RequestCard(
                                modifier = if (req === requests.first()) Modifier.tourTarget("alerts.request") else Modifier,
                                request = req,
                                icon = icons[req.appPackage],
                                childKey = childKey,
                                now = now,
                                approveLabel = quickApproveLabel(quick),
                                onApprove = { if (quick > 0) quickApprove(req) else approveReq = req },
                                onOptions = if (quick > 0) ({ approveReq = req }) else null,
                                onNotNow = { notNow(req) },
                            )
                        }
                    }
                    // The walk-through points at the newest group of history. "Clear all"
                    // sits on that group's label, away from the header's ? button.
                    val onClear = { confirmClear = true }
                    grouped[true]?.let { todayRows ->
                        item { SectionLabel("TODAY", onClear) }
                        item { FeedCard(todayRows, icons, Modifier.tourTarget("alerts.history")) }
                    }
                    grouped[false]?.let { earlier ->
                        val first = grouped[true] == null
                        item { SectionLabel("EARLIER", if (first) onClear else null) }
                        item { FeedCard(earlier, icons, if (first) Modifier.tourTarget("alerts.history") else Modifier) }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(Spacing.lg),
        )
    }
}

/** A section's label; the first history section also carries "Clear all" ([onClear]). */
@Composable
private fun SectionLabel(text: String, onClear: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.weight(1f).padding(top = Spacing.sm, bottom = Spacing.xs),
        )
        if (onClear != null) {
            Text(
                "Clear all",
                color = AppTheme.colors.accent,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .tourTarget("alerts.clear")
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Clear the history", onClick = onClear)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
    }
}

/** "Clear all" wipes the history for every parent, with no way back: ask first. */
@Composable
private fun ClearHistoryDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val whose = if (name.isBlank()) "your child's" else "$name's"
    ConfirmDialog(
        title = "Clear $whose history?",
        message = "Place alerts, answered asks and blocked apps go from this list for every parent. " +
            "This can't be undone. Asks still waiting stay.",
        confirmText = "Clear",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

private val TITLE_SIZE = 28.sp
private val MIN_TITLE_SIZE = 18.sp
private const val SHRINK_STEP = 0.9f

@Composable
private fun EmptyAlerts(name: String) {
    val who = name.ifBlank { "your child" }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        AnimatedEmpty(
            anim = Anim.CORGI_SLEEP,
            title = "All quiet",
            body = "Nothing for $who yet. You'll see here when $who arrives at or leaves a saved place, " +
                "asks you for something, or tries to open a blocked app.",
            modifier = Modifier.padding(20.dp),
        )
    }
}
