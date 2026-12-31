package com.shahaabapps.watchdog.feature.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.FocusKind
import com.shahaabapps.watchdog.feature.focus.FocusWindowPage
import com.shahaabapps.watchdog.feature.focus.HomeZoneSheet
import com.shahaabapps.watchdog.feature.focus.HueBlue
import com.shahaabapps.watchdog.feature.focus.HueCoral
import com.shahaabapps.watchdog.feature.focus.HueGreen
import com.shahaabapps.watchdog.feature.focus.HueViolet
import com.shahaabapps.watchdog.feature.focus.HueYellow
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.LongWindowDialog
import com.shahaabapps.watchdog.feature.focus.OpenRow
import com.shahaabapps.watchdog.feature.focus.PickRow
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.RuleRow
import com.shahaabapps.watchdog.feature.focus.RulesFocusRows
import com.shahaabapps.watchdog.feature.focus.WindowLine
import com.shahaabapps.watchdog.feature.focus.WindowSource
import com.shahaabapps.watchdog.feature.focus.windowOf
import com.shahaabapps.watchdog.feature.focus.zoneCity
import com.shahaabapps.watchdog.feature.installguard.InstallGuardContent
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.ui.shell.HideMenu
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset
import com.shahaabapps.watchdog.ui.shell.pageWash

/*
 * Rules for every child at once: "Both" with two children, "Everyone" from
 * three. A row shows a value only when every child has it, and says "Not the
 * same for both" when they differ; a switch is on only when it is on for each
 * child. A change is saved for every child, one after the other, and a child
 * whose change was not saved is named.
 */

private const val ALL_BEDTIME = "bedtime"
private const val ALL_SCHOOL = "school"
private const val ALL_ALERTS = "alerts"
private const val ALL_INSTALLS = "installs"

/** A sheet opened from Rules for every child. */
private enum class AllSheet { Pin, NewApps, Popups, Zone }

/** A switch about to be turned for every child that would close most of the day for [names]: asked about first. */
private class LongAsk(val kind: FocusKind, val on: Boolean, val names: List<String>, val window: FocusWindow)

/** The child whose Rules page this is: their places are the ones the Places row opens. */
internal class AllLead(val id: String, val name: String, val placesCount: Int?)

