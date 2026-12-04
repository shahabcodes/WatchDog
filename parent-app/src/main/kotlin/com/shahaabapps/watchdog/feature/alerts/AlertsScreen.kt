package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.messaging.AskText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun AlertsScreen(
    onBack: () -> Unit,
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val name by viewModel.childName.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(LocalAsker provides name.ifBlank { "Your child" }) {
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
    val icons by viewModel.appIcons.collectAsStateWithLifecycle()
    val childKey by viewModel.childKey.collectAsStateWithLifecycle()
    val asker = LocalAsker.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // "2 min ago" moves on while the screen is open.
    val now by androidx.compose.runtime.produceState(System.currentTimeMillis()) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            value = System.currentTimeMillis()
        }
    }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it, withDismissAction = true) }
    }

    // "Not now" needs no confirm: it's gentle, and Undo takes it back while
    // the answer is still held (see AlertsViewModel.notNow).
    fun notNow(req: TimeRequest) {
        viewModel.notNow(req)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("Told ${name.ifBlank { "your child" }} not now", actionLabel = "Undo", duration = SnackbarDuration.Short)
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
    var deepLinkHandled by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    androidx.compose.runtime.LaunchedEffect(requests) {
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

    approveReq?.takeIf { it.kind == RequestKind.SUPERVISED_ACCESS }?.let { req ->
        ApproveSupervisedDialog(
            request = req,
            onApprove = { every -> viewModel.approveSupervised(req, every); approveReq = null },
            onDismiss = { approveReq = null },
        )
    }
    approveReq?.takeIf { it.kind == RequestKind.LIFT_HOURS }?.let { req ->
        com.shahaabapps.core.ui.components.ConfirmDialog(
            title = "Remove the set hours?",
            message = "${req.appLabel.ifBlank { "The app" }} will work at any time. Its daily limit, if it has one, stays.",
            confirmText = "Remove hours",
            onConfirm = { viewModel.liftHours(req); approveReq = null },
            onDismiss = { approveReq = null },
        )
    }
    approveReq?.takeIf { it.kind == RequestKind.ALLOW_INSTALL }?.let { req ->
        com.shahaabapps.core.ui.components.ConfirmDialog(
            title = "Allow this install?",
            message = "${req.appLabel.ifBlank { "The app" }} can then be installed from outside the Play Store" +
                (if (req.phone.isNotBlank()) " on ${req.phone}" else "") +
                ". Only allow apps you trust." +
                (if (req.appPackage.isNotBlank()) "\n\n${req.appPackage}" else ""),
            confirmText = "Allow",
            onConfirm = { viewModel.allowInstall(req); approveReq = null },
            onDismiss = { approveReq = null },
        )
    }
    approveReq?.takeIf {
        it.kind != RequestKind.SUPERVISED_ACCESS &&
            it.kind != RequestKind.LIFT_HOURS &&
            it.kind != RequestKind.ALLOW_INSTALL
    }?.let { req ->
        ApproveRequestDialog(
            request = req,
            onApprove = { grantUntil -> viewModel.respond(req.id, true, grantUntil); approveReq = null },
            onAlways = { viewModel.approveAlways(req); approveReq = null },
            onSupervised = { every -> viewModel.approveSupervised(req, every); approveReq = null },
            onDismiss = { approveReq = null },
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
                    border = BorderStroke(1.dp, AppTheme.colors.separator),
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
                    Text(
                        "Notifications",
                        fontFamily = AppFonts.display,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    // The bell is per child: say whose it is.
                    if (name.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.shahaabapps.core.ui.components.Avatar(name, null, size = 18.dp, childId = childKey)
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
                com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(com.shahaabapps.watchdog.feature.guide.FeatureGuides.BELL)
                if (history.isNotEmpty()) {
                    Text(
                        "Clear all",
                        color = AppTheme.colors.accent,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .tourTarget("alerts.clear")
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.clearAll() }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                    )
                }
            }

            if (history.isEmpty() && requests.isEmpty()) {
                EmptyAlerts(name)
            } else {
                val today = LocalDate.now()
                val grouped = history.groupBy { millisToDate(it.atMillis) == today }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp),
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
                                approveLabel = if (quick > 0) "Approve ${AskText.duration(quick)}" else "Approve",
                                onApprove = { if (quick > 0) quickApprove(req) else approveReq = req },
                                onOptions = if (quick > 0) ({ approveReq = req }) else null,
                                onNotNow = { notNow(req) },
                            )
                        }
                    }
                    // The walk-through points at the newest group of history.
                    grouped[true]?.let { todayRows ->
                        item { SectionLabel("TODAY") }
                        item { FeedCard(todayRows, Modifier.tourTarget("alerts.history")) }
                    }
                    grouped[false]?.let { earlier ->
                        item { SectionLabel("EARLIER") }
                        item { FeedCard(earlier, if (grouped[true] == null) Modifier.tourTarget("alerts.history") else Modifier) }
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

/** Approving supervised access: the app becomes Supervised; pick how often to capture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApproveSupervisedDialog(
    request: TimeRequest,
    onApprove: (watchEverySeconds: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var every by remember { mutableStateOf(60) }
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = "Allow it supervised?",
        icon = Icons.Filled.CheckCircle,
        confirmText = "Allow supervised",
        onConfirm = { onApprove(every) },
    ) {
        Text(
            "${request.appLabel.ifBlank { "The app" }} will be unblocked and set to Supervised: you get " +
                "screenshots of it while it's in use. You can change this in Apps any time.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        Spacer(Modifier.height(Spacing.md))
        EveryChips(every) { every = it }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EveryChips(every: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        listOf(300 to "Every 5 min", 60 to "1 a minute", 30 to "2 a minute", 15 to "4 a minute").forEach { (s, label) ->
            FilterChip(selected = every == s, onClick = { onPick(s) }, label = { Text(label) })
        }
    }
}

/**
 * Approve options, as one list: a few lengths of time, until a clock time,
 * and (for an app that's blocked or new) Always or Supervised. Produces an
 * absolute wall-clock end the child enforces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApproveRequestDialog(
    request: TimeRequest,
    onApprove: (grantUntilMillis: Long) -> Unit,
    onAlways: () -> Unit,
    onSupervised: (watchEverySeconds: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    // An ask to unlock a blocked (or new) app can also be allowed for good, or
    // allowed with screenshots, instead of for a while.
    val lasting = request.kind == RequestKind.UNLOCK_APP && request.appPackage.isNotBlank()
    val asked = request.minutes.takeIf { it > 0 }
    val durations = (listOfNotNull(asked) + listOf(15, 30, 60, 120)).distinct().sorted()
    var choice by remember { mutableStateOf<Grant>(Grant.For(AskText.quickApproveMinutes(request.kind, request.minutes))) }
    var every by remember { mutableStateOf(60) }
    var untilMinute by remember { mutableStateOf<Int?>(null) }
    var pickTime by remember { mutableStateOf(false) }

    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = if (lasting) "How should it be allowed?" else "Allow for how long?",
        confirmText = when (choice) {
            Grant.Always -> "Always allow"
            Grant.Supervised -> "Allow supervised"
            else -> "Approve"
        },
        confirmEnabled = choice != Grant.Until || untilMinute != null,
        onConfirm = {
            when (val c = choice) {
                is Grant.For -> onApprove(System.currentTimeMillis() + c.minutes * 60_000L)
                Grant.Until -> untilMinute?.let { onApprove(minuteOfDayToFutureMillis(it)) }
                Grant.Always -> onAlways()
                Grant.Supervised -> onSupervised(every)
            }
        },
    ) {
        Text(
            "${LocalAsker.current} ${AskText.asks(request.kind, request.appLabel, request.minutes)}.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        Spacer(Modifier.height(Spacing.sm))
        Column(
            modifier = Modifier
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            durations.forEach { m ->
                OptionRow(
                    label = if (lasting) "For ${AskText.duration(m)}" else AskText.duration(m),
                    detail = if (m == asked) "What they asked for" else null,
                    selected = choice == Grant.For(m),
                ) { choice = Grant.For(m) }
            }
            OptionRow(
                label = untilMinute?.let { "Until ${clockLabel(it)}" } ?: "Until a time…",
                detail = if (untilMinute != null && choice == Grant.Until) "Tap to change the time" else null,
                selected = choice == Grant.Until,
            ) {
                if (choice == Grant.Until || untilMinute == null) pickTime = true
                choice = Grant.Until
            }
            if (lasting) {
                OptionRow(
                    label = "Always",
                    detail = "Unblocked for good, no screenshots. Any limits or hours still apply.",
                    selected = choice == Grant.Always,
                ) { choice = Grant.Always }
                OptionRow(
                    label = "Supervised",
                    detail = "Unblocked, and you get screenshots while it's in use.",
                    selected = choice == Grant.Supervised,
                ) { choice = Grant.Supervised }
                if (choice == Grant.Supervised) {
                    Box(Modifier.padding(start = 40.dp)) { EveryChips(every) { every = it } }
                }
            }
        }
    }

    if (pickTime) {
        val initial = untilMinute ?: run {
            val c = java.util.Calendar.getInstance()
            c.add(java.util.Calendar.HOUR_OF_DAY, 1)
            c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
        }
        val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = false)
        com.shahaabapps.core.ui.components.AppDialog(
            onDismiss = { pickTime = false },
            title = "Available until",
            confirmText = "Set",
            onConfirm = { untilMinute = state.hour * 60 + state.minute; pickTime = false },
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        }
    }
}

/** One choice in the approve list: a radio, its label and an optional line under it. */
@Composable
private fun OptionRow(label: String, detail: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(start = 4.dp, end = 12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
            }
        }
    }
}

