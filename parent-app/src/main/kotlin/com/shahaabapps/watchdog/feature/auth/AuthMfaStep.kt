package com.shahaabapps.watchdog.feature.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.OtpInput

/**
 * Two-factor step: shown after a correct password when the account has an
 * authenticator app enrolled. Either the 6-digit code or a backup code.
 */
@Composable
internal fun ColumnScope.MfaStep(state: AuthUiState, viewModel: AuthViewModel) {
    if (state.useBackupCode) {
        FieldLabel(str(R.string.p_backup_code))
        Text(
            str(R.string.p_lost_your_authenticator_enter_one),
            color = LABEL,
            fontSize = 14.sp,
        )
        LhField(
            value = state.backupCode,
            onValueChange = viewModel::onBackupCodeChange,
            placeholder = "XXXXX-XXXXX",
            keyboardType = KeyboardType.Ascii,
        )
    } else {
        FieldLabel(str(R.string.p_verification_code))
        Text(
            str(R.string.p_enter_the_6_digit_code_from_your),
            color = LABEL,
            fontSize = 14.sp,
        )
        OtpInput(
            value = state.mfaCode,
            onValueChange = viewModel::onMfaCodeChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    state.errorMessage?.let {
        Text(it, color = Color(0xFFC1362B), fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    AuthButton(
        text = if (state.useBackupCode) str(R.string.p_sign_in_with_backup_code) else str(R.string.p_verify),
        enabled = !state.isSubmitting && mfaCodeReady(state.useBackupCode, state.backupCode, state.mfaCode),
        loading = state.isSubmitting,
        onClick = viewModel::submitMfa,
    )
    Text(
        if (state.useBackupCode) str(R.string.p_use_my_authenticator_instead) else str(R.string.p_lost_your_authenticator_use_a),
        color = NAVY,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.align(Alignment.CenterHorizontally).clickable { viewModel.toggleBackupCode() },
    )
    Text(
        str(R.string.p_use_a_different_account),
        color = NAVY,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.align(Alignment.CenterHorizontally).clickable { viewModel.cancelMfa() },
    )
}