/** Rules for every child at once, drawn in place of one child's Rules. [onPick] goes back to one child's. */
@Composable
internal fun RulesAllPage(
    children: List<ChildChoice>,
    lead: AllLead,
    onPick: (String) -> Unit,
    openPlaces: () -> Unit,
    vm: RulesAllViewModel = hiltViewModel(),
) {
    LaunchedEffect(children) { vm.watch(children) }
    val read by vm.children.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val outcome by vm.outcome.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf<AllSheet?>(null) }
    // Switching one of the two OFF takes protection away, so it is asked about first, once, naming every child:
    // true for the PIN, false for the lock.
    var askOff by remember { mutableStateOf<Boolean?>(null) }
    var askLong by remember { mutableStateOf<LongAsk?>(null) }
    // Bedtime or School switched off for every child: asked about first, as on one child's Rules.
    var askWindowOff by remember { mutableStateOf<FocusKind?>(null) }
    val count = children.size
    val who = allChildrenWords(count)

    outcome?.let { NotSavedSheet(it, onDismiss = vm::clearOutcome) }
    askOff?.let { pin ->
        val phones = joinNames(children.map { phoneOf(it.name) })
        ConfirmDialog(
            title = str(if (pin) R.string.py_rules_let_anyone_remove_it_from_x else R.string.py_rules_unlock_the_settings_on_x, phones),
            message = str(
                if (pin) R.string.py_rules_removing_it_will_not_need_your_pin else R.string.py_rules_the_pages_that_switch_it_off_will_open,
            ),
            confirmText = str(R.string.py_rules_turn_it_off),
            cancelText = str(R.string.py_rules_keep_it_on),
            // Saved only here, and only the one switch that was asked about, for each child.
            onConfirm = { askOff = null; if (pin) vm.setNeedsPin(false) else vm.setLock(false) },
            onDismiss = { askOff = null },
        )
    }
    askWindowOff?.let { kind ->
        ConfirmDialog(
            title = str(R.string.pr5_turn_x_off, str(if (kind == FocusKind.Bedtime) R.string.p_bedtime else R.string.p_school)),
            message = str(R.string.pr5_apps_stay_open_for_x, joinNames(children.map { it.name })),
            confirmText = str(R.string.py_rules_turn_it_off),
            cancelText = str(R.string.py_rules_keep_it_on),
            // Saved only here.
            onConfirm = { askWindowOff = null; vm.switchWindow(kind, false) },
            onDismiss = { askWindowOff = null },
        )
    }
    askLong?.let { ask ->
        LongWindowDialog(
            name = str(if (ask.kind == FocusKind.Bedtime) R.string.p_bedtime else R.string.p_school),
            window = ask.window,
            childName = joinNames(ask.names),
            onConfirm = { askLong = null; vm.switchWindow(ask.kind, ask.on) },
            onDismiss = { askLong = null },
        )
    }
    val kids = read
    val scroll = rememberScrollState()
    RulesPages(page) { at ->
        when (at) {
            ALL_BEDTIME -> AllWindowPage(FocusKind.Bedtime, kids, lead, apps, who, vm) { page = null }
            ALL_SCHOOL -> AllWindowPage(FocusKind.School, kids, lead, apps, who, vm) { page = null }
            ALL_ALERTS -> {
                val shown = kids?.let { all -> alertsOfAll(all.map { it.alerts }) }
                ProtectionAlertsPage(
                    initial = kids?.firstOrNull()?.protection,
                    initialAlerts = shown,
                    childName = who,
                    onClose = { page = null },
                    // Only the switch that was turned is sent, to each child; their other alerts stay as they are.
                    onSave = { _, _, _, _, _, _, edited -> if (shown != null) vm.setAlerts(shown, edited) },
                    note = kids?.takeIf { all -> !sameForAll(all.map { it.alerts }) }?.let { onOnlyWhenOnForAll(count) },
                )
            }
            ALL_INSTALLS -> {
                // A full page: no Menu button floats over it, and Back returns to Rules.
                HideMenu()
                BackHandler { page = null }
                val guards = kids.orEmpty().map { it.guard }
                InstallGuardContent(
                    guard = guardOfAll(guards),
                    apps = apps,
                    loaded = kids != null,
                    onBack = { page = null },
                    onEnabled = { on -> vm.setGuard { it.copy(enabled = on) } },
                    onAllowlist = { on -> vm.setGuard { it.copy(allowlist = on) } },
                    onToggle = { pkg, on -> vm.setGuard(note = { null }) { guardToggled(it, pkg, on) } },
                    onAdd = { pkg -> vm.setGuard(note = { str(R.string.qr_added_to_the_list) }) { guardToggled(it, pkg, true) } },
                    note = if (kids == null || sameForAll(guards)) str(R.string.px_for_x, who) else onOnlyWhenOnForAll(count),
                )
            }
            else -> Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colors.groupedBackground)
                    .pageWash(AppTheme.colors.wash)
                    .statusBarsPadding()
                    .verticalScroll(scroll)
                    .padding(top = 14.dp, bottom = Spacing.lg + LocalBottomBarInset.current),
            ) {
                Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    RulesTop(childName = "", children = children, selectedChildId = lead.id, all = true, onAll = {}, onSelect = onPick)
                    // Still being read: grey blocks stand where the cards will be, so nothing is shown as off, or as the
                    // same for every child, before it is known.
                    if (kids == null) {
                        RulesLoading()
                    } else {
                        AllFocusCard(
                            kids = kids,
                            onOpen = { kind -> page = if (kind == FocusKind.Bedtime) ALL_BEDTIME else ALL_SCHOOL },
                            onSwitch = { kind, on ->
                                // A window that would close the phone most of the day is asked about first, as on one child's Rules.
                                val long = longAfterSwitch(kids, kind, on)
                                when {
                                    !on -> askWindowOff = kind
                                    long.isEmpty() -> vm.switchWindow(kind, on)
                                    else -> askLong = LongAsk(kind, on, long.map { it.first }, long.first().second)
                                }
                            },
                        )
                        Column {
                            RulesHeading(str(R.string.px_keep_the_app_on_their_phone))
                            AllKeepCard(
                                kids = kids,
                                onPin = { on ->
                                    when {
                                        !on -> askOff = true
                                        // Needing a PIN while a child has none: the PIN is typed first, and its Save switches this on.
                                        pinNeededFirst(kids.map { it.protection }) -> sheet = AllSheet.Pin
                                        else -> vm.setNeedsPin(true)
                                    }
                                },
                                onLock = { on -> if (on) vm.setLock(true) else askOff = false },
                                onChangePin = { sheet = AllSheet.Pin },
                            )
                        }
                        Column {
                            RulesHeading(str(R.string.px_apps_and_alerts))
                            AllAppsCard(kids, lead, onSheet = { sheet = it }, onPage = { page = it }, openPlaces = openPlaces)
                        }
                    }
                }
            }
        }
    }
    val open = sheet
    if (open != null && kids != null) AllSheets(open, kids, who, vm) { sheet = null }
}

