package com.shahaabapps.shield.enforcement

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.PowerManager
import com.shahaabapps.core.common.Diag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * "Check pictures" (AppRule.checkPictures): while such an app is in front and the
 * screen is on and unlocked, looks at the screen every [TICK_MS] with
 * [PictureClassifier] and reports a hit when it shows an explicit picture. The
 * screenshots never leave memory: they are scored and dropped. Apps that hide
 * their screen (secure windows: DRM video, incognito tabs) can't be checked.
 */
internal class PictureChecker(
    private val context: Context,
    private val scope: CoroutineScope,
    /** The app in front (last window change), or null. */
    private val front: () -> String?,
    /** Whether [pkg] is to be checked and is really the app on screen now. */
    private val enabledFor: (pkg: String) -> Boolean,
    /** The screen as a bitmap, or null (hidden = a secure window); called on any thread. */
    private val grab: (onError: (String) -> Unit, onResult: (bitmap: Bitmap?, hidden: Boolean) -> Unit) -> Unit,
    private val classifier: PictureClassifier,
    private val limits: (pkg: String) -> PictureStreak.Limits = { PictureStreak.Limits() },
    /** An explicit picture is on screen in [pkg]. Main thread. */
    private val onHit: (pkg: String) -> Unit,
) {
    private var job: Job? = null
    private val busy = AtomicBoolean(false)
    private val streak = PictureStreak()

    fun start() {
        job?.cancel()
        job = scope.launch(Dispatchers.Main) { loop() }
    }

    fun stop() {
        job?.cancel()
        classifier.close()
    }

    private suspend fun CoroutineScope.loop() {
        while (isActive) {
            val pkg = front()?.takeIf { screenInUse() && runCatching { enabledFor(it) }.getOrDefault(false) }
            if (pkg == null) {
                streak.reset()
                // Nothing to check: give the model's memory back.
                if (!busy.get()) classifier.close()
                delay(IDLE_TICK_MS)
                continue
            }
            if (busy.compareAndSet(false, true)) look(pkg)
            // A first suspicious frame is looked at again quickly.
            delay(if (streak.suspecting) RECHECK_MS else TICK_MS)
        }
    }

    private fun look(pkg: String) {
        grab({ PictureDebug.note(context, "no frame: $it"); busy.set(false) }) { bitmap, hidden ->
            // On the screenshot thread: score, drop the picture, then decide on main.
            val score = bitmap?.let { b -> classifier.score(b).also { b.recycle() } }
            PictureDebug.note(context, "score=$score hidden=$hidden")
            scope.launch(Dispatchers.Main) {
                busy.set(false)
                if (score == null || front() != pkg || !runCatching { enabledFor(pkg) }.getOrDefault(false)) return@launch
                if (streak.onScore(pkg, score, limits(pkg))) {
                    // The app is not named: which apps a child uses is end-to-end encrypted.
                    Diag.info("pictures", "explicit picture on screen, score=${(score * PERCENT).toInt()}")
                    streak.reset()
                    PictureDebug.note(context, "hit")
                    onHit(pkg)
                }
            }
        }
    }

    private fun screenInUse(): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return power?.isInteractive == true && keyguard?.isKeyguardLocked != true
    }

    private companion object {
        const val IDLE_TICK_MS = 2_000L
        const val TICK_MS = 1_500L
        const val RECHECK_MS = 500L
        const val PERCENT = 100
    }
}

/**
 * Apps "Check pictures" just closed, with when each may open again: reopening at
 * once would show the same picture. Kept for the process, not the service, which
 * Android may restart in between.
 */
internal object PictureHolds {
    @Volatile private var until: Map<String, Long> = emptyMap()

    /** Keeps [pkg] closed until [untilElapsedMs] (elapsed-realtime millis). */
    fun hold(pkg: String, untilElapsedMs: Long, nowElapsedMs: Long) {
        until = until.filterValues { it > nowElapsedMs } + (pkg to untilElapsedMs)
    }

    fun any(): Boolean = until.isNotEmpty()

    fun held(pkg: String, nowElapsedMs: Long): Boolean = remainingMs(pkg, nowElapsedMs) > 0

    /** How much longer [pkg] stays closed; 0 when it isn't held. */
    fun remainingMs(pkg: String, nowElapsedMs: Long): Long = ((until[pkg] ?: 0L) - nowElapsedMs).coerceAtLeast(0)

    fun clear() {
        until = emptyMap()
    }
}

/**
 * When scores add up to a hit: one frame the model is sure about, or [Limits.needed]
 * frames in a row over the threshold in the same app (one odd frame is not enough).
 */
internal class PictureStreak {
    data class Limits(val threshold: Float = THRESHOLD, val sure: Float = SURE, val needed: Int = NEEDED)

    private var pkg: String? = null
    private var hits = 0

    /** A frame was over the threshold and the next one decides. */
    val suspecting: Boolean get() = hits > 0

    fun reset() {
        pkg = null
        hits = 0
    }

    /** Takes one frame's [score] for [app]; true when it is a hit. */
    fun onScore(app: String, score: Float, limits: Limits = Limits()): Boolean {
        if (app != pkg) {
            pkg = app
            hits = 0
        }
        if (score < limits.threshold) {
            hits = 0
            return false
        }
        hits++
        return score >= limits.sure || hits >= limits.needed
    }

    companion object {
        const val THRESHOLD = 0.8f
        const val SURE = 0.97f
        const val NEEDED = 2

        /** The limits for each level of AppRule.pictureLevel: explicit only, suggestive too, strictest. */
        private val LEVELS = listOf(Limits(), Limits(threshold = 0.6f, sure = 0.9f), Limits(threshold = 0.4f, sure = 0.75f))

        fun limitsFor(level: Int): Limits = LEVELS[level.coerceIn(0, LEVELS.lastIndex)]
    }
}
