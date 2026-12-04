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
import com.shahaabapps.watchdog.ui.OtpInput

/**
 * Two-factor step: shown after a correct password when the account has an
 * authenticator app enrolled. Either the 6-digit code or a backup code.
 */
@Composable
internal fun ColumnScope.MfaStep(state: AuthUiState, viewModel: AuthViewModel) {
    if (state.useBackupCode) {
        FieldLabel("Backup code")
        Text(
            "Lost your authenticator? Enter one of the backup codes you saved. Two-factor will be turned off so you can set it up again.",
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
        FieldLabel("Verification code")
        Text(
            "Enter the 6-digit code from your authenticator app.",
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
    GoldButton(
        text = if (state.useBackupCode) "Sign in with backup code" else "Verify",
        enabled = !state.isSubmitting && mfaCodeReady(state.useBackupCode, state.backupCode, state.mfaCode),
        loading = state.isSubmitting,
        onClick = viewModel::submitMfa,
    )
    Text(
        if (state.useBackupCode) "Use my authenticator instead" else "Lost your authenticator? Use a backup code",
        color = NAVY,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.align(Alignment.CenterHorizontally).clickable { viewModel.toggleBackupCode() },
    )
    Text(
        "Use a different account",
        color = NAVY,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.align(Alignment.CenterHorizontally).clickable { viewModel.cancelMfa() },
    )
}
