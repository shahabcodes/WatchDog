package com.shahaabapps.watchdog.feature.security

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.OtpInput
import com.shahaabapps.watchdog.util.SecureScreen

@Composable
fun MfaScreen(
    onBack: () -> Unit,
    viewModel: MfaViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // QR codes, setup keys and backup codes: keep them out of screenshots/Recents.
    SecureScreen()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground),
    ) {
        GuardianHeader(title = str(R.string.p_two_factor_authentication), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            when (state.step) {
                MfaStep.OVERVIEW -> {
                    CupertinoCard {
                        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = if (state.enrolled) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
                                )
                                Text(
                                    if (state.enrolled) str(R.string.p_on_2) else str(R.string.p_off_2),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                if (state.enrolled)
                                    str(R.string.p_your_account_asks_for_a_code_from)
                                else
                                    str(R.string.p_add_a_second_step_at_sign_in_using),
                                style = OkType.body,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                    }
                    state.info?.let { InfoText(it) }
                    state.error?.let { ErrorText(it) }
                    if (state.enrolled) {
                        BackupCodesCard(state.codeStatus, onRegenerate = viewModel::startRegenerate)
                        Text(
                            str(R.string.p_turn_off_two_factor_authentication),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppTheme.colors.destructive,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth().clickable(onClick = viewModel::startDisable).padding(Spacing.sm),
                        )
                    } else {
                        CupertinoPrimaryButton(text = str(R.string.p_turn_on), onClick = viewModel::startEnable)
                    }
                }

                MfaStep.VERIFY_EMAIL -> {
                    Text(str(R.string.p_verify_your_email_first), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "Two-factor needs a verified email. We'll send a link to ${state.email.ifBlank { "your email" }} — tap it, then " +
                            "come back and press \"I've verified\".",
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    state.info?.let { InfoText(it) }
                    state.error?.let { ErrorText(it) }
                    CupertinoPrimaryButton(
                        text = if (state.verificationSent) str(
                            R.string.p_resend_verification_email,
                        ) else str(R.string.p_send_verification_email),
                        onClick = viewModel::sendVerificationEmail,
                        enabled = !state.busy,
                    )
                    if (state.verificationSent) {
                        CupertinoPrimaryButton(
                            text = str(R.string.p_ive_verified_continue),
                            onClick = viewModel::checkedVerification,
                            enabled = !state.busy,
                        )
                    }
                    CancelLink(viewModel::cancel)
                }

                MfaStep.REAUTH -> {
                    Text(str(R.string.p_confirm_your_password), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_for_your_security_re_enter_your),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    OkField(str(R.string.p_password), state.password, viewModel::onPassword, password = true)
                    state.error?.let { ErrorText(it) }
                    CupertinoPrimaryButton(
                        text = str(R.string.p_t_continue),
                        onClick = viewModel::submitReauth,
                        enabled = state.password.isNotEmpty() && !state.busy,
                    )
                    CancelLink(viewModel::cancel)
                }

                MfaStep.REAUTH_CODE -> {
                    if (state.useBackupCode) {
                        Text(str(R.string.p_use_a_backup_code), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            str(R.string.p_lost_your_authenticator_enter_one_2),
                            style = OkType.body,
                            color = AppTheme.colors.secondaryLabel,
                        )
                        OutlinedTextField(
                            value = state.backupCode,
                            onValueChange = viewModel::onBackupCode,
                            singleLine = true,
                            label = { Text(str(R.string.p_backup_code)) },
                            placeholder = { Text("XXXXX-XXXXX") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                capitalization = KeyboardCapitalization.Characters,
                                autoCorrectEnabled = false,
                            ),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        state.error?.let { ErrorText(it) }
                        CupertinoPrimaryButton(
                            text = str(R.string.p_turn_off_two_factor),
                            onClick = viewModel::submitReauthCode,
                            enabled = state.backupCode.isNotBlank() && !state.busy,
                        )
                        TextLink(str(R.string.p_use_my_authenticator_instead), viewModel::toggleBackupCode)
                    } else {
                        Text(str(
                            R.string.p_enter_your_6_digit_code,
                        ), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            str(R.string.p_enter_the_6_digit_code_from_your),
                            style = OkType.body,
                            color = AppTheme.colors.secondaryLabel,
                        )
                        OtpInput(
                            value = state.code,
                            onValueChange = viewModel::onCode,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        state.error?.let { ErrorText(it) }
                        CupertinoPrimaryButton(
                            text = str(R.string.p_t_continue),
                            onClick = viewModel::submitReauthCode,
                            enabled = state.code.length == 6 && !state.busy,
                        )
                        TextLink(str(R.string.p_lost_your_authenticator_use_a), viewModel::toggleBackupCode)
                    }
                    CancelLink(viewModel::cancel)
                }

                MfaStep.CODES -> {
                    val allCodes = state.backupCodes.joinToString("\n")
                    Text(str(R.string.p_save_your_backup_codes), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_if_you_lose_your_phone_each_code),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    CupertinoCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            state.backupCodes.chunked(2).forEach { pair ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    pair.forEach { c ->
                                        Text(
                                            c,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                        TextLink(str(R.string.p_copy_all)) {
                            com.shahaabapps.watchdog.util.copySensitive(context, str(R.string.p_backup_codes), allCodes)
                            Toast.makeText(context, str(R.string.p_backup_codes_copied), Toast.LENGTH_SHORT).show()
                        }
                        TextLink(str(R.string.p_share_save)) {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Okiddo backup codes")
                                putExtra(Intent.EXTRA_TEXT, "Okiddo two-factor backup codes (each works once):\n\n$allCodes")
                            }
                            context.startActivity(Intent.createChooser(send, str(R.string.p_save_backup_codes)))
                        }
                    }
                    CupertinoPrimaryButton(text = str(R.string.p_ive_saved_them), onClick = viewModel::doneWithCodes)
                }

                MfaStep.ENROLL -> {
                    Text(str(R.string.p_scan_this_code), style = OkType.sheetTitle, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        str(R.string.p_open_google_authenticator_add),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    state.enrollment?.let { enr ->
                        CupertinoCard {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                            ) {
                                QrImage(content = enr.otpauthUrl, modifier = Modifier.size(220.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AppTheme.colors.groupedBackground)
                                        .clickable { com.shahaabapps.watchdog.util.copySensitive(context, str(
                                            R.string.p_t_2fa_key,
                                        ), enr.sharedKey) }
                                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                                ) {
                                    Text(
                                        enr.sharedKey,
                                        style = OkType.body,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = str(R.string.p_copy_key),
                                        tint = AppTheme.colors.accent,
                                        modifier = Modifier.padding(start = Spacing.sm).size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    Text(str(R.string.p_enter_the_6_digit_code), style = OkType.body, color = AppTheme.colors.secondaryLabel)
                    OtpInput(
                        value = state.code,
                        onValueChange = viewModel::onCode,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.error?.let { ErrorText(it) }
                    CupertinoPrimaryButton(
                        text = str(R.string.p_verify_turn_on),
                        onClick = viewModel::confirmEnroll,
                        enabled = state.code.length == 6 && !state.busy,
                    )
                    CancelLink(viewModel::cancel)
                }
            }
        }
    }
}
