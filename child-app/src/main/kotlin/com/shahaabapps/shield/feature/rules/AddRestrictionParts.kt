package com.shahaabapps.shield.feature.rules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.FocusName
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.model.ProtectionLock
import com.shahaabapps.core.model.TimeWindow
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.R
import com.shahaabapps.shield.SECONDS_PER_MINUTE
import com.shahaabapps.shield.feature.kid.KidAppIcon
import com.shahaabapps.shield.feature.kid.KidCard
import com.shahaabapps.shield.feature.kid.KidHues
import com.shahaabapps.shield.feature.kid.KidIconBox
import com.shahaabapps.shield.feature.kid.KidLabel
import com.shahaabapps.shield.feature.kid.KidNote
import com.shahaabapps.shield.feature.kid.KidRow
import com.shahaabapps.shield.feature.kid.KidSeg
import com.shahaabapps.shield.feature.kid.KidSegRow
import com.shahaabapps.shield.feature.kid.kidColors
import com.shahaabapps.shield.feature.kid.shortClock

// The pages of "Make my own rule", under its header. Each hands over what was chosen; nothing is saved here.

private const val DEFAULT_LIMIT = 60
private const val DEFAULT_WATCH_SECONDS = 60
private const val HOURS_START = 16 * MINUTES_PER_HOUR
private const val HOURS_END = 18 * MINUTES_PER_HOUR
private const val REST_START = 21 * MINUTES_PER_HOUR
private const val REST_END = 7 * MINUTES_PER_HOUR
private val EVERY_DAY = setOf(1, 2, 3, 4, 5, 6, 7)

/** One line about these rules, then all of them in one list. */
@Composable
internal fun ColumnScope.OwnRuleList(choices: List<OwnRuleChoice>, onChoose: (OwnRuleChoice) -> Unit) {
    PageBody {
        Lead(str(R.string.kx_you_can_add_limits_yourself))
        KidCard {
            choices.forEachIndexed { i, choice ->
                // Pop-ups have the look of their row on "All my rules".
                val look = if (choice.protection == null) lookOf(choice.kind) else RuleLook(OkIcons.Popup, KidHues.Violet)
                KidRow(
                    title = choice.title,
                    sub = choice.sub,
                    leading = { KidIconBox(look.icon, look.hue) },
                    divider = i > 0,
                    onClick = { onChoose(choice) },
                )
            }
        }
    }
}

/** "Which app?": every app on the phone, with a search for a long list. */
@Composable
internal fun ColumnScope.AppPicker(apps: List<InstalledApp>, onPick: (InstalledApp) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = matchingApps(apps, query)
    PageBody {
        BigTitle(str(R.string.kt_which_app))
        CupertinoTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = str(R.string.kx_search_apps),
            leadingIcon = OkIcons.Search,
        )
        if (shown.isEmpty()) {
            RuleHint(if (apps.isEmpty()) str(R.string.kx_no_apps_to_pick_from_yet) else str(R.string.kx_no_app_matches))
        } else {
            KidCard {
                shown.forEachIndexed { i, app ->
                    KidRow(
                        title = app.shownName,
                        // The search also finds an app by this: it tells two of the same name apart.
                        sub = app.packageName.takeIf { query.isNotBlank() },
                        leading = { KidAppIcon(app.icon, app.shownName, size = 46.dp) },
                        divider = i > 0,
                        onClick = { onPick(app) },
                    )
                }
            }
        }
    }
}

/** "Lock something on this phone": each protection that isn't on yet. */
@Composable
internal fun ColumnScope.ProtectionPage(choices: List<ProtectionLock>, onPick: (ProtectionLock) -> Unit) {
    PageBody {
        KidCard {
            choices.forEachIndexed { i, choice ->
                val (title, detail) = LockWords.describe(protectionDraft(choice))
                val look = protectionLook(choice)
                KidRow(
                    title = title,
                    sub = detail,
                    leading = { KidIconBox(look.icon, look.hue) },
                    divider = i > 0,
                    onClick = { onPick(choice) },
                )
            }
        }
        OnlyYourParent()
    }
}

