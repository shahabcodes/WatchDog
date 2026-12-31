package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.NavyStatusBar
import com.shahaabapps.watchdog.ui.shell.HideMenu
import com.shahaabapps.watchdog.ui.shell.Hue
import java.time.LocalDate

/** What an app's rule page can do. */
internal class RulePageActions(
    val onBack: () -> Unit,
    /** Saves the rule as the page now shows it; `onFailed` runs when it didn't save. */
    val onSave: (page: RulePageState.Ready, draft: RuleDraft, onFailed: () -> Unit) -> Unit,
    val onRemove: (page: RulePageState.Ready) -> Unit,
    val onViewShots: (packageName: String) -> Unit,
    val onLiftHours: (TimeRequest) -> Unit,
    val onKeepHours: (TimeRequest) -> Unit,
    /** Removes the set hours the child added to the app in Shield. */
    val onRemovePhoneHours: (page: RulePageState.Ready) -> Unit,
    val onUndo: (RuleNotice) -> Unit,
    /** Gives the child 15 more minutes of the app today, at once. */
    val onGiveNow: (page: RulePageState.Ready) -> Unit = {},
    /** Says something on the page's note, such as why a change was not taken. */
    val onSay: (String) -> Unit = {},
)

/** What is open over the page: a dialog or a sheet. */
internal enum class RuleBoxKind { CUSTOM_LIMIT, PICTURES, REMOVE }

/** Who an app's page is for, and what this phone holds of the app. */
internal class RulePageChild(
    /** "Emma": whose phone the rule goes to. */
    val name: String,
    /** The child's key, for the face on the cover. */
    val key: String? = null,
    /** Today's screenshots of this app kept on this phone; null until they have been counted. */
    val shotsToday: Int? = null,
    /** The child's bedtime and school time, for the ready-made hours; null until they have been read. */
    val rest: FocusSettings? = null,
)

/**
 * One app's rule on a page of its own, which scrolls: the cover, the Open card with
 * a sentence saying what is set, the time a day (five chips, and a bar to drag),
 * "Hours" and "Screenshots and safety" as rows that fold open in place, then what
 * else can be done with the app. Each change saves as it is made (a note over the
 * cover says so, and offers Undo). Nothing can be changed until the rule has really
 * loaded.
 */
@Composable
internal fun RulePage(
    page: RulePageState,
    child: RulePageChild,
    /** The child asked to remove this app's hours (shown as a banner with Remove / Not now). */
    hoursAsk: TimeRequest?,
    /** What the last change did, shown over the cover for a moment. */
    notice: RuleNotice?,
    actions: RulePageActions,
) {
    HideMenu()
    val scroll = rememberScrollState()
    // A white clock while the app's colour is behind it.
    val clockOnCover = with(LocalDensity.current) { COVER_UNDER_CLOCK.roundToPx() }
    val onCover by remember(clockOnCover) { derivedStateOf { scroll.value < clockOnCover } }
    if (onCover) NavyStatusBar()
    Box(Modifier.fillMaxSize().background(AppTheme.colors.card)) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            when (page) {
                is RulePageState.Loading -> {
                    RuleCover(RuleCoverState(page.app, child.name, child.key), actions.onBack)
                    RuleSheet { RuleLoading() }
                }
                RulePageState.Missing -> LaunchedEffect(Unit) { actions.onBack() }
                // A page per app: nothing of one app's page carries over to the next.
                is RulePageState.Ready -> key(page.app.packageName) { RuleReady(page, child, hoursAsk, actions) }
            }
        }
        StatusBarStrip(scroll.value)
        RuleNote(
            notice = notice,
            onUndo = actions.onUndo,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(start = NOTE_SIDE, end = NOTE_SIDE, top = NOTE_FROM_TOP),
        )
    }
}

/** Once the cover has scrolled away, the page's own colour sits behind the clock so words don't run under it. */
@Composable
private fun StatusBarStrip(scrolledPx: Int) {
    val density = LocalDensity.current
    val from = with(density) { STRIP_FROM.toPx() }
    val over = with(density) { STRIP_OVER.toPx() }
    val shown = ((scrolledPx - from) / over).coerceIn(0f, 1f)
    if (shown <= 0f) return
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(AppTheme.colors.card.copy(alpha = shown)),
    )
}

private val STRIP_FROM = 110.dp
private val STRIP_OVER = 50.dp

/** The note lies under the cover's Back button, 14 in from each side. */
private val NOTE_FROM_TOP = 58.dp
private val NOTE_SIDE = 14.dp

/** The room under the page's last row, above the phone's own bar. */
private val PAGE_END = 80.dp

/** The page under the cover: the white sheet whose rounded top the cover draws. */
@Composable
private fun RuleSheet(content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = PAGE_END),
        content = content,
    )
}