private val clockFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private fun clockLabel(minuteOfDay: Int): String =
    java.time.LocalTime.of(minuteOfDay / 60, minuteOfDay % 60).format(clockFmt)

/** The next time today/tomorrow matching [minuteOfDay], as wall-clock millis. */
private fun minuteOfDayToFutureMillis(minuteOfDay: Int): Long {
    val c = java.util.Calendar.getInstance()
    c.set(java.util.Calendar.HOUR_OF_DAY, minuteOfDay / 60)
    c.set(java.util.Calendar.MINUTE, minuteOfDay % 60)
    c.set(java.util.Calendar.SECOND, 0)
    c.set(java.util.Calendar.MILLISECOND, 0)
    if (c.timeInMillis <= System.currentTimeMillis()) c.add(java.util.Calendar.DAY_OF_YEAR, 1)
    return c.timeInMillis
}

/**
 * An ask waiting for an answer: the app's icon with the child's avatar on it,
 * "YouTube — supervised", "Leo · 2 min ago", then Approve / Not now.
 */
@Composable
private fun RequestCard(
    request: TimeRequest,
    icon: String?,
    childKey: String,
    now: Long,
    approveLabel: String,
    onApprove: () -> Unit,
    onOptions: (() -> Unit)?,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val asker = LocalAsker.current
    val aboutApp = AskText.isAboutApp(request.kind, request.appLabel)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.accent.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(50.dp)) {
                    if (aboutApp) {
                        com.shahaabapps.core.ui.components.AppIcon(icon, request.appLabel, size = 44.dp)
                        com.shahaabapps.core.ui.components.Avatar(
                            asker, null,
                            size = 22.dp,
                            childId = childKey,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .border(2.dp, AppTheme.colors.card, CircleShape),
                        )
                    } else {
                        com.shahaabapps.core.ui.components.Avatar(asker, null, size = 44.dp, childId = childKey)
                    }
                }
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        AskText.cardTitle(request.kind, request.appLabel, request.minutes),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            asker,
                            request.phone.ifBlank { null }?.let { "on $it" },
                            agoLabel(request.createdAtMillis, now).ifBlank { null },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppTheme.colors.accent)
                        .clickable(onClick = onApprove),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(approveLabel, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(BorderStroke(1.dp, AppTheme.colors.separator), RoundedCornerShape(14.dp))
                        .clickable(onClick = onNotNow),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Not now", color = AppTheme.colors.secondaryLabel, fontWeight = FontWeight.Bold)
                }
            }
            if (onOptions != null) {
                Text(
                    "Other options",
                    color = AppTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOptions)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = AppTheme.colors.secondaryLabel,
        modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xs),
    )
}

