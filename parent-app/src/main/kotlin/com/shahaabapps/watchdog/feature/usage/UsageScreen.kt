package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.shahaabapps.core.ui.components.Avatar
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppFonts
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.Hero
import com.shahaabapps.core.ui.components.HeroIconButton
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.core.ui.tour.TourLayer
import com.shahaabapps.core.ui.tour.TourScene
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LIMIT_OPTIONS = listOf(null, 15, 30, 60, 120, 180)

/** How often a supervised app is captured: seconds between shots, and its label. */
private val WATCH_OPTIONS = listOf(300 to "Every 5 min", 60 to "1 a minute", 30 to "2 a minute", 15 to "4 a minute")
private const val DEFAULT_WATCH_SECONDS = 60

private enum class Access { ALLOWED, WATCHED, BLOCKED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageScreen(
    onBack: () -> Unit,
    embedded: Boolean = false,
    /** Package whose rule sheet to open once (from a blocked-app alert). */
    openApp: String? = null,
    /** Opens the watched-app screenshots, for one app or (null) all of them. */
    onOpenWatched: (packageName: String?) -> Unit = {},
    viewModel: UsageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allowedUntil by viewModel.allowedUntil.collectAsStateWithLifecycle()
    val child by viewModel.child.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AppRow?>(null) }
    // Rule saves confirm with a snackbar (what, for whom, Undo) rather than a
    // full-screen celebration that blocks the list.
    val snackbarHostState = remember { SnackbarHostState() }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = notice.message,
                actionLabel = if (notice.undo != null) "Undo" else null,
                withDismissAction = notice.undo == null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) notice.undo?.invoke()
        }
    }
    // Opened once the apps load; saved, so coming back to the tab doesn't reopen it.
    var openedApp by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(openApp, state.loading) {
        if (openApp == null || openApp == openedApp || state.loading) return@LaunchedEffect
        openedApp = openApp
        state.rows.firstOrNull { it.app.packageName == openApp }?.let { editing = it }
    }
    // The walk-through opens the first app's rule sheet for its steps.
    TourScene("activity.rule") { open -> editing = if (open) state.rows.firstOrNull() else null }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .then(if (embedded) Modifier.statusBarsPadding() else Modifier),
    ) {
        if (embedded) {
            Column(modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.sm)) {
                // Rules are per child: say whose apps these are.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    child?.let {
                        Avatar(
                            name = it.name,
                            photoUrl = it.photoUrl,
                            size = 36.dp,
                            childId = it.kidKey,
                            modifier = Modifier.padding(end = Spacing.sm),
                        )
                    }
                    Text(
                        child?.let { "${possessive(it.name)} apps" } ?: "Apps",
                        fontFamily = AppFonts.display,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                    )
                    Spacer(Modifier.weight(1f))
                    com.shahaabapps.watchdog.feature.guide.ShowMeHowButton(com.shahaabapps.watchdog.feature.guide.FeatureGuides.APPS)
                }
                Text(
                    "Screen time today",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                Text(
                    formatDuration(state.totalMinutes),
                    modifier = Modifier.tourTarget("activity.total"),
                    fontFamily = AppFonts.display,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp,
                    color = AppTheme.colors.accent,
                )
            }
        } else {
            Hero(
                title = child?.let { "${possessive(it.name)} screen time" } ?: "Screen time",
                subtitle = "Today",
                actions = {
                    HeroIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
            ) {
                Text(formatDuration(state.totalMinutes), style = MaterialTheme.typography.displayLarge, color = Color.White)
            }
        }

        // Search, filter (which apps) and sort (what order)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("activity.search"),
            )
            // Scrolls edge to edge, padded inside, so the last chip isn't clipped by the margin.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                AppFilter.entries.forEach { f ->
                    FilterChip(
                        selected = state.filter == f,
                        onClick = { viewModel.setFilter(f) },
                        label = { Text(f.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AppTheme.colors.accent,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
            // Sorting is a separate, labelled control so it doesn't read as another filter.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm),
            ) {
                Text(
                    if (state.loading) "" else if (state.rows.size == 1) "1 app" else "${state.rows.size} apps",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.weight(1f),
                )
                SortMenu(
                    sort = state.sort,
                    onSort = viewModel::setSort,
                    modifier = Modifier.tourTarget("activity.sort"),
                )
            }
        }

        when {
            state.loading -> com.shahaabapps.watchdog.ui.PawLoading(label = "Loading apps…", modifier = Modifier.padding(top = Spacing.xl))
            state.rows.isEmpty() -> EmptyApps(
                filter = state.filter,
                query = state.query,
                onShowAll = { viewModel.setFilter(AppFilter.ALL); viewModel.setQuery("") },
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                val maxMinutes = state.rows.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
                if (state.watchedApps > 0) {
                    item(key = "watched") {
                        WatchedCard(apps = state.watchedApps, shotsToday = state.watchShotsToday) { onOpenWatched(null) }
                    }
                }
                items(state.rows, key = { it.app.packageName }) { row ->
                    AppCard(
                        modifier = if (row === state.rows.first()) Modifier.tourTarget("activity.app") else Modifier,
                        row = row,
                        allowedUntilMillis = allowedUntil[row.app.packageName] ?: 0L,
                        showInstalled = state.sort == AppSort.INSTALLED,
                        fraction = (row.minutes.toFloat() / maxMinutes).coerceIn(0f, 1f),
                        onClick = { editing = row },
                    )
                }
            }
        }
    }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        )
    }

    val hoursAsks by viewModel.hoursAsks.collectAsStateWithLifecycle()
    val current = editing
    if (current != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editing = null },
            sheetState = sheetState,
            // Fully expanded, the sheet would otherwise slide under the status bar
            // (drag handle over the clock).
            modifier = Modifier.statusBarsPadding(),
        ) {
            TourLayer()
            RuleEditor(
                app = current.app,
                rule = current.rule,
                minutesToday = current.minutes,
                childPhone = phoneOf(child),
                newApp = current.reviewing,
                newAppBlocked = current.reviewing && current.newAppsBlocked,
                hoursAsk = hoursAsks[current.app.packageName]?.takeIf { current.rule?.schedule?.isNotEmpty() == true },
                onLiftHours = { req ->
                    viewModel.liftHours(req)
                    editing = null
                },
                onKeepHours = { req -> viewModel.declineHoursAsk(req) },
                onSave = { limit, blocked, schedule, watchEvery, scheduleBlocks ->
                    viewModel.saveRule(
                        current.app, limit, blocked, schedule, watchEvery,
                        scheduleBlocks = scheduleBlocks, clearReview = current.newApp,
                    )
                    editing = null
                },
                onViewShots = {
                    editing = null
                    onOpenWatched(current.app.packageName)
                },
                onRemove = {
                    viewModel.clearRule(current.app.packageName)
                    editing = null
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppCard(
    row: AppRow,
    /** An approved ask lets it through until then (0 = none). */
    allowedUntilMillis: Long,
    showInstalled: Boolean,
    fraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CupertinoCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(base64 = row.app.icon, label = row.app.label, size = 40.dp, modifier = Modifier.padding(end = Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                // Name and a short usage figure share the top line, and the status
                // chip sits under the bar, so nothing overlaps at large font sizes.
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = row.app.label.ifBlank { row.app.packageName },
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = usageLabel(row.minutes, row.rule?.dailyLimitMinutes.takeIf { !row.blocked }),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.colors.secondaryLabel,
                        maxLines = 1,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
                // Relative usage bar (busiest app fills the track) — prototype style.
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(AppTheme.colors.separator),
                ) {
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(AppTheme.colors.accent),
                        )
                    }
                }
                val status: Pair<String, Color>? = when {
                    allowedUntilMillis > 0L && (row.blocked || row.restricted) ->
                        "Allowed until ${java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(allowedUntilMillis))}" to AppTheme.colors.success
                    row.blocked -> (if (row.reviewing) "New · Blocked" else "Blocked") to AppTheme.colors.destructive
                    row.supervised -> (if (row.reviewing) "New · Supervised" else "Supervised") to AppTheme.colors.gold
                    row.restricted -> AppFilter.RESTRICTED.label to AppTheme.colors.accent
                    else -> null
                }
                val installed = showInstalled && row.app.installedAtMillis > 0
                if (status != null || installed) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        status?.let { (text, color) -> StatusChip(text = text, color = color) }
                        if (installed) {
                            Text(
                                text = "Installed ${dateLabel(row.app.installedAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.secondaryLabel,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Top of the list while any app is watched: opens all its screenshots. */
@Composable
private fun WatchedCard(apps: Int, shotsToday: Int, onClick: () -> Unit) {
    CupertinoCard(onClick = onClick) {
        CupertinoListRow(
            title = "Supervised apps",
            subtitle = "${if (apps == 1) "1 app" else "$apps apps"} · " +
                if (shotsToday == 1) "1 screenshot today" else "$shotsToday screenshots today",
            leadingIcon = Icons.Filled.Visibility,
            showDivider = false,
            trailing = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            },
        )
    }
}

@Composable
private fun EmptyApps(filter: AppFilter, query: String, onShowAll: () -> Unit) {
    CupertinoCard(modifier = Modifier.padding(horizontal = Spacing.lg).tourTarget("activity.waiting")) {
        if (query.isNotBlank() || filter != AppFilter.ALL) {
            // Say why the list is empty and what to do next.
            val (title, body) = when {
                query.isNotBlank() -> "No apps called “${query.trim()}”" to
                    "Check the spelling, or clear the search to see every app."
                filter == AppFilter.SUPERVISED -> "No supervised apps yet" to
                    "Tap any app and choose Supervised to get screenshots while it's in use."
                filter == AppFilter.BLOCKED -> "No blocked apps" to
                    "Tap any app and choose Blocked to keep it off-limits."
                else -> "No apps have limits yet" to
                    "Tap any app to set a daily limit or the times it can be used."
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
                CupertinoTextButton(text = "Show all apps", onClick = onShowAll)
            }
        } else {
            com.shahaabapps.watchdog.ui.AnimatedEmpty(
                anim = com.shahaabapps.watchdog.ui.Anim.CORGI_BOX,
                title = "Waiting for app list",
                body = "Open Shield on the child's phone — its apps appear here.",
            )
        }
    }
}

/** The app search box, with a leading search icon and a clear button. */
@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text("Search apps") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                }
            }
        } else {
            null
        },
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = AppTheme.colors.card,
            unfocusedContainerColor = AppTheme.colors.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            unfocusedLeadingIconColor = AppTheme.colors.secondaryLabel,
            focusedLeadingIconColor = AppTheme.colors.accent,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 50.dp),
    )
}

