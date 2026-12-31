package com.shahaabapps.watchdog.feature.security

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.FieldError
import com.shahaabapps.watchdog.feature.auth.FieldLabel
import com.shahaabapps.watchdog.feature.auth.LhPasswordField
import com.shahaabapps.watchdog.feature.auth.PasswordRules
import com.shahaabapps.watchdog.feature.auth.authSkyBrush
import com.shahaabapps.watchdog.ui.shell.PinnedPage

@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    viewModel: ChangePasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // A right code keeps its page a moment longer, while its tiles spiral into the mark.
    val codePage = remember { CodePageMemory() }
    val farewell = codeFarewell(
        codePage,
        showing = state.step == ChangePasswordStep.CODE,
        accepted = state.step == ChangePasswordStep.DONE,
    )
    if (farewell != null) {
        CodeFarewellPage(farewell, codePage)
        return
    }

    // The six numbers have their own page, with the number keys, like every other place that asks for them.
    if (state.step == ChangePasswordStep.CODE) {
        MfaCodePage(
            state = CodePageState(
                title = str(R.string.p_enter_your_6_digit_code),
                line = str(R.string.p_its_in_your_authenticator_app),
                error = state.error,
                code = state.code,
                busy = state.busy,
            ),
            onBack = onBack,
            onCode = viewModel::onCode,
            onComplete = viewModel::submitCode,
            memory = codePage,
        )
        return
    }

    // Changed: the page goes back to Settings, which says "Password changed" in its note bar.
    val changed = state.step == ChangePasswordStep.DONE
    LaunchedEffect(changed) {
        if (changed) {
            OkToasts.show(str(R.string.p_password_changed))
            onBack()
        }
    }
    // The button can always be pressed: what is missing is then said under its field, and goes at the next key.
    var missing by remember { mutableStateOf<Missing?>(null) }
    var asked by remember { mutableIntStateOf(0) }
    val change: () -> Unit = {
        asked++
        missing = missingIn(state)
        // Nothing is sent that the rule would not take: the check itself is unchanged.
        if (missing == null) viewModel.submit()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
    ) {
        GuardianHeader(title = str(R.string.p_change_password), onBack = onBack)
        // The button stays at the foot of the page, under whatever the fields need.
        PinnedPage(
            bottom = {
                if (!changed) {
                    CupertinoPrimaryButton(
                        text = if (state.busy) str(R.string.p_changing) else str(R.string.p_change_password),
                        onClick = change,
                        enabled = !state.busy,
                    )
                }
            },
        ) {
            if (!changed) {
                ChangeForm(
                    state, viewModel, missing, asked,
                    onTyped = { if (missing == it) missing = null },
                    onDone = { if (!state.busy) change() },
                )
            }
        }
    }
}

/** The field the button found wanting. */
private enum class Missing { CURRENT, NEW, AGAIN }

/** The first thing still missing before the password can be changed, in the order of the fields; null when nothing is. */
private fun missingIn(state: ChangePasswordUiState): Missing? = when {
    state.current.isEmpty() -> Missing.CURRENT
    PasswordRule.problem(state.newPassword) != null -> Missing.NEW
    state.confirm != state.newPassword -> Missing.AGAIN
    else -> null
}

/** The three passwords, each under its name, with the mark between the old one and the new one. */
@Composable
private fun ChangeForm(
    state: ChangePasswordUiState,
    viewModel: ChangePasswordViewModel,
    missing: Missing?,
    asked: Int,
    onTyped: (Missing) -> Unit,
    onDone: () -> Unit,
) {
    // The account said the current password is not the right one: said under that field.
    val wrongCurrent = state.error != null && state.error == str(R.string.p_your_current_password_is_incorrect)
    PasswordPart(
        name = str(R.string.p_current_password),
        value = state.current,
        onChange = { onTyped(Missing.CURRENT); viewModel.onCurrent(it) },
        error = if (missing == Missing.CURRENT) str(R.string.ql_type_your_current_password) else state.error.takeIf { wrongCurrent },
        again = asked,
    )
    BrandBox()
    PasswordPart(
        name = str(R.string.p_new_password),
        value = state.newPassword,
        onChange = { onTyped(Missing.NEW); viewModel.onNew(it) },
        error = if (missing == Missing.NEW) PasswordRule.problem(state.newPassword) else null,
        again = asked,
    )
    PasswordRules(state.newPassword)
    PasswordPart(
        name = str(R.string.p_new_password_again),
        value = state.confirm,
        onChange = { onTyped(Missing.AGAIN); viewModel.onConfirm(it) },
        error = if (missing == Missing.AGAIN) str(R.string.p_passwords_dont_match) else null,
        again = asked,
        // The second one shows a tick once both are the same, in place of "Show".
        matches = state.confirm.isNotEmpty() && state.confirm == state.newPassword,
        onDone = onDone,
    )
    if (!wrongCurrent) state.error?.let { FieldError(it) }
}

/** One password under its [name]; [error] turns the field red, shakes it and is said under it. */
@Composable
private fun PasswordPart(
    name: String,
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    again: Int,
    matches: Boolean? = null,
    onDone: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(name)
        LhPasswordField(
            value = value,
            onValueChange = onChange,
            isError = error != null,
            matches = matches,
            again = again,
            onDone = onDone,
        )
        error?.let { FieldError(it) }
    }
}

/** The Okiddo mark on its blue square, between the old password and the new one. */
@Composable
private fun BrandBox() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 132.dp, height = 120.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(authSkyBrush(dark = false)),
        ) {
            Image(painterResource(R.drawable.ic_okiddo_mark), contentDescription = null, modifier = Modifier.size(84.dp))
        }
    }
}
