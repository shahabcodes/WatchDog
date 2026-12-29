package com.shahaabapps.shield.feature.rules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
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
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.InlineSpinner
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R

/**
 * "Added on this phone", for the top of the Rules screen: what was added here,
 * that only a parent can remove it, and the way to add more.
 */
@Composable
fun AddedOnPhoneSection(state: PhoneLocksState, onAdd: () -> Unit) {
    SectionHeader(text = str(R.string.kx_added_on_this_phone), modifier = Modifier.padding(start = Spacing.md))
    CupertinoCard {
        ChildLocks.rows(state.locks).forEach { row ->
            val lock = row.lock
            val (title, detail) = LockWords.describe(lock)
            CupertinoListRow(
                title = title,
                subtitle = detail,
                leadingIcon = iconFor(lock.kind),
                trailing = {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = str(R.string.kx_only_your_parent_can_remove_it),
                        tint = AppTheme.colors.secondaryLabel,
                    )
                },
            )
        }
        // Null = not known yet (see PhoneLocksState.supervised): a spinner, never "Link a parent first".
        val linked = state.supervised
        CupertinoListRow(
            title = str(R.string.kx_add_a_restriction),
            subtitle = addRestrictionHint(linked),
            leadingIcon = Icons.Filled.Add,
            showDivider = false,
            onClick = if (linked == true) onAdd else null,
            trailing = if (linked == null) {
                { InlineSpinner() }
            } else {
                null
            },
        )
    }
    Text(
        str(R.string.kx_you_can_add_limits_yourself),
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.secondaryLabel,
        modifier = Modifier.padding(horizontal = Spacing.md),
    )
}

private enum class Step { KIND, APP, DETAILS }

/**
 * Adds a restriction to this phone: pick what, then the app and the details,
 * then confirm (it can't be taken back here).
 */
@Composable
fun AddRestrictionScreen(onBack: () -> Unit, viewModel: PhoneLocksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    var kind by remember { mutableStateOf<ChildLockKind?>(null) }
    var step by remember { mutableStateOf(Step.KIND) }
    var app by remember { mutableStateOf<InstalledApp?>(null) }
    var pending by remember { mutableStateOf<ChildLock?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val back: () -> Unit = {
        when (step) {
            Step.KIND -> onBack()
            Step.APP -> step = Step.KIND
            Step.DETAILS -> step = if (kind.needsApp()) Step.APP else Step.KIND
        }
    }
    BackHandler(onBack = back)

    fun choose(k: ChildLockKind) {
        kind = k
        app = null
        if (k == ChildLockKind.INSTALL_ALL) {
            pending = ChildLock(kind = k)
            return
        }
        step = if (k.needsApp()) Step.APP else Step.DETAILS
    }

    fun pickApp(a: InstalledApp) {
        app = a
        val k = kind ?: return
        val lock = ChildLock(kind = k, packageName = a.packageName, appLabel = a.label.ifBlank { a.packageName })
        if (k in NO_DETAILS) pending = lock else step = Step.DETAILS
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .navigationBarsPadding(),
    ) {
        GuardianHeader(title = str(R.string.kx_add_a_restriction), onBack = back)
        when (step) {
            // Which choices are left depends on the protection in force: wait for it.
            Step.KIND -> Loaded(state.protection, placeholder = { LoadingView(label = str(R.string.k_loading)) }) {
                KindList(it, state.locks, ::choose)
            }
            Step.APP -> Loaded(state.apps, placeholder = { LoadingView(label = str(R.string.k_loading_your_apps)) }) {
                AppPicker(it, ::pickApp)
            }
            Step.DETAILS -> when (val k = kind) {
                ChildLockKind.APP_LIMIT -> LimitDetails(app) { minutes ->
                    pending = ChildLock(
                        kind = k,
                        packageName = app?.packageName.orEmpty(),
                        appLabel = app?.label.orEmpty(),
                        dailyLimitMinutes = minutes,
                    )
                }
                ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS, ChildLockKind.QUIET_TIME -> HoursDetails(k, app) { window, name ->
                    pending = ChildLock(
                        kind = k,
                        packageName = app?.packageName.orEmpty(),
                        appLabel = app?.label.orEmpty(),
                        window = window,
                        focusName = name,
                    )
                }
                ChildLockKind.APP_SUPERVISE -> SuperviseDetails(app) { seconds ->
                    pending = ChildLock(
                        kind = k,
                        packageName = app?.packageName.orEmpty(),
                        appLabel = app?.label.orEmpty(),
                        watchEverySeconds = seconds,
                    )
                }
                ChildLockKind.APP_CHECK_PICTURES -> PictureDetails(app) { level, minutes ->
                    pending = ChildLock(
                        kind = k,
                        packageName = app?.packageName.orEmpty(),
                        appLabel = app?.label.orEmpty(),
                        pictureLevel = level,
                        holdMinutes = minutes,
                    )
                }
                ChildLockKind.PROTECTION -> Loaded(state.protection, placeholder = { LoadingView(label = str(R.string.k_loading)) }) {
                    ProtectionDetails(it, state.locks) { p -> pending = ChildLock(kind = k, protection = p) }
                }
                else -> Unit
            }
        }
    }

    pending?.takeIf { ChildLocks.covered(it, state.locks) }?.let { lock ->
        val (title, _) = LockWords.describe(lock)
        val close = { pending = null }
        AppDialog(
            onDismiss = close,
            title = str(R.string.kx_already_on),
            confirmText = str(R.string.kx_ok),
            onConfirm = close,
            dismissText = null,
        ) {
            Text(
                str(R.string.kx_x_is_already_on_this_phone, title),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    pending?.takeIf { !ChildLocks.covered(it, state.locks) }?.let { lock ->
        val (title, detail) = LockWords.describe(lock)
        ConfirmDialog(
            title = str(R.string.kx_x_question, title),
            message = str(R.string.kx_x_period, detail) + "\n\n" + str(R.string.kx_you_cant_undo_this),
            confirmText = if (saving) str(R.string.kx_adding) else str(R.string.kx_add_it),
            destructive = false,
            onDismiss = { if (!saving) pending = null },
            onConfirm = {
                viewModel.add(lock) { problem ->
                    pending = null
                    if (problem == null) onBack() else error = problem
                }
            },
        )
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

/** App restrictions with nothing more to choose once the app is picked. */
private val NO_DETAILS = setOf(
    ChildLockKind.APP_BLOCK, ChildLockKind.INSTALL_BLOCK, ChildLockKind.APP_NO_FLOATING, ChildLockKind.APP_NO_HIDDEN,
)
