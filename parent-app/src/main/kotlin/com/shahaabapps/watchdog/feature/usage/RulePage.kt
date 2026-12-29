package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset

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
)

/** What is open on the page: a row folded open in place (times, pictures, screenshots), or a dialog over it. */
internal enum class RuleBoxKind { CUSTOM_LIMIT, TIMES, PICTURES, SCREENSHOTS, REMOVE }

/**
 * One app's rule on a page of its own: a sentence saying what is set, the access
 * choice, the time a day (chips, and a bar to drag), and short rows for the rest,
 * which fold open in place. Each change saves as it is made (the line under the
 * rows says so, and offers Undo). Nothing can be changed until the rule has really
 * loaded.
 */
@Composable
internal fun RulePage(
    page: RulePageState,
    /** "Emma's phone": whose phone the rule goes to. */
    childPhone: String,
    /** The child's key, for the colour of the cover. */
    childKey: String? = null,
    /** The child asked to remove this app's hours (shown as a banner with Remove / Not now). */
    hoursAsk: TimeRequest?,
    /** What the last change did, shown under the tiles for a moment. */
    notice: RuleNotice?,
    actions: RulePageActions,
) {
    Column(Modifier.fillMaxSize().background(AppTheme.colors.card).verticalScroll(rememberScrollState())) {
        when (page) {
            is RulePageState.Loading -> {
                RuleCover(RuleCoverState(page.app, childPhone, childKey), actions.onBack)
                RuleSheet { RuleLoading() }
            }
            RulePageState.Missing -> LaunchedEffect(Unit) { actions.onBack() }
            // A page per app: nothing of one app's page carries over to the next.
            is RulePageState.Ready -> key(page.app.packageName) { RuleReady(page, childPhone to childKey, hoursAsk, notice, actions) }
        }
    }
}

/** The page under the cover: the white sheet whose rounded top the cover draws. */
@Composable
private fun RuleSheet(content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg)
            .padding(bottom = Spacing.md + LocalBottomBarInset.current),
        content = content,
    )
}

@Composable
private fun RuleReady(
    page: RulePageState.Ready,
    /** "Emma's phone" and the child's key. */
    child: Pair<String, String?>,
    hoursAsk: TimeRequest?,
    notice: RuleNotice?,
    actions: RulePageActions,
) {
    // What is shown always starts from the loaded rule, and goes back to it when
    // the rule changes underneath (this change saved, an Undo, the other parent).
    val start = remember(page.rule, page.newApp, page.newAppsBlocked) { page.start }
    var draft by remember(start) { mutableStateOf(start) }
    var box by remember { mutableStateOf<RuleBoxKind?>(null) }
    var help by remember { mutableStateOf<RuleHelp?>(null) }
    // A change saves at once. While the app awaits review, any choice (even the
    // one already shown) is the parent's decision, so it saves too.
    val change: (RuleDraft) -> Unit = { next ->
        val differs = next.differsFrom(draft)
        draft = next
        if (differs || page.reviewing) actions.onSave(page, next) { draft = start }
    }
    val label = page.app.label.ifBlank { page.app.packageName }
    // One thing open at a time: tapping the open row folds it shut.
    val toggle: (RuleBoxKind) -> Unit = { box = if (box == it) null else it }
    val fold: @Composable (RuleBoxKind) -> Unit = { kind ->
        RuleFold(
            kind = kind,
            page = page,
            draft = draft,
            onClose = { box = null },
            onChange = change,
            onHelp = { help = it },
            onViewShots = actions.onViewShots,
        )
    }

    val phoneHours = phoneHoursText(page.rule)
    RuleCover(
        RuleCoverState(
            app = page.app,
            childPhone = child.first,
            childKey = child.second,
            usage = coverUsage(page.minutesToday, draft.limit.takeIf { draft.access != Access.BLOCKED }),
            tone = coverTone(draft.access == Access.BLOCKED, page.minutesToday, draft.limit),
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
        } else if (phoneHours.isNotBlank()) {
            PhoneHoursBanner(hours = phoneHours, onRemove = { actions.onRemovePhoneHours(page) })
        }
        OpenCard(
            access = draft.access,
            sentence = ruleSentence(label, draft, page.reviewing, phoneHours),
            onPick = {
                // What was folded open may not apply any more.
                box = null
                change(draft.copy(access = it))
            },
            onHelp = { help = RuleHelp.ACCESS },
            modifier = Modifier.tourTarget("rule.block"),
        )
        if (draft.access == Access.WATCHED) {
            val open = box == RuleBoxKind.SCREENSHOTS
            ScreenshotsRow(value = screenshotsValue(draft.watchEvery), open = open, onClick = { toggle(RuleBoxKind.SCREENSHOTS) })
            if (open) fold(RuleBoxKind.SCREENSHOTS)
        }
        LimitChips(
            limit = draft.limit,
            enabled = draft.access != Access.BLOCKED,
            onPick = { change(draft.copy(limit = it)) },
            onCustom = { box = RuleBoxKind.CUSTOM_LIMIT },
            onHelp = { help = RuleHelp.LIMIT },
            modifier = Modifier.tourTarget("rule.limit"),
        )
        // The same save as the chips: the bar is another way to pick the time.
        LimitSlider(
            limit = draft.limit,
            enabled = draft.access != Access.BLOCKED,
            onSet = { change(draft.copy(limit = it)) },
        )
        RuleTiles(
            draft = draft,
            hasRule = page.rule != null,
            open = box,
            onOpen = toggle,
            onChange = change,
            onHelp = { help = it },
            fold = fold,
        )
        if (page.reviewing) {
            CupertinoPrimaryButton(text = keepReviewLabel(draft.access), onClick = { actions.onSave(page, draft) { draft = start } })
        }
        RuleFooter(notice = notice, onUndo = actions.onUndo, modifier = Modifier.tourTarget("rule.save"))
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