/** "Sort: Used time ▾" — a menu, so it isn't mistaken for another filter chip. */
@Composable
private fun SortMenu(sort: AppSort, onSort: (AppSort) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        TextButton(
            onClick = { open = true },
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Sort by ${sort.label}. Change order" },
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Sort,
                contentDescription = null,
                tint = AppTheme.colors.accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                "Sort: ${sort.label}",
                color = AppTheme.colors.accent,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp),
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = AppTheme.colors.accent)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            AppSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = { open = false; onSort(option) },
                    trailingIcon = if (option == sort) {
                        { Icon(Icons.Filled.Check, contentDescription = "Selected", tint = AppTheme.colors.accent) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditor(
    app: InstalledApp,
    rule: AppRule?,
    /** Today's use, shown under the name so the limit can be set against it. */
    minutesToday: Int,
    /** "Emma's phone": whose phone the rule goes to. */
    childPhone: String,
    /** Just installed and awaiting review: supervised until a rule is saved. */
    newApp: Boolean,
    /** Awaiting review and held blocked (the parent's new-apps choice). */
    newAppBlocked: Boolean = false,
    /** The child asked to remove this app's hours (shown as a banner with Remove / Keep). */
    hoursAsk: com.shahaabapps.core.model.TimeRequest? = null,
    onLiftHours: (com.shahaabapps.core.model.TimeRequest) -> Unit = {},
    onKeepHours: (com.shahaabapps.core.model.TimeRequest) -> Unit = {},
    onSave: (
        dailyLimitMinutes: Int?,
        blocked: Boolean,
        schedule: List<TimeWindow>,
        watchEverySeconds: Int,
        scheduleBlocks: Boolean,
    ) -> Unit,
    onRemove: () -> Unit,
    onViewShots: () -> Unit,
) {
    var access by remember {
        mutableStateOf(
            when {
                rule?.blocked == true || newAppBlocked -> Access.BLOCKED
                (rule?.watchEverySeconds ?: 0) > 0 || newApp -> Access.WATCHED
                else -> Access.ALLOWED
            },
        )
    }
    val blocked = access == Access.BLOCKED
    var watchEvery by remember { mutableStateOf(rule?.watchEverySeconds?.takeIf { it > 0 } ?: DEFAULT_WATCH_SECONDS) }
    var limit by remember { mutableStateOf(rule?.dailyLimitMinutes) }
    var windows by remember {
        mutableStateOf<List<Pair<Int, Int>>>(
            rule?.schedule?.map { it.startMinuteOfDay to it.endMinuteOfDay } ?: emptyList(),
        )
    }
    var scheduleBlocks by remember { mutableStateOf(rule?.scheduleBlocks == true) }
    var editing by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    var customLimit by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        // "YouTube on Emma's phone": rules are per child, so the header says whose.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            AppIcon(base64 = app.icon, label = app.label, size = 44.dp, modifier = Modifier.padding(end = Spacing.md))
            Column {
                Text(app.label.ifBlank { app.packageName }, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "on $childPhone",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.colors.accent,
                )
                Text(
                    if (minutesToday <= 0) "Not used today" else "Used ${formatDuration(minutesToday)} today",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                )
            }
        }

        if (hoursAsk != null) {
            HoursAskBanner(
                hours = windows.joinToString(", ") { "${formatMinutes(it.first)} – ${formatMinutes(it.second)}" },
                blocks = scheduleBlocks,
                onRemove = { onLiftHours(hoursAsk) },
                onKeep = { onKeepHours(hoursAsk) },
            )
        }

        val accessOptions = listOf(
            Triple(Access.ALLOWED, "Allowed", "Can be used, within any daily limit or times below."),
            // Matches WatchCapturer: one screenshot at a random moment in each chosen
            // interval, only while the app is on screen; the child sees a notice.
            Triple(
                Access.WATCHED,
                "Supervised",
                "Allowed, and you get screenshots while it's in use, at random moments. Your child sees a notice when it opens.",
            ),
            Triple(Access.BLOCKED, "Blocked", "Can't be opened at all."),
        )
        CupertinoCard(modifier = Modifier.tourTarget("rule.block").selectableGroup()) {
            Column {
                accessOptions.forEachIndexed { index, (option, title, subtitle) ->
                    CupertinoListRow(
                        title = title,
                        subtitle = subtitle,
                        showDivider = index < accessOptions.lastIndex,
                        // Read out as a radio choice with its selected state.
                        modifier = Modifier.semantics {
                            selected = option == access
                            role = Role.RadioButton
                        },
                        onClick = { access = option },
                        trailing = {
                            if (option == access) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = AppTheme.colors.accent)
                            }
                        },
                    )
                }
            }
        }

        if (access == Access.WATCHED) {
            Text("Screenshots", style = MaterialTheme.typography.titleMedium)
            Text(
                "Taken only while the app is on screen: one at a random moment in each period you pick.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                WATCH_OPTIONS.forEach { (seconds, label) ->
                    FilterChip(
                        selected = watchEvery == seconds,
                        onClick = { watchEvery = seconds },
                        label = { Text(label) },
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
            if (rule?.watched == true) {
                CupertinoCard {
                    CupertinoListRow(
                        title = "View screenshots",
                        leadingIcon = Icons.Filled.Visibility,
                        showDivider = false,
                        onClick = onViewShots,
                    )
                }
            }
        }

        if (!blocked) {
            Text("Daily limit", style = MaterialTheme.typography.titleMedium)
            // One scrolling row (no lone chip wrapping onto a second line), plus Custom.
            val isCustom = limit != null && limit !in LIMIT_OPTIONS
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).tourTarget("rule.limit"),
            ) {
                LIMIT_OPTIONS.forEach { option ->
                    FilterChip(
                        selected = limit == option,
                        onClick = { limit = option },
                        label = { Text(limitLabel(option)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                FilterChip(
                    selected = isCustom,
                    onClick = { customLimit = true },
                    label = { Text(if (isCustom) limitLabel(limit) else "Custom…") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }

            Text("Times", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.selectableGroup()) {
                FilterChip(
                    selected = !scheduleBlocks,
                    onClick = { scheduleBlocks = false },
                    label = { Text("Only allow during") },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                )
                FilterChip(
                    selected = scheduleBlocks,
                    onClick = { scheduleBlocks = true },
                    label = { Text("Block during") },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                )
            }
            Text(
                if (scheduleBlocks) {
                    "Off during these times, usable the rest of the day. Times can cross midnight."
                } else {
                    "Usable only during these times. Leave empty to allow all day. Times can cross midnight."
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            CupertinoCard(modifier = Modifier.tourTarget("rule.hours")) {
                Column {
                    windows.forEachIndexed { i, window ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        ) {
                            TextButton(
                                onClick = { editing = i to true },
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .semantics { contentDescription = "From ${formatMinutes(window.first)}. Change" },
                            ) {
                                Text(formatMinutes(window.first), color = AppTheme.colors.accent, style = MaterialTheme.typography.bodyLarge)
                            }
                            Text("–", color = AppTheme.colors.secondaryLabel)
                            TextButton(
                                onClick = { editing = i to false },
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Until ${formatMinutes(window.second)}. Change" },
                            ) {
                                Text(formatMinutes(window.second), color = AppTheme.colors.accent, style = MaterialTheme.typography.bodyLarge)
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = { windows = windows.filterIndexed { idx, _ -> idx != i } }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove ${formatMinutes(window.first)} to ${formatMinutes(window.second)}",
                                    tint = AppTheme.colors.secondaryLabel,
                                )
                            }
                        }
                    }
                    CupertinoListRow(
                        title = "Add times",
                        leadingIcon = Icons.Filled.Add,
                        showDivider = false,
                        onClick = { windows = windows + (8 * 60 to 11 * 60) },
                    )
                }
            }
        }

        CupertinoPrimaryButton(
            text = "Save",
            onClick = {
                // Keep the limit + allowed-hours even when "Block completely" is on,
                // so toggling the block off later restores them (enforcement ignores
                // them while blocked — RuleEvaluator short-circuits on `blocked`).
                val schedule = windows.filter { it.first != it.second }
                    .map { TimeWindow(it.first, it.second, setOf(1, 2, 3, 4, 5, 6, 7)) }
                onSave(limit, blocked, schedule, if (access == Access.WATCHED) watchEvery else 0, scheduleBlocks)
            },
            modifier = Modifier.tourTarget("rule.save"),
        )
        if (rule != null) {
            CupertinoTextButton(text = "Remove rule", onClick = { confirmRemove = true }, destructive = true)
        }
    }

    if (customLimit) {
        CustomLimitDialog(
            initialMinutes = limit ?: 45,
            onDismiss = { customLimit = false },
            onConfirm = { limit = it; customLimit = false },
        )
    }

    if (confirmRemove) {
        ConfirmDialog(
            title = "Remove rule?",
            message = "This clears the limit and schedule for ${app.label.ifBlank { "this app" }}.",
            confirmText = "Remove",
            onConfirm = { confirmRemove = false; onRemove() },
            onDismiss = { confirmRemove = false },
        )
    }

    val editingWindow = editing
    if (editingWindow != null) {
        val (index, isStart) = editingWindow
        val initial = if (isStart) windows[index].first else windows[index].second
        TimePickerSheet(initialMinutes = initial, onDismiss = { editing = null }) { picked ->
            windows = windows.mapIndexed { idx, w ->
                if (idx != index) w
                else if (isStart) picked to w.second
                else w.first to picked
            }
            editing = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerSheet(initialMinutes: Int, onDismiss: () -> Unit, onConfirm: (minutes: Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMinutes / 60, initialMinute = initialMinutes % 60, is24Hour = false)
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = "Pick a time",
        confirmText = "OK",
        onConfirm = { onConfirm(state.hour * 60 + state.minute) },
        dismissText = "Cancel",
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            TimePicker(state = state)
        }
    }
}

private fun formatMinutes(min: Int): String {
    val h = min / 60
    val m = min % 60
    val ampm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "%d:%02d %s".format(h12, m, ampm)
}

private fun limitLabel(minutes: Int?): String = if (minutes == null) "No limit" else formatDuration(minutes)

/** The row's usage figure: "4m of 15m" against a daily limit, else "4m"; "Not used" when idle. */
private fun usageLabel(minutes: Int, limit: Int?): String = when {
    limit != null -> "${formatDuration(minutes.coerceAtLeast(0))} of ${formatDuration(limit)}"
    minutes <= 0 -> "Not used"
    else -> formatDuration(minutes)
}

/** A daily limit that isn't one of the preset chips, in 5-minute steps. */
@Composable
private fun CustomLimitDialog(initialMinutes: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var minutes by remember { mutableStateOf(initialMinutes.coerceIn(5, 600).toFloat()) }
    com.shahaabapps.core.ui.components.AppDialog(
        onDismiss = onDismiss,
        title = "Daily limit",
        confirmText = "Set",
        onConfirm = { onConfirm(minutes.toInt()) },
        dismissText = "Cancel",
    ) {
        Text(
            "${formatDuration(minutes.toInt())} a day",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Slider(
            value = minutes,
            onValueChange = { minutes = (it / 5f).roundToInt() * 5f },
            valueRange = 5f..600f,
            modifier = Modifier.semantics { stateDescription = "${formatDuration(minutes.toInt())} a day" },
        )
    }
}

private val dateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
private fun dateLabel(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter)

/** "Your child asked to remove these hours": Remove (approves) or Keep (declines). */
@Composable
private fun HoursAskBanner(hours: String, blocks: Boolean, onRemove: () -> Unit, onKeep: () -> Unit) {
    CupertinoCard {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = AppTheme.colors.accent)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    "Your child asked to remove the set hours",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                (if (blocks) "Blocked $hours. " else "Allowed only $hours. ") +
                    "Removing them lets the app work at any time; its daily limit stays.",
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                CupertinoPrimaryButton(text = "Remove times", onClick = onRemove, modifier = Modifier.weight(1f))
                CupertinoTextButton(text = "Not now", onClick = onKeep)
            }
        }
    }
}
