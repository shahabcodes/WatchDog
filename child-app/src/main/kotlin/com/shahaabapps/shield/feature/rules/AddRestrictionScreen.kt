package com.shahaabapps.shield.feature.rules

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildLock
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.popPage
import com.shahaabapps.shield.ui.pushPage
import com.shahaabapps.shield.ui.stillPages

private enum class Step { KIND, APP, DETAILS }

/** Where "Make my own rule" is: the list, "Which app?" for a kind of rule, or that rule's page. */
private data class OwnRulePlace(val step: Step, val kind: ChildLockKind? = null, val app: InstalledApp? = null)

/**
 * Adds a rule of the child's own to this phone: pick what, then the app and the details,
 * then confirm (it can't be taken back here).
 */
@Composable
fun AddRestrictionScreen(onBack: () -> Unit, viewModel: PhoneLocksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    var place by remember { mutableStateOf(OwnRulePlace(Step.KIND)) }
    var pending by remember { mutableStateOf<ChildLock?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // From any page of a rule, back is the list; "Choose another" goes back to the apps.
    val back: () -> Unit = { if (place.step == Step.KIND) { onBack() } else { place = OwnRulePlace(Step.KIND) } }
    BackHandler(onBack = back)

    val still = rememberReducedMotion()
    AnimatedContent(
        targetState = place,
        transitionSpec = {
            when {
                // The app and its rule are one page: it only changes what it holds.
                still || (initialState.step != Step.KIND && targetState.step != Step.KIND) -> stillPages()
                targetState.step == Step.KIND -> popPage(OWN_PAGE_UNDER)
                else -> pushPage(OWN_PAGE_OVER)
            }
        },
        label = "ownRulePlace",
    ) { shown ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AppTheme.colors.groupedBackground)
                .navigationBarsPadding(),
        ) {
            GuardianHeader(title = ownRuleTitle(shown.kind), onBack = back)
            OwnRulePlaceBody(shown, state, onPlace = { place = it }, onDraft = { pending = it })
        }
    }

    pending?.let { lock ->
        if (ChildLocks.covered(lock, state.locks)) {
            AlreadyOn(lock, onClose = { pending = null })
        } else {
            ConfirmOwnRule(lock, saving, onDismiss = { if (!saving) pending = null }) {
                viewModel.add(lock) { problem ->
                    pending = null
                    if (problem == null) {
                        OkToasts.show(addedNote(lock))
                        onBack()
                    } else {
                        error = problem
                    }
                }
            }
        }
    }
    error?.let { msg ->
        AppDialog(
            onDismiss = { error = null },
            title = str(R.string.kx_not_added),
            confirmText = str(R.string.kx_ok),
            onConfirm = { error = null },
            dismissText = null,
        ) {
            Text(msg, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** What the short note says once [lock] is saved. */
private fun addedNote(lock: ChildLock): String =
    str(if (lock.kind == ChildLockKind.QUIET_TIME) R.string.kt_added_to_your_rest_times else R.string.kt_added_only_your_parent)

@Composable
private fun ColumnScope.OwnRulePlaceBody(
    place: OwnRulePlace,
    state: PhoneLocksState,
    onPlace: (OwnRulePlace) -> Unit,
    onDraft: (ChildLock) -> Unit,
) {
    val kind = place.kind
    when (place.step) {
        // Which choices are left depends on the protection in force: wait for it.
        Step.KIND -> Loaded(state.protection, placeholder = { LoadingView(label = str(R.string.k_loading)) }) { protection ->
            OwnRuleList(ownRuleChoices(protection, state.locks)) { choice ->
                when {
                    choice.protection != null -> onDraft(protectionDraft(choice.protection))
                    choice.kind == ChildLockKind.INSTALL_ALL -> onDraft(ChildLock(kind = choice.kind))
                    else -> onPlace(OwnRulePlace(if (choice.kind.needsApp()) Step.APP else Step.DETAILS, choice.kind))
                }
            }
        }
        Step.APP -> Loaded(state.apps, placeholder = { LoadingView(label = str(R.string.k_loading_your_apps)) }) {
            AppPicker(it) { app -> onPlace(OwnRulePlace(Step.DETAILS, kind, app)) }
        }
        Step.DETAILS -> when {
            kind == ChildLockKind.QUIET_TIME -> QuietPage { window, name -> onDraft(quietDraft(window, name)) }
            kind == ChildLockKind.PROTECTION ->
                Loaded(state.protection, placeholder = { LoadingView(label = str(R.string.k_loading)) }) {
                    ProtectionPage(otherProtections(it, state.locks)) { p -> onDraft(protectionDraft(p)) }
                }
            kind != null && place.app != null ->
                AppRulePage(kind, place.app, onOther = { onPlace(OwnRulePlace(Step.APP, kind)) }, onDraft = onDraft)
        }
    }
}

/** The page of a rule for one app. */
@Composable
private fun ColumnScope.AppRulePage(kind: ChildLockKind, app: InstalledApp, onOther: () -> Unit, onDraft: (ChildLock) -> Unit) {
    when (kind) {
        ChildLockKind.APP_LIMIT -> LimitPage(app, onOther) { onDraft(limitDraft(app, it)) }
        ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS ->
            HoursPage(app, onOther) { chosen, window -> onDraft(hoursDraft(chosen, app, window)) }
        ChildLockKind.APP_SUPERVISE -> ScreenshotsPage(app, onOther) { onDraft(screenshotsDraft(app, it)) }
        ChildLockKind.APP_CHECK_PICTURES -> PicturesPage(app, onOther) { level, minutes -> onDraft(picturesDraft(app, level, minutes)) }
        else -> PlainPage(app, plainRuleText(kind), onOther) { onDraft(plainDraft(kind, app)) }
    }
}

/** The phone has this rule already, or a stricter one: nothing is added. */
@Composable
private fun AlreadyOn(lock: ChildLock, onClose: () -> Unit) {
    AppDialog(
        onDismiss = onClose,
        title = str(R.string.kx_already_on),
        confirmText = str(R.string.kx_ok),
        onConfirm = onClose,
        dismissText = null,
    ) {
        Text(
            str(R.string.kx_x_is_already_on_this_phone, LockWords.describe(lock).first),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Asked every time, for every rule: once added, only a parent can take it away. */
@Composable
private fun ConfirmOwnRule(lock: ChildLock, saving: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val (title, detail) = LockWords.describe(lock)
    ConfirmDialog(
        title = str(R.string.kx_x_question, title),
        message = str(R.string.kx_x_period, detail) + "\n\n" + str(R.string.kx_you_cant_undo_this),
        confirmText = if (saving) str(R.string.kx_adding) else str(R.string.kx_add_it),
        destructive = false,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}
