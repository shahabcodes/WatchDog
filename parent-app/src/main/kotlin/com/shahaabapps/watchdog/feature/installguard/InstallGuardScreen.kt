package com.shahaabapps.watchdog.feature.installguard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.HueGreen
import com.shahaabapps.watchdog.feature.focus.HueYellow
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.SwitchRuleRow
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
        GuardianHeader(title = str(R.string.p_apps_from_downloaded_files), onBack = onBack) {
            IconButton(onClick = runGuide) {
                Icon(
                    Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = str(R.string.p_show_me_how),
                    tint = AppTheme.colors.accent,
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.xl),
        ) {
            item(key = "lead") {
                Column(modifier = Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        str(R.string.px_apps_from_anywhere_but_the_play_store),
                        style = OkType.body.copy(fontSize = 17.sp, lineHeight = 24.sp),
                        color = AppTheme.colors.secondaryLabel,
                    )
                    // Whose phone, as the other pages of Rules say it.
                    childName?.trim()?.ifBlank { null }?.let {
                        Text(str(R.string.px_for_x, it), style = OkType.body, color = AppTheme.colors.secondaryLabel)
                    }
                }
            }
            if (!loaded) {
                // Not read yet: no switch is drawn, so none is shown off before its time.
                item(key = "loading") { LoadingView(label = str(R.string.p_loading_the_settings)) }
            }
            if (loaded) {
                item(key = "enable") {
                    ListCard(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                        // The whole row is the switch, so its words are the switch's name.
                        SwitchRuleRow(
                            icon = OkIcons.Box,
                            hue = HueYellow,
                            title = str(R.string.px_check_them_first),
                            subtitle = str(R.string.p_installs_and_updates_that_dont),
                            checked = guard.enabled,
                            onChange = onEnabled,
                            modifier = Modifier.tourTarget("installs.enable"),
                        )
                        if (guard.enabled) {
                            RuleDivider()
                            SwitchRuleRow(
                                icon = OkIcons.Check,
                                hue = HueGreen,
                                title = str(R.string.px_only_the_ones_i_pick),
                                subtitle = if (guard.allowlist) str(R.string.p_every_other_app_from_outside_the)
                                else str(R.string.p_off_instead_block_only_the_apps_i),
                                checked = guard.allowlist,
                                onChange = onAllowlist,
                                modifier = Modifier.tourTarget("installs.mode"),
                            )
                        }
                    }
                }
            }

            if (loaded && guard.enabled) {
                item(key = "listHeader") {
                    Column(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                        SectionHeader(
                            text = if (guard.allowlist) str(R.string.p_allowed_to_install) else str(R.string.p_blocked_from_installing),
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
                                title = if (apps.isEmpty()) str(R.string.p_no_apps_reported_yet) else str(R.string.p_no_matches),
                                subtitle = if (apps.isEmpty()) {
                                    str(R.string.p_pick_apps_once_the_childs_app_list)
                                } else {
                                    str(R.string.p_try_a_different_search)
                                },
                                showDivider = false,
                            )
                        }
                    }
                } else {
                    items(visibleApps, key = { it.packageName }) { app ->
                        val first = app === visibleApps.first()
                        val last = app === visibleApps.last()
                        RowCard(top = first, bottom = last, horizontal = true, modifier = Modifier.animateItem()) {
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
                            str(R.string.p_added_by_package_name),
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
                            label = { Text(str(R.string.p_add_a_package_name)) },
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
                        ) { Text(if (guard.allowlist) str(R.string.p_allow_this_package) else str(R.string.p_block_this_package)) }
                    }
                }

                item(key = "note") {
                    Text(
                        buildString {
                            append(str(R.string.p_matches_by_the_apps_real_package))
                            if (guard.allowlist) {
                                append(str(R.string.p_only_these_apps_can_be_installed))
                            } else {
                                append(str(R.string.p_these_apps_cant_be_installed_or))
                            }
                            append(str(R.string.p_your_child_can_ask_you_to_allow))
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
