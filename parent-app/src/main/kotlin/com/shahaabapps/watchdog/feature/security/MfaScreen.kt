package com.shahaabapps.watchdog.feature.security

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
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
        GuardianHeader(title = str(R.string.px_two_step_sign_in), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.step) {
                MfaStep.OVERVIEW -> {
                    StepTitle(str(if (state.enrolled) R.string.px_two_step_sign_in_is_on else R.string.px_add_a_second_key))
                    Text(
                        str(if (state.enrolled) R.string.px_after_your_password_okiddo_asks else R.string.px_your_password_is_the_first),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    state.info?.let { InfoText(it) }
                    state.error?.let { ErrorText(it) }
                    if (state.enrolled) {
                        BackupCodesCard(state.codeStatus)
                        OkSoftButton(str(R.string.p_get_new_backup_codes), viewModel::startRegenerate)
                        Text(
                            str(R.string.px_turn_it_off),
                            style = OkType.button.copy(fontSize = 17.sp),
                            color = AppTheme.colors.destructive,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(Shapes.secondButton)
                                .clickable(role = Role.Button, onClick = viewModel::startDisable)
                                .heightIn(min = 48.dp)
                                .wrapContentHeight(),
                        )
                    } else {
                        CupertinoPrimaryButton(text = str(R.string.px_turn_it_on), onClick = viewModel::startEnable)
                    }
                }

                MfaStep.VERIFY_EMAIL -> {
                    StepTitle(str(R.string.p_verify_your_email_first))
                    Text(
                        str(R.string.pa_two_factor_needs_a_verified_email, state.email.ifBlank { str(R.string.pa_your_email) }),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    state.info?.let { InfoText(it) }
                    state.error?.let { ErrorText(it) }
                    if (state.verificationSent) {
                        // Once the link is sent, "I've verified" is the main thing to press and sending again the quiet one.
                        CupertinoPrimaryButton(
                            text = str(R.string.px_ive_verified_it),
                            onClick = viewModel::checkedVerification,
                            enabled = !state.busy,
                        )
                        OkSoftButton(str(R.string.px_send_the_link_again), viewModel::sendVerificationEmail, enabled = !state.busy)
                    } else {
                        CupertinoPrimaryButton(
                            text = str(R.string.p_send_verification_email),
                            onClick = viewModel::sendVerificationEmail,
                            enabled = !state.busy,
                        )
                    }
                    CancelLink(viewModel::cancel)
                }

                MfaStep.REAUTH -> {
                    StepTitle(str(R.string.p_confirm_your_password))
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
                        StepTitle(str(R.string.p_use_a_backup_code))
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
                            shape = Shapes.field,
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
                        StepTitle(str(R.string.p_enter_your_6_digit_code))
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
                    StepTitle(str(R.string.p_save_your_backup_codes))
                    Text(
                        str(R.string.px_each_one_signs_you_in_once),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        state.backupCodes.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { c -> BackupCodeChip(c, Modifier.weight(1f)) }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OkSoftButton(
                            str(R.string.p_copy_all),
                            {
                                com.shahaabapps.watchdog.util.copySensitive(context, str(R.string.p_backup_codes), allCodes)
                                Toast.makeText(context, str(R.string.p_backup_codes_copied), Toast.LENGTH_SHORT).show()
                            },
                            Modifier.weight(1f),
                        )
                        OkSoftButton(
                            str(R.string.p_share_save),
                            {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, str(R.string.pa_okiddo_backup_codes))
                                    putExtra(Intent.EXTRA_TEXT, str(R.string.pa_okiddo_two_factor_backup_codes) + "\n\n$allCodes")
                                }
                                context.startActivity(Intent.createChooser(send, str(R.string.p_save_backup_codes)))
                            },
                            Modifier.weight(1f),
                        )
                    }
                    CupertinoPrimaryButton(text = str(R.string.p_ive_saved_them), onClick = viewModel::doneWithCodes)
                }

                MfaStep.ENROLL -> {
                    StepTitle(str(R.string.p_scan_this_code))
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

/** The name of a step, as the page's heading. */
@Composable
private fun StepTitle(text: String) {
    Text(
        text,
        style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
}

/** One backup code in its own box, so ten of them read as ten. */
@Composable
private fun BackupCodeChip(code: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(AppTheme.colors.card)
            .border(1.5.dp, AppTheme.colors.strongLine, shape),
    ) {
        Text(
            code,
            style = OkType.label.copy(fontSize = 15.5.sp, lineHeight = 16.sp),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}
