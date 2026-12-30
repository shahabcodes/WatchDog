package com.shahaabapps.shield.enforcement

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.shahaabapps.core.common.datastore.ThemePreferences
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseType
import com.shahaabapps.core.ui.theme.ThemeMode
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.KidFace
import com.shahaabapps.shield.feature.kid.KidPicture
import com.shahaabapps.shield.ui.SystemBarIcons
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Full-screen block overlay shown when a ruled app is opened and must be blocked. */
@AndroidEntryPoint
class BlockActivity : ComponentActivity() {
    // The language chosen in Settings, and its reading direction; nothing else about the screen changes.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppText.wrap(newBase))
    }

    @Inject lateinit var requestRepository: RequestRepository
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var themePreferences: ThemePreferences

    /** When the parent last answered "Not now" while this screen was up (0 = not yet). */
    private var notNowAt by mutableLongStateOf(0L)

    /** The ask for this screen that is waiting for the parent, if any (so it can be cancelled). */
    private var waitingId by mutableStateOf<String?>(null)

    /** When that waiting ask was sent, by this phone's clock (0 = none, or not known yet). For the sent card's words. */
    private var waitingSince by mutableLongStateOf(0L)

    /**
     * When a parent last said "Not now" to an ask about this page, even before the page came up (0 = never).
     * Only ever used to leave the ask buttons out for an hour.
     */
    private var askDeniedAt by mutableLongStateOf(0L)

    /** Trusted time and this phone's own clock, read again every [TICK_MS] so the hour and "1 min ago" move on. */
    private var trustedNow by mutableLongStateOf(0L)
    private var phoneNow by mutableLongStateOf(0L)

    /**
     * A parent's yes for this page, shown for [SAID_YES_MS] before the page closes as it always has after one.
     * Null until the page's own check counts an approval. Only for the words: it opens and closes nothing.
     */
    private var saidYes by mutableStateOf<SaidYes?>(null)

    /** Apps the child can open instead; empty until read, and when there are none. */
    private var stillOpen by mutableStateOf<List<OpenApp>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = intent.getStringExtra(EXTRA_APP_LABEL) ?: str(R.string.kw_this_app)
        val pkg = intent.getStringExtra(EXTRA_APP_PACKAGE) ?: ""
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "It's off-limits right now."
        val variant = variantFor(reason)
        readClocks()
        val second = secondAskFor(variant, pkg, reason)?.let { spec ->
            SecondAsk(spec.title, spec.subtitle) {
                send(TimeRequest(kind = spec.kind, appPackage = pkg, appLabel = label))
            }
        }

        // Only a picture: the character the child chose on this phone. Anything wrong with it shows the plain icon.
        val childKey = authRepository.currentUserIdOrNull()
        val character = childKey?.let { runCatching { KidPicture.character(this, it) }.getOrNull() }

        setContent {
            val themeName by themePreferences.themeModeName.collectAsState(initial = ThemeMode.SYSTEM.name)
            val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)
            AppTheme(themeMode = themeMode) {
                LighthouseType {
                    // The closed screen is light paper in either appearance; only bedtime is night-blue.
                    val bedtime = variant == BlockVariant.BEDTIME
                    SystemBarIcons(lightBackground = !bedtime)
                    BlockContent(
                        variant = variant,
                        label = label,
                        reason = reason,
                        notNowAt = notNowAt,
                        // Nothing to ask for after a picture: the app opens again by itself.
                        canAsk = !isPictureBlock(reason),
                        // An hour without ask buttons after "Not now", by trusted time.
                        askHeld = askAgainHeld(askDeniedAt, trustedNow),
                        sentAgo = sentAgo(waitingSince, phoneNow),
                        onAsk = { askRequestFor(variant, pkg, label, reason)?.let(::send) },
                        waitingAsk = waitingId != null,
                        onCancel = waitingId?.let { id -> { cancel(id) } },
                        second = second,
                        onDismiss = ::goHome,
                        stillOpen = stillOpen,
                        appPackage = pkg,
                        saidYes = saidYes,
                        face = if (childKey != null && character != null) {
                            { KidFace(childKey, character) }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        watchAnswers(pkg, variant, intent.getLongExtra(EXTRA_RULE_UPDATED_AT, 0L))
        watchClocks()
        // Read off the main thread, after the screen is up: the closed screen never waits for it.
        lifecycleScope.launch {
            stillOpen = withContext(Dispatchers.Default) { runCatching { StillOpen.source?.invoke(pkg) }.getOrNull().orEmpty() }
        }
    }

    /**
     * If the parent approves while this screen is up, say so for a moment, then dismiss it and
     * reopen the app — no need for the child to back out and relaunch.
     */
    private fun watchAnswers(pkg: String, variant: BlockVariant, ruleUpdatedAt: Long) {
        val childId = authRepository.currentUserIdOrNull() ?: return
        val bedtime = variant == BlockVariant.BEDTIME
        // A quiet time the child set is not a stay-up matter: an answer about staying up is not about its page.
        val stayUp = variant != BlockVariant.QUIET
        // The parent's phone stamps its answer with its own clock: compare with
        // trusted time (not this phone's, which may run fast), with some slack.
        val shownAt = TrustedClock.now() - CLOCK_SLACK_MS
        lifecycleScope.launch {
            requestRepository.observe(childId, RECENT_REQUESTS).collectLatest { reqs ->
                val now = TrustedClock.now()
                if (approvedForBlockScreen(reqs, pkg, shownAt, now, ruleUpdatedAt, stayUp)) {
                    val grant = yesForBlockScreen(reqs, pkg, shownAt, now, ruleUpdatedAt, stayUp)
                    sayYesThenOpen(pkg, saidYesWords(grant, intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()))
                }
                // "Not now": say so here and let the child ask again later.
                lastDeniedForBlockScreen(reqs, pkg, shownAt, stayUp)?.let { if (it > notNowAt) notNowAt = it }
                askDeniedAt = notNowForAskAgain(reqs, pkg, bedtime)
                val waiting = waitingForBlockScreen(reqs, pkg, bedtime)
                waitingId = waiting?.id
                waitingSince = waiting?.createdAtMillis ?: 0L
                readClocks()
            }
        }
    }

    /** Keeps the page's two clocks moving while it is up. */
    private fun watchClocks() {
        lifecycleScope.launch {
            while (isActive) {
                delay(TICK_MS)
                readClocks()
            }
        }
    }

    private fun readClocks() {
        trustedNow = TrustedClock.now()
        phoneNow = System.currentTimeMillis()
    }

    /**
     * The approval the page's check counted: the page says yes for [SAID_YES_MS], then opens the app and closes
     * exactly as it did at once before. Only the first approval starts it. Nothing opens while the yes is up,
     * and nothing at all if the child has left for the home screen meanwhile.
     */
    private fun sayYesThenOpen(pkg: String, yes: SaidYes) {
        if (saidYes != null) return
        saidYes = yes
        lifecycleScope.launch {
            delay(SAID_YES_MS)
            if (!isFinishing) openAppAndFinish(pkg)
        }
    }

    /** Relaunch the just-approved app (the grant is now active) and close the block. */
    private fun openAppAndFinish(pkg: String) {
        val launch = pkg.takeIf { it.isNotBlank() }?.let { packageManager.getLaunchIntentForPackage(it) }
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(launch) }
        }
        finishAndRemoveTask()
    }

    private fun send(request: TimeRequest) {
        val childId = authRepository.currentUserIdOrNull() ?: return
        lifecycleScope.launch { runCatching { requestRepository.create(childId, request) } }
    }

    private fun cancel(requestId: String) {
        val childId = authRepository.currentUserIdOrNull() ?: return
        waitingId = null
        lifecycleScope.launch { runCatching { requestRepository.cancel(childId, requestId) } }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finishAndRemoveTask()
    }

    // Deliberate: Back must not reveal the blocked app underneath, so it goes home
    // instead of letting the default handling finish this screen.
    @SuppressLint("MissingSuperCall")
    override fun onBackPressed() = goHome()

    companion object {
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_APP_PACKAGE = "extra_app_package"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_RULE_UPDATED_AT = "extra_rule_updated_at"

        /** How many of the latest requests to watch for an answer to this screen's ask. */
        private const val RECENT_REQUESTS = 20L
        private const val CLOCK_SLACK_MS = 60_000L

        /** How often the page reads the time again. */
        private const val TICK_MS = 15_000L
    }
}
