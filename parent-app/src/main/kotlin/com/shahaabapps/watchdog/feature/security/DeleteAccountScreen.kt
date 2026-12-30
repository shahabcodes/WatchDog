package com.shahaabapps.watchdog.feature.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.OtpInput
import com.shahaabapps.watchdog.ui.shell.FamilyFactRow
import com.shahaabapps.watchdog.ui.shell.FamilyGroup
import com.shahaabapps.watchdog.ui.shell.PinnedPage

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
        if (state.step == DeleteAccountStep.FORM) {
            // The red button stays at the foot of the page, under the fields.
            PinnedPage(
                bottom = {
                    OkDangerButton(
                        text = if (state.busy) str(R.string.p_deleting) else str(R.string.p_delete_my_account),
                        onClick = viewModel::submit,
                        enabled = state.canSubmit,
                    )
                },
            ) {
                Text(
                    str(R.string.p_this_cant_be_undone),
                    style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    str(R.string.px_your_account_your_sign_in_and),
                    style = OkType.body,
                    color = AppTheme.colors.secondaryLabel,
                )
                // What happens to each child, said once for each case.
                FamilyGroup {
                    FamilyFactRow(
                        OkIcons.User, str(R.string.px_children_only_you_look_after), str(R.string.px_deleted_too_with_rules_history),
                    )
                    FamilyFactRow(
                        OkIcons.Users, str(R.string.px_children_another_parent_also), str(R.string.px_they_stay_with_that_parent),
                    )
                }
                OkField(str(R.string.p_your_password), state.password, viewModel::onPassword, password = true)
                OkField(str(R.string.p_type_x_to_confirm, DeleteAccount.WORD), state.typed, viewModel::onTyped)
                state.error?.let {
                    Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                }
            }
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.step) {
                DeleteAccountStep.FORM -> Unit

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
                        // A code that was not taken shakes and empties its boxes: the next number starts a new one.
                        wrong = state.error != null,
                    )
                    state.error?.let {
                        Text(it, style = OkType.body, color = AppTheme.colors.destructive)
                    }
                    OkDangerButton(
                        text = if (state.busy) str(R.string.p_deleting) else str(R.string.p_delete_my_account),
                        onClick = viewModel::submitCode,
                        // The boxes of a code that was not taken are empty again: a new one is typed first.
                        enabled = state.code.length == 6 && !state.busy && state.error == null,
                    )
                }
            }
        }
    }
}