@Composable
private fun RuleReady(
    page: RulePageState.Ready,
    child: RulePageChild,
    hoursAsk: TimeRequest?,
    actions: RulePageActions,
) {
    // What is shown always starts from the loaded rule, and goes back to it when
    // the rule changes underneath (this change saved, an Undo, the other parent).
    val start = remember(page.rule, page.newApp, page.newAppsBlocked) { page.start }
    var draft by remember(start) { mutableStateOf(start) }
    var box by remember { mutableStateOf<RuleBoxKind?>(null) }
    // Kept while the app's screenshots are looked at, so the page is as it was on the way back.
    var hoursOpen by rememberSaveable { mutableStateOf(false) }
    var safetyOpen by rememberSaveable { mutableStateOf(false) }
    var help by remember { mutableStateOf<RuleHelp?>(null) }
    // A change saves at once. While the app awaits review, any choice (even the
    // one already shown) is the parent's decision, so it saves too.
    val change: (RuleDraft) -> Unit = { next ->
        val differs = next.differsFrom(draft)
        draft = next
        if (differs || page.reviewing) actions.onSave(page, next) { draft = start }
    }
    val label = page.app.label.ifBlank { page.app.packageName }
    val usable = draft.access != Access.BLOCKED
    // An empty time (from and until the same) is never saved, so it is not shown as hours either.
    val setHours = draft.spans.filter { it.minutes > 0 }
    val today = remember { LocalDate.now().dayOfWeek.value }

    val phoneHours = phoneHoursText(page.rule)
    RuleCover(
        RuleCoverState(
            app = page.app,
            childName = child.name,
            childKey = child.key,
            usage = coverUsage(page.minutesToday, draft.limit.takeIf { usable }),
            closed = !usable,
        ),
        actions.onBack,
    )
    RuleSheet {
        if (hoursAsk != null) {
            HoursAskBanner(
                hours = hoursText(draft.windows.filter { it.first != it.second }),
                blocks = draft.scheduleBlocks,
                onRemove = { actions.onLiftHours(hoursAsk) },
                onKeep = { actions.onKeepHours(hoursAsk) },
                phone = phoneHours,
            )
        }
        OpenCard(
            access = draft.access,
            sentence = ruleSentence(label, draft, page.reviewing, phoneHours),
            onPick = {
                // What was folded open may not apply any more.
                hoursOpen = false
                safetyOpen = false
                change(draft.opened(it != Access.BLOCKED))
            },
            onHelp = { help = RuleHelp.ACCESS },
            modifier = Modifier.tourTarget("rule.block"),
        )
        LimitChips(
            limit = draft.limit,
            enabled = usable,
            onPick = { change(draft.copy(limit = it)) },
            modifier = Modifier.tourTarget("rule.limit"),
        )
        // The same save as the chips: the bar is another way to pick the time.
        LimitSlider(
            limit = draft.limit,
            enabled = usable,
            colour = rememberAppColour(page.app.icon),
            onSet = { change(draft.copy(limit = it)) },
        )
        // Where the design says the child made the rule stricter on the phone: the hours added there, with their Remove.
        if (hoursAsk == null && phoneHours.isNotBlank()) {
            PhoneHoursBanner(hours = phoneHours, onRemove = { actions.onRemovePhoneHours(page) })
        }
        FoldRow(
            icon = OkIcons.Sun,
            hue = Hue.YELLOW,
            title = str(R.string.py_hours),
            value = hoursToday(setHours, draft.scheduleBlocks, today),
            open = hoursOpen && usable,
            enabled = usable,
            onClick = { hoursOpen = !hoursOpen },
            onHelp = { help = RuleHelp.TIMES },
            modifier = Modifier.tourTarget("rule.hours"),
        )
        if (hoursOpen && usable) {
            // Each slide, chip and time saves at once, like the rest of the page; the row stays open.
            HoursBox(
                spans = setHours,
                blocks = draft.scheduleBlocks,
                rest = child.rest,
                onChange = { hours -> change(draft.withHours(hours)) },
                onSay = actions.onSay,
                onHelp = { help = RuleHelp.TIMES },
            )
        }
        FoldRow(
            icon = OkIcons.Eye,
            hue = Hue.GREEN,
            title = str(R.string.py_screenshots_and_safety),
            value = safetyValue(draft),
            open = safetyOpen && usable,
            enabled = usable,
            onClick = { safetyOpen = !safetyOpen },
            onHelp = { help = RuleHelp.SCREENSHOTS },
            modifier = Modifier.tourTarget("rule.save"),
        )
        if (safetyOpen && usable) {
            SafetyFold(draft = draft, onChange = change, onHelp = { help = it }, onPictures = { box = RuleBoxKind.PICTURES })
        }
        MoreRows(moreRows(page, child, usable, actions) { box = RuleBoxKind.CUSTOM_LIMIT })
        if (page.rule != null) RemoveLink(onClick = { box = RuleBoxKind.REMOVE })
        if (page.reviewing) {
            CupertinoPrimaryButton(text = keepReviewLabel(draft.access), onClick = { actions.onSave(page, draft) { draft = start } })
        }
    }

    RuleDialogs(
        box = box,
        page = page,
        draft = draft,
        onClose = { box = null },
        onChange = change,
        onRemove = actions.onRemove,
    )
    help?.let { RuleHelpBox(help = it, watchEverySeconds = draft.watchEvery, onDismiss = { help = null }) }
}

/**
 * The rows at the foot of the page: 15 minutes now (an app with a saved time a day
 * that is open), the app's screenshots, and any other time a day than the bar reaches.
 */
private fun moreRows(
    page: RulePageState.Ready,
    child: RulePageChild,
    usable: Boolean,
    actions: RulePageActions,
    onOtherTime: () -> Unit,
): List<MoreRow> = buildList {
    val timed = page.rule?.let { !it.blocked && it.dailyLimitMinutes != null } == true
    if (timed && usable) {
        add(
            MoreRow(OkIcons.Plus, str(R.string.py_15_minutes_now), str(R.string.py_x_can_use_it_right_away, child.name)) {
                actions.onGiveNow(page)
            },
        )
    }
    add(
        MoreRow(
            icon = OkIcons.Screen,
            title = str(R.string.py_screenshots_of_this_app),
            line = child.shotsToday?.let { str(R.string.py_x_today, it) }.orEmpty(),
            onClick = { actions.onViewShots(page.app.packageName) },
        ),
    )
    if (usable) {
        add(MoreRow(OkIcons.Clock, str(R.string.py_another_time_a_day), str(R.string.py_up_to_10_hours_in_5_minute_steps), onOtherTime))
    }
}

/** Scrolled this far, the page's white sheet has come up under the clock. */
private val COVER_UNDER_CLOCK = 150.dp
