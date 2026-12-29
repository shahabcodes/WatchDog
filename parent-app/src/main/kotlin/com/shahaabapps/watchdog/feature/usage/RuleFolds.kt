package com.shahaabapps.watchdog.feature.usage

import androidx.compose.runtime.Composable
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/**
 * What opens over the page, if anything: a daily limit that isn't on the bar, how
 * strict the picture check is (a sheet), or the question before every rule is removed.
 */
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
            initialMinutes = draft.limit ?: DEFAULT_CUSTOM_LIMIT,
            onDismiss = onClose,
            onConfirm = {
                onChange(draft.copy(limit = it))
                onClose()
            },
        )
        RuleBoxKind.PICTURES -> PicturesSheet(
            appLabel = page.app.label.ifBlank { str(R.string.pa_this_app) },
            level = draft.pictureLevel,
            holdMinutes = draft.pictureHold,
            onDone = { level, hold ->
                onChange(draft.copy(pictureLevel = level, pictureHold = hold))
                onClose()
            },
            onDismiss = onClose,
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
        null -> Unit
    }
}

/** Where "Another time a day" starts when the app has no limit yet. */
private const val DEFAULT_CUSTOM_LIMIT = 45