private fun protectionLook(protection: ProtectionLock): RuleLook = when (protection) {
    ProtectionLock.PREVENT_UNINSTALL -> RuleLook(OkIcons.Shield, KidHues.Green)
    ProtectionLock.LOCK_SETTINGS -> RuleLook(OkIcons.Settings, KidHues.Neutral)
    ProtectionLock.BLOCK_POPUPS, ProtectionLock.BLOCK_POPUPS_FOCUS -> RuleLook(OkIcons.Popup, KidHues.Violet)
    ProtectionLock.BLOCK_NEW_APPS -> RuleLook(OkIcons.Plus, KidHues.Blue)
    ProtectionLock.SUPERVISE_NEW_APPS -> RuleLook(OkIcons.Eye, KidHues.Green)
}

/** A rule with nothing to set: what it does to the app. */
@Composable
internal fun ColumnScope.PlainPage(app: InstalledApp, text: String, onOther: () -> Unit, onAdd: () -> Unit) {
    RulePage(str(R.string.kx_add_it), onAdd) {
        AppHead(app, onOther)
        RuleHint(text)
    }
}

@Composable
internal fun ColumnScope.LimitPage(app: InstalledApp, onOther: () -> Unit, onAdd: (Int) -> Unit) {
    var minutes by remember { mutableIntStateOf(DEFAULT_LIMIT) }
    RulePage(str(R.string.kx_add_it), onAdd = { onAdd(minutes) }) {
        AppHead(app, onOther)
        TimeADaySlider(minutes, onChange = { minutes = it })
        RuleHint(str(R.string.kx_if_your_parent_set_a_shorter_limit))
    }
}

/** An app's set hours: open only in them, or closed in them. [onAdd] gets which of the two. */
@Composable
internal fun ColumnScope.HoursPage(app: InstalledApp, onOther: () -> Unit, onAdd: (ChildLockKind, TimeWindow) -> Unit) {
    var kind by remember { mutableStateOf(ChildLockKind.APP_ALLOWED_HOURS) }
    var start by remember { mutableIntStateOf(HOURS_START) }
    var end by remember { mutableIntStateOf(HOURS_END) }
    var days by remember { mutableStateOf(EVERY_DAY) }
    RulePage(
        button = str(R.string.kx_add_it),
        onAdd = { onAdd(kind, hoursWindow(start, end, days)) },
        enabled = days.isNotEmpty() && start != end,
    ) {
        AppHead(app, onOther)
        KidSegRow {
            listOf(
                ChildLockKind.APP_ALLOWED_HOURS to str(R.string.kx_open_only),
                ChildLockKind.APP_HOURS to str(R.string.kt_close_on),
            ).forEach { (k, label) -> KidSeg(label, selected = k == kind, modifier = Modifier.weight(1f)) { kind = k } }
        }
        FromUntil(start, end, onStart = { start = it }, onEnd = { end = it })
        DaysChoice(days) { days = it }
    }
}

/** A rest time of the child's own. The button spells out what it will be. */
@Composable
internal fun ColumnScope.QuietPage(onAdd: (TimeWindow, FocusName) -> Unit) {
    var name by remember { mutableStateOf(FocusName.BEDTIME) }
    var start by remember { mutableIntStateOf(REST_START) }
    var end by remember { mutableIntStateOf(REST_END) }
    var days by remember { mutableStateOf(EVERY_DAY) }
    RulePage(
        button = str(R.string.kt_rest_from_x_to_x, shortClock(start), shortClock(end)),
        onAdd = { onAdd(hoursWindow(start, end, days), name) },
        enabled = days.isNotEmpty() && start != end,
    ) {
        Lead(str(R.string.kt_your_apps_rest))
        FromUntil(start, end, onStart = { start = it }, onEnd = { end = it })
        DaysChoice(days) { days = it }
        Column {
            KidLabel(str(R.string.kx_show_it_as))
            ChipRow(
                options = listOf(
                    FocusName.QUIET to str(R.string.kx_quiet_time),
                    FocusName.SCHOOL to str(R.string.k_school),
                    FocusName.BEDTIME to str(R.string.k_bedtime),
                ),
                chosen = name,
                onChoose = { name = it },
            )
        }
    }
}

