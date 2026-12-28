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
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.OtpInput

@Composable
fun DeleteAccountScreen(
    onBack: () -> Unit,
    viewModel: DeleteAccountViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
    ) {
        GuardianHeader(title = str(R.string.p_delete_account), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            when (state.step) {
                DeleteAccountStep.FORM -> {
                    Text(str(R.string.p_this_cant_be_undone), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_your_account_your_sign_in_and),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    OkField(str(R.string.p_your_password), state.password, viewModel::onPassword, password = true)
                    OkField(str(R.string.p_type_x_to_confirm, DeleteAccount.WORD), state.typed, viewModel::onTyped)
                    state.error?.let {
                        Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                    }
                    OkDangerButton(
                        text = if (state.busy) str(R.string.p_deleting) else str(R.string.p_delete_my_account),
                        onClick = viewModel::submit,
                        enabled = state.canSubmit,
                    )
                }

                DeleteAccountStep.CODE -> {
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
                    OkDangerButton(
                        text = if (state.busy) str(R.string.p_deleting) else str(R.string.p_delete_my_account),
                        onClick = viewModel::submitCode,
                        enabled = state.code.length == 6 && !state.busy,
                    )
                }
            }
        }
    }
}