@Composable
private fun FeedCard(rows: List<FeedRow>, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            rows.forEachIndexed { i, row ->
                when (row) {
                    is FeedRow.Place -> AlertRow(row.item)
                    is FeedRow.Answered -> AnsweredRow(row.request)
                    is FeedRow.Blocked -> BlockedRow(row.attempt)
                }
                if (i != rows.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AppTheme.colors.separator.copy(alpha = 0.6f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertRow(item: AlertItem) {
    val event = item.event
    val entered = event.transition == GeofenceTransition.ENTER
    // "Arrived at Home" for a saved place; a clearly different phrase when the
    // place isn't one of the saved locations.
    val title = when {
        item.known && item.placeName != null ->
            if (entered) "Arrived at ${item.placeName}" else "Left ${item.placeName}"
        else ->
            if (entered) "Arrived at an unknown place" else "Left an unknown place"
    }
    FeedLine(
        icon = if (entered) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
        highlight = entered,
        title = title,
        detail = listOf(timeLabel(event.timestampMillis), item.phone),
    )
}

/** An answered ask: what was asked, what was decided and when ("Not now · 2:09 PM"). */
@Composable
private fun AnsweredRow(request: TimeRequest) {
    val approved = request.status == RequestStatus.APPROVED
    val asked = AskText.asks(request.kind, request.appLabel, request.minutes).replaceFirst("asks", "asked")
    val decision = when {
        !approved -> "Not now"
        request.grantUntilMillis > 0 -> "Approved until ${timeLabel(request.grantUntilMillis)}"
        else -> "Approved"
    }
    FeedLine(
        icon = if (approved) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
        highlight = approved,
        title = "${LocalAsker.current} $asked",
        detail = listOf(decision, timeLabel(request.respondedAtMillis), request.phone),
    )
}

/** "Leo tried to open Chrome" (blocked, and why). */
@Composable
private fun BlockedRow(attempt: com.shahaabapps.watchdog.messaging.BellLog.Attempt) {
    FeedLine(
        icon = Icons.Filled.Block,
        highlight = false,
        title = if (attempt.reason == com.shahaabapps.watchdog.messaging.WatchdogMessagingService.UPDATED_OUTSIDE) {
            "${LocalAsker.current} updated ${attempt.label.ifBlank { "a blocked app" }}"
        } else {
            "${LocalAsker.current} tried to open ${attempt.label.ifBlank { "a blocked app" }}"
        },
        detail = listOf(
            attempt.reason,
            if (attempt.count > 1 && attempt.reason != com.shahaabapps.watchdog.messaging.WatchdogMessagingService.UPDATED_OUTSIDE) "tried ${attempt.count} times" else "",
            timeLabel(attempt.atMillis),
        ),
    )
}

@Composable
private fun FeedLine(icon: ImageVector, highlight: Boolean, title: String, detail: List<String>) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    if (highlight) AppTheme.colors.accent.copy(alpha = 0.16f)
                    else AppTheme.colors.separator.copy(alpha = 0.5f),
                ),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (highlight) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                detail.filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}

@Composable
private fun EmptyAlerts(name: String) {
    val who = name.ifBlank { "your child" }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        modifier = Modifier.fillMaxWidth(),
    ) {
        com.shahaabapps.watchdog.ui.AnimatedEmpty(
            anim = com.shahaabapps.watchdog.ui.Anim.CORGI_SLEEP,
            title = "All quiet",
            body = "Nothing for $who yet. You'll see here when $who arrives at or leaves a saved place, " +
                "asks you for something, or tries to open a blocked app.",
            modifier = Modifier.padding(20.dp),
        )
    }
}

private fun millisToDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val dateFmt = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())

private fun timeLabel(millis: Long): String {
    if (millis <= 0) return ""
    val zdt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return if (zdt.toLocalDate() == LocalDate.now()) zdt.format(timeFmt) else zdt.format(dateFmt)
}

/** "just now", "2 min ago", "3 h ago", then the clock time. */
private fun agoLabel(millis: Long, now: Long): String {
    if (millis <= 0) return ""
    val m = ((now - millis) / 60_000L).coerceAtLeast(0)
    return when {
        m < 1 -> "just now"
        m < 60 -> "$m min ago"
        m < 6 * 60 -> "${m / 60} h ago"
        else -> timeLabel(millis)
    }
}

/** How an ask is approved, as picked in the options list. */
private sealed interface Grant {
    data class For(val minutes: Int) : Grant
    data object Until : Grant
    data object Always : Grant
    data object Supervised : Grant
}

/** Who's asking: the child's name, or "Your child" before it's known. */
private val LocalAsker = androidx.compose.runtime.compositionLocalOf { "Your child" }
