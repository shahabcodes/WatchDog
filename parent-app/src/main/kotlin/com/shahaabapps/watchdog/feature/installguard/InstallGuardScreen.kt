package com.shahaabapps.watchdog.feature.installguard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import kotlinx.coroutines.delay

@Composable
fun InstallGuardScreen(
    onBack: () -> Unit,
    startGuide: Boolean = false,
    viewModel: InstallGuardViewModel = hiltViewModel(),
) {
    val loaded by viewModel.loadedGuard.collectAsStateWithLifecycle()
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val childName by viewModel.childName.collectAsStateWithLifecycle()
    InstallGuardContent(
        childName = childName,
        guard = loaded ?: InstallGuard(),
        loaded = loaded != null,
        startGuide = startGuide,
        apps = apps,
        onBack = onBack,
        onEnabled = viewModel::setEnabled,
        onAllowlist = viewModel::setAllowlistMode,
        onToggle = viewModel::togglePackage,
    )
}

/** The App installs screen itself, without data loading (a debug preview runs it too). */
@Composable
fun InstallGuardContent(
    guard: InstallGuard,
    apps: List<InstalledApp>,
    loaded: Boolean = true,
    startGuide: Boolean = false,
    onBack: () -> Unit,
    onEnabled: (Boolean) -> Unit,
    onAllowlist: (Boolean) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    /** Whose phone this is ("Leo"), or null before it's known. */
    childName: String? = null,
) {
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(AppSort.SELECTED_FIRST) }
    var newPackage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    TourScroller(listState)

    // The live guide: from the ? button, or straight away when opened from
    // What's new ([startGuide]) once the policy has loaded.
    val tour = LocalTour.current
    val currentGuard by rememberUpdatedState(guard)
    val runGuide: () -> Unit = {
        if (tour != null && !tour.active) tour.start(InstallGuide.stepsFor(currentGuard.enabled))
    }
    var guideStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startGuide, loaded) {
        if (startGuide && loaded && !guideStarted) {
            guideStarted = true
            delay(300) // the screen's slide-in
            runGuide()
        }
    }
    // The last two controls sit below the whole app list: jump there (and back
    // up) so each step shows at once instead of the tour paging through.
    val tourTarget = tour?.takeIf { it.active }?.current?.target
    LaunchedEffect(tourTarget) {
        val last = listState.layoutInfo.totalItemsCount - 1
        when (tourTarget) {
            "installs.addByName" -> listState.scrollToItem((last - 1).coerceAtLeast(0))
            "installs.note" -> listState.scrollToItem(last.coerceAtLeast(0))
            "installs.enable", "installs.mode", "installs.search", "installs.app" ->
                if (listState.firstVisibleItemIndex > 3) listState.scrollToItem(0)
        }
    }

    // Live set for the checkmarks (updates instantly on toggle).
    val selectedSet = remember(guard.packages) { guard.packages.toHashSet() }
    // The "selected" grouping is SNAPSHOTTED so toggling a row never re-sorts the
    // list (that reorder was the lag). It's re-captured on sort/query change and
    // when the guard first loads (empty -> populated) so the initial "Selected
    // first" order is correct, but not on individual toggles afterwards.
    val orderSelected = remember(sort, query, guard.packages.isNotEmpty()) {
        if (sort == AppSort.SELECTED_FIRST) guard.packages.toHashSet() else emptySet()
    }
    val visibleApps = remember(apps, query, sort, orderSelected) { visibleInstallApps(apps, query, sort, orderSelected) }
    val typedPackages = remember(guard.packages, apps) { typedOnlyPackages(guard.packages, apps) }

    Column(
        modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground),
    ) {
        GuardianHeader(title = "App installs", onBack = onBack) {
            IconButton(onClick = runGuide) {
                Icon(
                    Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Show me how",
                    tint = AppTheme.colors.accent,
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.xl),
        ) {
            item(key = "enable") {
                CupertinoCard(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm).tourTarget("installs.enable")) {
                    // Plain words and whose phone; the whole row is the switch, so it's the switch's name.
                    SwitchRow(
                        title = guardTitle(childName),
                        subtitle = "Installs and updates that don't come from the Play Store",
                        checked = guard.enabled,
                        onCheckedChange = onEnabled,
                    )
                }
            }

            if (guard.enabled) {
                item(key = "mode") {
                    Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
                        SectionHeader("Mode", modifier = Modifier.padding(start = Spacing.md, bottom = Spacing.xs))
                        CupertinoCard(modifier = Modifier.tourTarget("installs.mode")) {
                            SwitchRow(
                                title = "Allow only the apps I pick",
                                subtitle = if (guard.allowlist) "Every other app from outside the Play Store is blocked"
                                else "Off: instead, block only the apps I pick below",
                                checked = guard.allowlist,
                                onCheckedChange = onAllowlist,
                            )
                        }
                    }
                }

                item(key = "listHeader") {
                    Column(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                        SectionHeader(
                            text = if (guard.allowlist) "Allowed to install" else "Blocked from installing",
                            modifier = Modifier.padding(start = Spacing.md, bottom = Spacing.xs),
                        )
                        SearchField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm).tourTarget("installs.search"),
                        )
                        SortPills(selected = sort, onSelect = { sort = it })
                    }
                }

                if (visibleApps.isEmpty()) {
                    item(key = "empty") {
                        RowCard(top = true, bottom = true, horizontal = true) {
                            CupertinoListRow(
                                title = if (apps.isEmpty()) "No apps reported yet" else "No matches",
                                subtitle = if (apps.isEmpty()) {
                                    "Pick apps once the child's app list has synced."
                                } else {
                                    "Try a different search."
                                },
                                showDivider = false,
                            )
                        }
                    }
                } else {
                    items(visibleApps, key = { it.packageName }) { app ->
                        RowCard(horizontal = true, modifier = Modifier.animateItem()) {
                            Box(
                                if (app === visibleApps.first()) Modifier.tourTarget("installs.app") else Modifier,
                            ) {
                                AppToggleRow(
                                    icon = app.icon,
                                    label = app.label.ifBlank { app.packageName },
                                    sub = app.packageName,
                                    checked = app.packageName in selectedSet,
                                    onCheckedChange = { onToggle(app.packageName, it) },
                                )
                            }
                        }
                    }
                }

                if (typedPackages.isNotEmpty()) {
                    item(key = "typedHeader") {
                        SectionHeader(
                            "Added by package name",
                            modifier = Modifier.padding(start = Spacing.lg + Spacing.md, top = Spacing.md, bottom = Spacing.xs),
                        )
                    }
                    items(typedPackages, key = { "typed_$it" }) { pkg ->
                        RowCard(horizontal = true) {
                            AppToggleRow(
                                icon = null,
                                label = pkg,
                                sub = null,
                                checked = true,
                                onCheckedChange = { onToggle(pkg, it) },
                            )
                        }
                    }
                }

                item(key = "addByName") {
                    Column(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md).tourTarget("installs.addByName")) {
                        OutlinedTextField(
                            value = newPackage,
                            onValueChange = { newPackage = it.trim() },
                            singleLine = true,
                            label = { Text("Add a package name") },
                            placeholder = { Text("com.android.chrome") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = {
                                if (newPackage.isNotBlank()) { onToggle(newPackage.trim(), true); newPackage = "" }
                            },
                            enabled = newPackage.isNotBlank(),
                            modifier = Modifier.align(Alignment.End),
                        ) { Text(if (guard.allowlist) "Allow this package" else "Block this package") }
                    }
                }

                item(key = "note") {
                    Text(
                        buildString {
                            append("Matches by the app's real package name from the downloaded APK, so a renamed copy can't slip through. ")
                            if (guard.allowlist) {
                                append("Only these apps can be installed or updated from outside the Play Store. Other new sideloads are " +
                                    "held back in Downloads, and updates to other apps are closed at Android's install screen, from any " +
                                    "folder. Apps already on the phone (and all system apps) keep working. ")
                            } else {
                                append("These apps can't be installed or updated from outside the Play Store: a copy in Downloads is " +
                                    "held back, an update opened from any folder is closed at Android's install screen, and one already " +
                                    "sideloaded is stopped from opening. ")
                            }
                            append("Your child can ask you to allow one. Installs from a computer (USB/adb) can't be stopped this way; " +
                                "you'll be notified instead. Needs All-files access and Accessibility on the child's phone.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier
                            .padding(horizontal = Spacing.lg + Spacing.md, vertical = Spacing.sm)
                            .tourTarget("installs.note"),
                    )
                }
            }
        }
    }
}
