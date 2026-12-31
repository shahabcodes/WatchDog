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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.InstallGuard
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourScroller
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.GreyNote
import com.shahaabapps.watchdog.feature.focus.HueBlue
import com.shahaabapps.watchdog.feature.focus.HueGreen
import com.shahaabapps.watchdog.feature.focus.HueYellow
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.OpenRow
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.ShowHowPill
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
    InstallGuardContent(
        guard = loaded ?: InstallGuard(),
        loaded = loaded != null,
        startGuide = startGuide,
        apps = apps,
        onBack = onBack,
        onEnabled = viewModel::setEnabled,
        onAllowlist = viewModel::setAllowlistMode,
        onToggle = viewModel::togglePackage,
        onAdd = viewModel::addPackage,
    )
}

/** What stands under "Add by package name": two notes and "Show me how". */
private const val NOTES_AFTER_ADD = 3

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
    /** A package typed by name. */
    onAdd: (String) -> Unit = { onToggle(it, true) },
    /** Said under the lead when the page is for every child at once: who it is for, and when their lists differ. */
    note: String? = null,
) {
    var query by remember { mutableStateOf("") }
    // The picked apps come first, as the design lists them.
    val sort = AppSort.SELECTED_FIRST
    var addingByName by remember { mutableStateOf(false) }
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
            "installs.addByName" -> listState.scrollToItem((last - NOTES_AFTER_ADD).coerceAtLeast(0))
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
        GuardianHeader(title = str(R.string.p_apps_from_downloaded_files), onBack = onBack)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.xl),
        ) {
            item(key = "lead") {
                Text(
                    str(R.string.px_apps_from_anywhere_but_the_play_store),
                    style = OkType.body.copy(fontSize = 17.sp, lineHeight = 24.sp),
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }
            if (note != null) {
                item(key = "who") {
                    Text(
                        note,
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.sm),
                    )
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
                            subtitle = str(R.string.qr_a_closed_app_from_outside_the_play_store),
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
                                subtitle = if (guard.allowlist) str(R.string.qr_any_other_app_from_outside_the_play_store)
                                else str(R.string.qr_off_only_the_picked_apps_stay_closed),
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
                    SearchField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.lg)
                            .padding(top = Spacing.sm, bottom = Spacing.md)
                            .tourTarget("installs.search"),
                    )
                }

                if (visibleApps.isEmpty()) {
                    item(key = "empty") {
                        RowCard(top = true, horizontal = true) {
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
                        // One card down to "Add by package name", which rounds its end.
                        val first = app === visibleApps.first()
                        RowCard(top = first, horizontal = true, modifier = Modifier.animateItem()) {
                            if (!first) RuleDivider()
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

                // Packages added by name that are not on the phone: listed with the apps, so they can be taken off again.
                items(typedPackages, key = { "typed_$it" }) { pkg ->
                    RowCard(horizontal = true) {
                        RuleDivider()
                        AppToggleRow(
                            icon = null,
                            label = pkg,
                            sub = null,
                            checked = true,
                            onCheckedChange = { onToggle(pkg, it) },
                        )
                    }
                }

                item(key = "addByName") {
                    RowCard(bottom = true, horizontal = true) {
                        RuleDivider()
                        OpenRow(
                            icon = OkIcons.Edit,
                            hue = HueBlue,
                            title = str(R.string.py_rules_add_by_package_name),
                            subtitle = str(R.string.py_rules_for_an_app_not_on_the_phone_yet),
                            onClick = { addingByName = true },
                            modifier = Modifier.tourTarget("installs.addByName"),
                        )
                    }
                }

                // Said only while the guard is on: with it off nothing watches for such installs.
                item(key = "computer") {
                    GreyNote(
                        icon = OkIcons.Usb,
                        hue = HueYellow,
                        words = str(R.string.qr_installs_from_a_computer_cant_be_stopped),
                        modifier = Modifier.padding(horizontal = Spacing.lg).padding(top = Spacing.md),
                    )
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
                            append(str(R.string.qr_your_child_can_ask_you_to_allow_one))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier
                            .padding(horizontal = Spacing.lg + Spacing.md, vertical = Spacing.sm)
                            .tourTarget("installs.note"),
                    )
                }
            }
            // The live guide for this page, under everything else, as the design places "Show me how".
            if (loaded) {
                item(key = "guide") {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
                        ShowHowPill(onClick = runGuide)
                    }
                }
            }
        }
    }
    if (addingByName) {
        AddByNameSheet(onAdd = { onAdd(it); addingByName = false }, onDismiss = { addingByName = false })
    }
}

/** "Add by package name": the name of an app that is not on the phone yet, typed, and Add. */
@Composable
private fun AddByNameSheet(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    OkSheet(title = str(R.string.py_rules_add_by_package_name), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    str(R.string.py_rules_package_name),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                CupertinoTextField(value = name, onValueChange = { name = it.trim() }, placeholder = "com.example.app")
            }
            CupertinoPrimaryButton(
                text = str(R.string.py_rules_add),
                onClick = { onAdd(name.trim()) },
                enabled = name.isNotBlank(),
                big = false,
            )
        }
    }
}
