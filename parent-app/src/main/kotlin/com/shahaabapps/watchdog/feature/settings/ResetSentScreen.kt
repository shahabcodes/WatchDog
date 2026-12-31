package com.shahaabapps.watchdog.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.watchdog.feature.auth.AuthStage
import com.shahaabapps.watchdog.feature.auth.Envelope
import com.shahaabapps.watchdog.feature.auth.FieldError
import com.shahaabapps.watchdog.feature.auth.ForgotSent
import com.shahaabapps.watchdog.feature.auth.SKY_FORGOT

/**
 * "Check your inbox", after a reset link was asked for in Settings: the same page as after "Forgot
 * password?" at sign-in. [email] is where the link went; sending it again asks for it once more.
 */
@Composable
fun ResetSentScreen(email: String, viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val sending by viewModel.sendingReset.collectAsStateWithLifecycle()
    val problem by viewModel.resetProblem.collectAsStateWithLifecycle()
    BackHandler(onBack = viewModel::clearResetSent)
    LighthouseType {
        AuthStage(
            skyHeight = SKY_FORGOT,
            onBack = viewModel::clearResetSent,
            modifier = modifier,
            centered = true,
            sky = { Envelope(again = sending) },
        ) {
            ForgotSent(email = email, sending = sending, sent = problem == null, onAgain = viewModel::sendPasswordReset)
            problem?.let { FieldError(it) }
        }
    }
}
