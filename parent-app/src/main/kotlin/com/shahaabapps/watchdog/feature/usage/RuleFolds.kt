package com.shahaabapps.watchdog.feature.usage

import androidx.compose.runtime.Composable
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/**
 * The choice folded open in the page, drawn where its row is. Each one folds shut
 * once its choice is made; the page keeps only one open.
 */
@Composable
internal fun RuleFold(
    kind: RuleBoxKind,
    page: RulePageState.Ready,
    draft: RuleDraft,
    onClose: () -> Unit,
    onChange: (RuleDraft) -> Unit,
    onHelp: (RuleHelp) -> Unit,
    onViewShots: (packageName: String) -> Unit,
) {
    when (kind) {
        RuleBoxKind.TIMES -> TimesBox(
            appLabel = page.app.label,
            windows = draft.windows,
            blocks = draft.scheduleBlocks,
            onDone = { windows, blocks ->
                onChange(draft.copy(windows = windows, scheduleBlocks = blocks))
                onClose()
            },
            onHelp = { onHelp(RuleHelp.TIMES) },
        )
        RuleBoxKind.PICTURES -> PicturesBox(
            on = draft.checkPictures,
            level = draft.pictureLevel,
            holdMinutes = draft.pictureHold,
            onDone = { on, level, hold ->
                onChange(draft.copy(checkPictures = on, pictureLevel = level, pictureHold = hold))
                onClose()
            },
            onHelp = { onHelp(RuleHelp.PICTURES) },
        )
        RuleBoxKind.SCREENSHOTS -> ScreenshotsBox(
            watchEverySeconds = draft.watchEvery,
            // Only once the app really is supervised are there screenshots to see.
            canView = page.rule?.watched == true,
            onPick = {
                onChange(draft.copy(watchEvery = it))
                onClose()
            },
            onView = {
                onClose()
                onViewShots(page.app.packageName)
            },
            onHelp = { onHelp(RuleHelp.SCREENSHOTS) },
        )
        // These two are dialogs over the page.
        RuleBoxKind.CUSTOM_LIMIT, RuleBoxKind.REMOVE -> Unit
    }
}

/** The dialog over the page, if any: a daily limit that isn't a chip, or the question before a rule is removed. */
@Composable
internal fun RuleDialogs(
    box: RuleBoxKind?,
    page: RulePageState.Ready,
    draft: RuleDraft,
    onClose: () -> Unit,
    onChange: (RuleDraft) -> Unit,
    onRemove: (page: RulePageState.Ready) -> Unit,
) {
    when (box) {
        RuleBoxKind.CUSTOM_LIMIT -> CustomLimitDialog(
            initialMinutes = draft.limit ?: 45,
            onDismiss = onClose,
            onConfirm = {
                onChange(draft.copy(limit = it))
                onClose()
            },
        )
        RuleBoxKind.REMOVE -> ConfirmDialog(
            title = str(R.string.p_remove_rule_2),
            message = str(R.string.pa_this_clears_the_limit_and_schedule, page.app.label.ifBlank { str(R.string.pa_this_app) }),
            confirmText = str(R.string.p_remove),
            onConfirm = {
                onClose()
                onRemove(page)
            },
            onDismiss = onClose,
        )
        // The others fold open in the page itself.
        else -> Unit
    }
}
