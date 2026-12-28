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
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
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
        GuardianHeader(title = "Change password", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            when (state.step) {
                ChangePasswordStep.FORM -> {
                    OkField("Current password", state.current, viewModel::onCurrent, password = true)
                    OkField("New password", state.newPassword, viewModel::onNew, password = true, isError = state.newProblem != null)
                    Text(
                        state.newProblem ?: PasswordRule.HINT,
                        style = OkType.small,
                        color = if (state.newProblem != null) AppTheme.colors.destructive else AppTheme.colors.secondaryLabel,
                    )
                    OkField("New password again", state.confirm, viewModel::onConfirm, password = true, isError = state.mismatch)
                    if (state.mismatch) {
                        Text("Passwords don't match", style = OkType.small, color = AppTheme.colors.destructive)
                    }
                    state.error?.let {
                        Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                    }
                    CupertinoPrimaryButton(
                        text = if (state.busy) "Changing…" else "Change password",
                        onClick = viewModel::submit,
                        enabled = state.canSubmit,
                    )
                }

                ChangePasswordStep.CODE -> {
                    Text("Enter your 6-digit code", style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "It's in your authenticator app.",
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
                        text = "Continue",
                        onClick = viewModel::submitCode,
                        enabled = state.code.length == 6 && !state.busy,
                    )
                }

                ChangePasswordStep.DONE -> {
                    Text("Password changed", style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "Use your new password next time you sign in, on any phone.",
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    CupertinoPrimaryButton(text = "Done", onClick = onBack)
                }
            }
        }
    }
}