/** "A switch is on here only when it is on for both." */
private fun onOnlyWhenOnForAll(children: Int): String =
    str(if (children == BOTH) R.string.pr_on_here_only_when_on_for_both else R.string.pr_on_here_only_when_on_for_all)

/** What did not reach every child, by name. It stays until it is closed. */
@Composable
private fun NotSavedSheet(outcome: AllOutcome, onDismiss: () -> Unit) {
    val title = if (outcome.saved.isEmpty()) R.string.pr_not_saved else R.string.pr_not_saved_for_everyone
    OkSheet(title = str(title), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(outcomeWords(outcome), style = OkType.body, color = AppTheme.colors.secondaryLabel)
            CupertinoPrimaryButton(text = str(R.string.pr_ok), onClick = onDismiss, big = false)
        }
    }
}

/** Bedtime or School for every child: the page of one window, saved to each child. */
@Composable
private fun AllWindowPage(
    kind: FocusKind,
    kids: List<AllChild>?,
    lead: AllLead,
    apps: List<InstalledApp>,
    who: String,
    vm: RulesAllViewModel,
    onDismiss: () -> Unit,
) {
    // The page starts from one child's times: the child whose Rules page this is.
    val first = kids?.firstOrNull { it.id == lead.id } ?: kids?.firstOrNull()
    val shown = first?.focus
    val bedtime = kind == FocusKind.Bedtime
    val summary = kids?.let { all -> windowSummary(all.map { it.name to it.focus?.let { focus -> windowOf(focus, kind) } }, bedtime) }
    val differs = summary != null && summary !is WindowSummary.Same
    val saveSets = if (kids?.size == BOTH) R.string.pr5_these_are_x_s_change_sets_both else R.string.pr5_these_are_x_s_change_sets_all
    // The page sends every touch: each save is the step from the window it sent last (at first, the one shown),
    // so an app opened and closed again on the page is closed again for every child.
    var sent by remember { mutableStateOf<FocusWindow?>(null) }
    FocusWindowPage(
        kind = kind,
        source = WindowSource(
            focus = shown,
            // One child's times that can't be opened here: nothing is edited or saved for anyone.
            sealed = kids != null && kids.any { it.focus == null },
            apps = apps,
            who = who,
            note = if (differs && first != null) str(saveSets, first.name) else null,
            // Every child's times are sent by the page's own model, which says so itself when one did not save.
            save = { edited, note ->
                if (shown != null) {
                    val after = windowOf(edited, kind)
                    vm.saveWindow(kind, sent ?: windowOf(shown, kind), after, note)
                    sent = after
                }
            },
            // Undo: the model writes each child's own earlier window back; the page only goes back to what it showed.
            putBack = { earlier -> sent = windowOf(earlier, kind) },
        ),
        onDismiss = onDismiss,
    )
}

/** The day at a glance when it is the same for every child, then Bedtime and School with what is the same and what is not. */
@Composable
private fun AllFocusCard(kids: List<AllChild>, onOpen: (FocusKind) -> Unit, onSwitch: (FocusKind, Boolean) -> Unit) {
    val bedtimes = kids.map { it.focus?.bedtime }
    val schools = kids.map { it.focus?.school }
    val bedtime = windowSummary(kids.map { it.name }.zip(bedtimes), bedtime = true)
    val school = windowSummary(kids.map { it.name }.zip(schools), bedtime = false)
    val strip = stripOfAll(bedtime, school)
    RulesFocusRows(
        strip = strip,
        bedtime = allLine(bedtime, bedtimes, kids.size),
        school = allLine(school, schools, kids.size),
        onOpenBedtime = { onOpen(FocusKind.Bedtime) },
        onOpenSchool = { onOpen(FocusKind.School) },
        onSwitch = onSwitch,
        showStrip = strip != null,
    )
}