@Composable
internal fun ColumnScope.ScreenshotsPage(app: InstalledApp, onOther: () -> Unit, onAdd: (Int) -> Unit) {
    var seconds by remember { mutableIntStateOf(DEFAULT_WATCH_SECONDS) }
    RulePage(str(R.string.kx_add_it), onAdd = { onAdd(seconds) }) {
        AppHead(app, onOther)
        EvenChips(ChildLocks.WATCH_OPTIONS.map { EvenChoice(it, stretch(it)) }, seconds) { seconds = it }
        RuleHint(str(R.string.kx_your_parent_sees_a_screenshot_random))
    }
}

/** "5 min", "30 sec": the stretch of time one screenshot is taken in. */
private fun stretch(seconds: Int): String =
    if (seconds < SECONDS_PER_MINUTE) str(R.string.kt_x_sec, seconds) else LockWords.minutes(seconds / SECONDS_PER_MINUTE)

/** "Check pictures": how readily a picture counts, and how long the app then stays closed. */
@Composable
internal fun ColumnScope.PicturesPage(app: InstalledApp, onOther: () -> Unit, onAdd: (level: Int, holdMinutes: Int) -> Unit) {
    var level by remember { mutableIntStateOf(PictureCheck.EXPLICIT) }
    var minutes by remember { mutableIntStateOf(PictureCheck.DEFAULT_HOLD) }
    RulePage(str(R.string.kx_add_it), onAdd = { onAdd(level, minutes) }) {
        AppHead(app, onOther)
        KidSegRow {
            PictureCheck.LEVELS.forEach { (value, _) ->
                KidSeg(LockWords.level(value).first, selected = value == level, modifier = Modifier.weight(1f)) { level = value }
            }
        }
        RuleHint(LockWords.level(level).second)
        Column {
            KidLabel(str(R.string.kx_keep_it_closed_for))
            // Only the first says "min": the five stand in one row.
            val holds = PictureCheck.HOLD_OPTIONS.mapIndexed { i, m ->
                EvenChoice(m, if (i == 0) LockWords.minutes(m) else m.toString(), spoken = LockWords.minutes(m))
            }
            EvenChips(holds, minutes) { minutes = it }
        }
        RuleHint(str(R.string.kx_okiddo_kids_checks_the_screen))
    }
}

/** An app's name, or its package when it has none. */
private val InstalledApp.shownName: String get() = label.ifBlank { packageName }

/** The scrolling part of a page. */
@Composable
private fun ColumnScope.PageBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** A rule's page: its controls, who can take it away, and its button always at the foot. */
@Composable
private fun ColumnScope.RulePage(
    button: String,
    onAdd: () -> Unit,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    PageBody {
        content()
        OnlyYourParent()
    }
    OkButton(
        text = button,
        onClick = onAdd,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        enabled = enabled,
        big = false,
    )
}

@Composable
private fun OnlyYourParent() {
    KidNote(OkIcons.Lock, KidHues.Blue, str(R.string.kx_only_your_parent_can_remove_it))
}

@Composable
private fun Lead(text: String) {
    Text(text, color = kidColors.muted, fontSize = 17.sp, lineHeight = 24.5.sp)
}

@Composable
private fun BigTitle(text: String) {
    Text(text, color = kidColors.ink, style = OkType.headline, modifier = Modifier.semantics { heading() })
}

/** The app the rule is for, and the way to pick another. */
@Composable
private fun AppHead(app: InstalledApp, onOther: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        KidAppIcon(app.icon, app.shownName, size = 78.dp)
        Column(Modifier.weight(1f)) {
            BigTitle(app.shownName)
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onOther),
            ) {
                Text(str(R.string.kt_choose_another), color = kidColors.accent, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
