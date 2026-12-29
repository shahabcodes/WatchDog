package com.shahaabapps.shield.install

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * "Ask to allow it" on the install-blocked notification: asks the parent to allow
 * the app. Once they do, the install guard lets it open.
 */
@AndroidEntryPoint
class InstallAskReceiver : BroadcastReceiver() {

    @Inject lateinit var requestRepository: RequestRepository
    @Inject lateinit var authRepository: AuthRepository

    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_PACKAGE)?.takeIf { it.isNotBlank() } ?: return
        val label = intent.getStringExtra(EXTRA_LABEL)?.take(MAX_LABEL_CHARS)?.ifBlank { null } ?: pkg
        val childId = authRepository.currentUserIdOrNull() ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Offline, the write waits in Firestore's queue and goes out later:
                // a timeout still counts as asked.
                val result = runCatching {
                    withTimeoutOrNull(SEND_TIMEOUT_MS) {
                        requestRepository.create(
                            childId,
                            TimeRequest(kind = RequestKind.ALLOW_INSTALL, appPackage = pkg, appLabel = label),
                        )
                    }
                }
                val sent = result.isSuccess && result.getOrNull() !is AppResult.Failure
                InstallNotices.post(
                    context, pkg,
                    InstallNotices.builder(context)
                        .setContentTitle(if (sent) str(R.string.kx_asked_your_parent) else str(R.string.kx_couldnt_ask_your_parent))
                        .setContentText(
                            if (sent) str(R.string.kx_youll_get_a_notification_if_they_allow_x, label)
                            else str(R.string.kx_check_your_connection_and_try_again),
                        ),
                )
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "pkg"
        const val EXTRA_LABEL = "label"
        private const val MAX_LABEL_CHARS = 100

        /** Offline, the write waits in Firestore's queue: stop waiting after this. */
        private const val SEND_TIMEOUT_MS = 8_000L
    }
}
