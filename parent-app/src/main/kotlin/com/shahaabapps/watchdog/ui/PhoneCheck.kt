package com.shahaabapps.watchdog.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** Whether this phone has a screen lock at all: a fingerprint or a face always comes with one. */
internal fun hasScreenLock(context: Context): Boolean =
    context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

/**
 * Asks the phone who is holding it: fingerprint or face, with the screen lock's PIN, pattern or password
 * as the other way in. Okiddo never sees any of them, only whether the phone said yes. Call the returned
 * function to ask; [onAnswer] hears true only when the phone is sure.
 */
@Composable
internal fun rememberPhoneCheck(title: String, onAnswer: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val answer by rememberUpdatedState<(Boolean) -> Unit> {
        AppLock.asking = false
        onAnswer(it)
    }
    val cancel = remember { CancellationSignal() }
    DisposableEffect(Unit) {
        onDispose {
            cancel.cancel()
            AppLock.asking = false
        }
    }
    val page = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        answer(it.resultCode == Activity.RESULT_OK)
    }
    val why = str(R.string.al_use_what_unlocks_this_phone)
    return ask@{
        if (AppLock.asking) return@ask
        AppLock.asking = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { askWithPrompt(context, title, why, cancel) { answer(it) } }.onFailure { answer(false) }
        } else {
            // Before Android 11 the phone's own page asks, with the fingerprint on it where there is one.
            @Suppress("DEPRECATION")
            val intent = context.getSystemService(KeyguardManager::class.java)?.createConfirmDeviceCredentialIntent(title, why)
            if (intent != null) page.launch(intent) else answer(false)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun askWithPrompt(context: Context, title: String, why: String, cancel: CancellationSignal, onAnswer: (Boolean) -> Unit) {
    BiometricPrompt.Builder(context)
        .setTitle(title)
        .setSubtitle(why)
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .setConfirmationRequired(false)
        .build()
        .authenticate(
            cancel,
            context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onAnswer(true)

                // Cancelled, locked out, nothing set up. One wrong finger is not an error: the prompt stays.
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = onAnswer(false)
            },
        )
}
