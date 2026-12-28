package com.shahaabapps.watchdog.feature.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.OtpInput

@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    viewModel: ChangePasswordViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
    ) {
        GuardianHeader(title = str(R.string.p_change_password), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            when (state.step) {
                ChangePasswordStep.FORM -> {
                    OkField(str(R.string.p_current_password), state.current, viewModel::onCurrent, password = true)
                    OkField(str(
                        R.string.p_new_password,
                    ), state.newPassword, viewModel::onNew, password = true, isError = state.newProblem != null)
                    Text(
                        state.newProblem ?: PasswordRule.HINT,
                        style = OkType.small,
                        color = if (state.newProblem != null) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
                    )
                    OkField(str(
                        R.string.p_new_password_again,
                    ), state.confirm, viewModel::onConfirm, password = true, isError = state.mismatch)
                    if (state.mismatch) {
                        Text(str(R.string.p_passwords_dont_match), style = OkType.small, color = AppTheme.colors.destructive)
                    }
                    state.error?.let {
                        Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                    }
                    CupertinoPrimaryButton(
                        text = if (state.busy) str(R.string.p_changing) else str(R.string.p_change_password),
                        onClick = viewModel::submit,
                        enabled = state.canSubmit,
                    )
                }

                ChangePasswordStep.CODE -> {
                    Text(str(R.string.p_enter_your_6_digit_code), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_its_in_your_authenticator_app),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    OtpInput(
                        value = state.code,
                        onValueChange = viewModel::onCode,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.error?.let {
                        Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                    }
                    CupertinoPrimaryButton(
                        text = str(R.string.p_t_continue),
                        onClick = viewModel::submitCode,
                        enabled = state.code.length == 6 && !state.busy,
                    )
                }

                ChangePasswordStep.DONE -> {
                    Text(str(R.string.p_password_changed), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_use_your_new_password_next_time),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    CupertinoPrimaryButton(text = str(R.string.p_done), onClick = onBack)
                }
            }
        }
    }
}