/** One row of the card: its line, its switch, and whether it opens its page (not while a child's times can't be opened). */
private fun allLine(summary: WindowSummary, windows: List<FocusWindow?>, children: Int): WindowLine =
    WindowLine(words = windowWords(summary, children), on = windowSwitch(summary, windows), open = summary !is WindowSummary.Unread)

/** "Keep the app on their phone" for every child: the two switches save at once, to each child. */
@Composable
private fun AllKeepCard(kids: List<AllChild>, onPin: (Boolean) -> Unit, onLock: (Boolean) -> Unit, onChangePin: () -> Unit) {
    val pins = kids.map { it.protection.uninstallBlocked }
    val locks = kids.map { it.protection.lockSettings }
    val pinName = str(R.string.px_needs_a_pin_to_remove)
    val lockName = str(R.string.px_lock_the_phone_settings)
    ListCard {
        RuleRow(
            icon = OkIcons.Key,
            hue = HueYellow,
            title = pinName,
            subtitle = sharedOrNull(pins)?.let { pinWords(it) } ?: notTheSame(kids.size),
            iconOff = !allOn(pins),
        ) { NamedSwitch(pinName, allOn(pins), onPin) }
        RuleDivider()
        RuleRow(
            icon = OkIcons.Lock,
            hue = HueBlue,
            title = lockName,
            subtitle = sharedOrNull(locks)?.let { lockWords(it) } ?: notTheSame(kids.size),
            iconOff = !allOn(locks),
        ) { NamedSwitch(lockName, allOn(locks), onLock) }
        if (allOn(pins) && !pinNeededFirst(kids.map { it.protection })) {
            RuleDivider()
            OpenRow(
                icon = OkIcons.Refresh,
                hue = HueBlue,
                title = str(R.string.px_change_the_pin),
                subtitle = str(R.string.px_x_to_x_digits, PIN_MIN_LEN, PIN_MAX_LEN),
                onClick = onChangePin,
            )
        }
    }
}

/** A row's switch, named [name] for TalkBack. */
@Composable
private fun NamedSwitch(name: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    CupertinoSwitch(checked = checked, onCheckedChange = onChange, modifier = Modifier.semantics { contentDescription = name })
}

/** "Apps and alerts" for every child: each row with what all of them have, or that it is not the same. */
@Composable
private fun AllAppsCard(
    kids: List<AllChild>,
    lead: AllLead,
    onSheet: (AllSheet) -> Unit,
    onPage: (String) -> Unit,
    openPlaces: () -> Unit,
) {
    val differs = notTheSame(kids.size)
    val homes = kids.map { it.zones.home }
    val whose = lead.name.ifBlank { kids.firstOrNull { it.id == lead.id }?.name.orEmpty() }
    ListCard {
        OpenRow(
            icon = OkIcons.Plus,
            hue = HueBlue,
            title = str(R.string.p_new_apps),
            subtitle = sharedOrNull(kids.map { newAppsName(it.protection) }) ?: differs,
            onClick = { onSheet(AllSheet.NewApps) },
        )
        RuleDivider()
        OpenRow(
            icon = OkIcons.Box,
            hue = HueYellow,
            title = str(R.string.px_downloaded_files),
            subtitle = sharedOrNull(kids.map { installsWords(it.guard) }) ?: differs,
            onClick = { onPage(ALL_INSTALLS) },
        )
        RuleDivider()
        OpenRow(
            icon = OkIcons.Popup,
            hue = HueViolet,
            title = str(R.string.px_pop_ups_split_screen),
            subtitle = sharedOrNull(kids.map { it.protection.multiWindowBlock })?.let { popupsName(it) } ?: differs,
            onClick = { onSheet(AllSheet.Popups) },
        )
        RuleDivider()
        OpenRow(
            icon = OkIcons.Siren,
            hue = HueCoral,
            title = str(R.string.find_tell_me_when),
            subtitle = sharedOrNull(kids.map { alertsOn(it.alerts) })
                ?.let { str(R.string.px_x_of_x_alerts_on, it, ALERT_COUNT) }
                ?: differs,
            onClick = { onPage(ALL_ALERTS) },
        )
        RuleDivider()
        // Places belong to one child: the row says whose it counts and opens.
        OpenRow(
            icon = OkIcons.Pin,
            hue = HueCoral,
            title = str(R.string.p_places),
            subtitle = when (val saved = lead.placesCount) {
                null -> str(R.string.p_checking)
                1 -> str(R.string.pr_x_colon_x, whose, str(R.string.pa_t_1_saved))
                else -> str(R.string.pr_x_colon_x, whose, str(R.string.pa_x_saved, saved))
            },
            onClick = openPlaces,
        )
        RuleDivider()
        OpenRow(
            icon = OkIcons.Zone,
            hue = HueGreen,
            title = str(R.string.p_time_zone),
            subtitle = when {
                !sameForAll(homes) -> differs
                homes.first().isBlank() -> str(R.string.p_not_set_yet_tap_to_choose)
                else -> zoneCity(homes.first())
            },
            onClick = { onSheet(AllSheet.Zone) },
        )
    }
}

/** The sheets of Rules for every child. A choice is saved to each child and the sheet closes. */
@Composable
private fun AllSheets(sheet: AllSheet, kids: List<AllChild>, who: String, vm: RulesAllViewModel, onClose: () -> Unit) {
    val forWhom = str(R.string.px_for_x, who)
    when (sheet) {
        AllSheet.Pin -> ProtectionEditorSheet(
            initial = kids.first().protection,
            initialAlerts = kids.first().alerts,
            onClose = onClose,
            onOpenInstallGuard = {},
            // Only the PIN is taken from the sheet: it is set for each child, and removing the app needs it on each phone.
            onSave = { _, _, _, _, _, newPin, _ ->
                vm.setNeedsPin(true, newPin)
                onClose()
            },
            part = ProtectionPart.Pin,
            whose = str(R.string.pr_for_x_the_same_pin_on_each_phone, who),
        )
        AllSheet.NewApps -> OkSheet(title = str(R.string.px_when_a_new_app_is_installed), onDismiss = onClose) {
            val inUse = sharedOrNull(kids.map { newAppsName(it.protection) })
            val pick: (Boolean, Boolean) -> Unit = { block, closed ->
                vm.setNewApps(block, closed)
                onClose()
            }
            SheetFor(forWhom, inUse == null, kids.size)
            AllPick(R.string.px_wait_for_you, R.string.px_closed_until_you_decide, inUse) { pick(true, true) }
            AllPick(R.string.px_open_with_screenshots, R.string.px_they_work_and_you_get_one_a_minute, inUse) { pick(true, false) }
            AllPick(R.string.px_open_right_away, R.string.p_they_work_straight_away_with_no, inUse) { pick(false, false) }
        }
        AllSheet.Popups -> OkSheet(title = str(R.string.px_pop_ups_and_split_screen), onDismiss = onClose) {
            val inUse = sharedOrNull(kids.map { it.protection.multiWindowBlock })
            SheetFor(forWhom, inUse == null, kids.size)
            listOf(
                MultiWindowBlock.ALWAYS to R.string.px_no_small_windows_at_all,
                MultiWindowBlock.FOCUS to R.string.px_fine_the_rest_of_the_day,
                MultiWindowBlock.OFF to R.string.px_a_small_window_can_cover_a_closed_app,
            ).forEach { (option, words) ->
                PickRow(title = popupsName(option), subtitle = str(words), selected = option == inUse, onClick = {
                    vm.setPopups(option)
                    onClose()
                })
            }
        }
        AllSheet.Zone -> HomeZoneSheet(
            zones = zonesOfAll(kids.map { it.zones }),
            onPick = {
                vm.setZone(it)
                onClose()
            },
            onDismiss = onClose,
        )
    }
}

/** Who a sheet's choice is for and, when the children's choices differ, that no row is picked out because of it. */
@Composable
private fun SheetFor(forWhom: String, differs: Boolean, children: Int) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(forWhom, style = OkType.body, color = AppTheme.colors.secondaryLabel)
        if (differs) Text(notTheSame(children), style = OkType.body, color = AppTheme.colors.secondaryLabel)
    }
}

/** One choice of the new-apps sheet: picked out when every child has it. */
@Composable
private fun AllPick(title: Int, words: Int, inUse: String?, onClick: () -> Unit) {
    PickRow(title = str(title), subtitle = str(words), selected = str(title) == inUse, onClick = onClick)
}
