package com.shahaabapps.shield.enforcement

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.PowerManager
import android.os.SystemClock
import com.shahaabapps.core.common.Diag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * "Check pictures" (AppRule.checkPictures): while such an app is in front and the
 * screen is on and unlocked, looks at the screen every [TICK_MS] (sooner while it
 * is moving) with [PictureClassifier] and reports a hit when it shows an explicit
 * picture. A first suspicious look covers the app at once; the cover comes off
 * again when a second look is clean. A screen that has not changed since a clean
 * look is not scored again. The screenshots never leave memory: they are scored
 * and dropped. Apps that hide their screen (secure windows: DRM video, incognito
 * tabs) can't be checked.
 */
internal class PictureChecker(
    private val context: Context,
    private val scope: CoroutineScope,
    /** The app in front (last window change), or null. */
    private val front: () -> String?,
    /** What to look for in [pkg], when it is really the app on screen now; null for nothing. */
    private val wants: (pkg: String) -> Wants?,
    /** The screen as a bitmap, or null (hidden = a secure window); called on any thread. */
    private val grab: (onError: (String) -> Unit, onResult: (bitmap: Bitmap?, hidden: Boolean) -> Unit) -> Unit,
    private val classifier: PictureClassifier,
    private val limits: (pkg: String) -> PictureStreak.Limits = { PictureStreak.Limits() },
    /** Puts the plain cover over the app, or takes it off. Any thread. */
    private val cover: (show: Boolean) -> Unit = {},
    /** An explicit picture is on screen in [pkg]. Main thread. */
    private val onHit: (pkg: String) -> Unit,
    /** [pkg] has kept its screen hidden (a private tab). Main thread. */
    private val onHidden: (pkg: String) -> Unit,
) {
    /** What a rule asks for: scoring pictures, closing a hidden screen, or both. */
    data class Wants(val pictures: Boolean, val hidden: Boolean)

    /** One look at the screen. [moved]: it differs from the last look. */
    private class Look(val score: Float?, val hidden: Boolean, val moved: Boolean, val crops: Int, val tookMs: Long)

    private val hiddenStreak = HiddenStreak()
    private var job: Job? = null
    private val streak = PictureStreak()
    private val speed = LookSpeed()

    /** The last screen that scored clean; only touched on the screenshot thread. */
    @Volatile private var cleanPrint: Long? = null

    fun start() {
        job?.cancel()
        job = scope.launch(Dispatchers.Main) { loop() }
    }

    fun stop() {
        job?.cancel()
        cover(false)
        classifier.close()
    }

    private suspend fun CoroutineScope.loop() {
        while (isActive) {
            val pkg = front()?.takeIf { screenInUse() && wantsFor(it) != null }
            if (pkg == null) {
                streak.reset()
                hiddenStreak.reset()
                cleanPrint = null
                // Nothing to check: give the model's memory back.
                classifier.close()
                delay(IDLE_TICK_MS)
                continue
            }
            val look = look(pkg)
            val moved = look != null && judge(pkg, look)
            // A moving screen (scrolling, video) is looked at again as soon as Android allows.
            delay(if (moved) MOVING_MS else TICK_MS)
        }
    }

    /** Acts on one [look] at [pkg]; true when the screen is moving. */
    private suspend fun judge(pkg: String, look: Look): Boolean {
        val wanted = wantsFor(pkg)?.takeIf { front() == pkg } ?: return false
        if (wanted.hidden && hiddenStreak.onLook(pkg, look.hidden, SystemClock.elapsedRealtime())) {
            Diag.info("pictures", "screen kept hidden, app closed")
            hiddenStreak.reset()
            onHidden(pkg)
            return false
        }
        val score = look.score?.takeIf { wanted.pictures } ?: return look.moved
        val first = SystemClock.elapsedRealtime() - look.tookMs
        if (streak.onScore(pkg, score, limits(pkg))) {
            hit(pkg, score, look, first)
        } else if (streak.suspecting) {
            confirm(pkg, first)
        }
        return look.moved
    }

    /**
     * A look was suspicious but not sure: covers the app right away, then looks
     * once more. The cover has to come off for that screenshot (it would be in
     * the picture) and goes straight back on while the picture is scored.
     */
    private suspend fun confirm(pkg: String, firstAt: Long) {
        cover(true)
        PictureDebug.note(context, "covered")
        delay(COVERED_MS)
        val again = secondLook(pkg)
        val score = again?.score?.takeIf { front() == pkg }
        if (again != null && score != null && streak.onScore(pkg, score, limits(pkg))) {
            hit(pkg, score, again, firstAt)
        } else {
            PictureDebug.note(context, "cover off")
            streak.reset()
        }
        cover(false)
    }

    /** The screen without the cover, which is back on by the time this returns; null when [pkg] left or no look worked. */
    private suspend fun secondLook(pkg: String): Look? {
        var tries = 0
        while (tries++ < CONFIRM_TRIES && front() == pkg) {
            cover(false)
            delay(LIFT_MS)
            val look = look(pkg, sure = true) { cover(true) }
            if (look?.score != null) return look
            delay(MOVING_MS)
        }
        return null
    }

    private fun hit(pkg: String, score: Float, look: Look, firstAt: Long) {
        // The app is not named: which apps a child uses is end-to-end encrypted.
        val sinceFirst = SystemClock.elapsedRealtime() - firstAt
        Diag.info(
            "pictures",
            "explicit picture on screen, score=${(score * PERCENT).toInt()} " +
                "look=${look.tookMs}ms crops=${look.crops} total=${sinceFirst}ms",
        )
        streak.reset()
        cleanPrint = null
        PictureDebug.note(context, "hit")
        onHit(pkg)
    }

    /**
     * Takes one screenshot and scores it; null when there was none. [sure]: score
     * it even if the screen looks unchanged. [grabbed] runs as soon as the
     * screenshot is taken, before it is scored.
     */
    private suspend fun look(pkg: String, sure: Boolean = false, grabbed: () -> Unit = {}): Look? =
        withTimeoutOrNull(LOOK_TIMEOUT_MS) { grabAndScore(pkg, sure, grabbed) }

    private suspend fun grabAndScore(pkg: String, sure: Boolean, grabbed: () -> Unit): Look? =
        suspendCancellableCoroutine { waiting ->
            val started = SystemClock.elapsedRealtime()
            val failed = { why: String ->
                PictureDebug.note(context, "no frame: $why")
                grabbed()
                if (waiting.isActive) waiting.resume(null)
            }
            grab(failed) { bitmap, hidden ->
                // On the screenshot thread: score, then drop the picture.
                grabbed()
                val look = runCatching { score(pkg, bitmap, hidden, sure, started) }.getOrNull()
                bitmap?.recycle()
                if (waiting.isActive) waiting.resume(look)
            }
        }

    private fun score(pkg: String, bitmap: Bitmap?, secure: Boolean, sure: Boolean, started: Long): Look {
        val wanted = wantsFor(pkg)
        // A hidden (secure) window fails the screenshot on some Android versions and comes back black on others.
        val hidden = secure || (bitmap != null && wanted?.hidden == true && HiddenStreak.blackedOut(bitmap))
        if (bitmap == null || hidden || wanted?.pictures != true) {
            PictureDebug.note(context, "score=null hidden=$hidden")
            return Look(null, hidden, moved = false, crops = 0, tookMs = SystemClock.elapsedRealtime() - started)
        }
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        // The second look caught the cover itself (it was not gone yet): not a look at the app.
        if (sure && ScreenPrint.plain(pixels)) {
            PictureDebug.note(context, "no frame: cover still up")
            return Look(null, hidden = false, moved = false, crops = 0, tookMs = 0)
        }
        val print = ScreenPrint.of(pixels)
        val moved = print != cleanPrint
        if (!moved && !sure) return Look(null, hidden = false, moved = false, crops = 0, tookMs = 0)
        val scored = classifier.score(bitmap, limits(pkg))
        val took = SystemClock.elapsedRealtime() - started
        cleanPrint = print.takeIf { scored != null && scored.score < limits(pkg).threshold }
        if (scored != null) speed.add(took, scored.crops)
        PictureDebug.note(context, "score=${scored?.score} hidden=false crops=${scored?.crops} ms=$took")
        return Look(scored?.score, hidden = false, moved = moved, crops = scored?.crops ?: 0, tookMs = took)
    }

    private fun wantsFor(pkg: String): Wants? = runCatching { wants(pkg) }.getOrNull()

    private fun screenInUse(): Boolean {
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return power?.isInteractive == true && keyguard?.isKeyguardLocked != true
    }

    private companion object {
        const val IDLE_TICK_MS = 2_000L
        const val TICK_MS = 500L

        /** Android refuses screenshots closer together than a third of a second. */
        const val MOVING_MS = 350L

        /** How long the cover stays before the second look: a fling has stopped by then. */
        const val COVERED_MS = 350L

        /** How long the cover needs to be gone from the screen before a screenshot. */
        const val LIFT_MS = 180L
        const val CONFIRM_TRIES = 3
        const val LOOK_TIMEOUT_MS = 8_000L
        const val PERCENT = 100
    }
}

/** A cheap fingerprint of a screen, to tell whether it changed between two looks. */
internal object ScreenPrint {
    private const val STRIDE = 11
    private const val EDGE_SHARE = 10
    private const val PRIME = 1_099_511_628_211L
    private const val SEED = -3_750_763_034_362_895_579L

    /**
     * Every sampled pixel has one colour: a blank screen, or Shield's own cover.
     * The top and bottom tenths are left out, where the system bars may be drawn.
     */
    fun plain(argb: IntArray): Boolean {
        val edge = argb.size / EDGE_SHARE
        if (argb.size <= 2 * edge) return false
        for (i in edge until argb.size - edge step STRIDE) if (argb[i] != argb[edge]) return false
        return true
    }

    fun of(argb: IntArray): Long {
        var hash = SEED
        for (i in argb.indices step STRIDE) hash = (hash xor argb[i].toLong()) * PRIME
        return hash
    }
}

/**
 * How long looks take on this phone, reported once per run of Shield after
 * [SAMPLE] scored looks: the numbers to tune the check with. No app is named.
 */
internal class LookSpeed {
    private var looks = 0
    private var ms = 0L
    private var crops = 0
    private var slowest = 0L

    @Synchronized
    fun add(tookMs: Long, cropCount: Int) {
        if (reported) return
        looks++
        ms += tookMs
        crops += cropCount
        slowest = maxOf(slowest, tookMs)
        if (looks < SAMPLE) return
        reported = true
        Diag.info("pictures", "speed: look avg=${ms / looks}ms slowest=${slowest}ms crops=$crops over $looks looks")
    }

    private companion object {
        const val SAMPLE = 30

        @Volatile var reported = false
    }
}

/**
 * Apps "Check pictures" just closed, with when each may open again: reopening at
 * once would show the same picture. Kept for the process, not the service, which
 * Android may restart in between.
 */
internal object PictureHolds {
    @Volatile private var until: Map<String, Long> = emptyMap()
    @Volatile private var hiddenScreen: Set<String> = emptySet()

    /**
     * Keeps [pkg] closed until [untilElapsedMs] (elapsed-realtime millis). [hidden]:
     * it was closed for hiding its screen, not for a picture.
     */
    fun hold(pkg: String, untilElapsedMs: Long, nowElapsedMs: Long, hidden: Boolean = false) {
        until = until.filterValues { it > nowElapsedMs } + (pkg to untilElapsedMs)
        hiddenScreen = if (hidden) hiddenScreen + pkg else hiddenScreen - pkg
    }

    /** The hold on [pkg] is for a hidden screen. */
    fun forHiddenScreen(pkg: String): Boolean = pkg in hiddenScreen

    fun any(): Boolean = until.isNotEmpty()

    fun held(pkg: String, nowElapsedMs: Long): Boolean = remainingMs(pkg, nowElapsedMs) > 0

    /** How much longer [pkg] stays closed; 0 when it isn't held. */
    fun remainingMs(pkg: String, nowElapsedMs: Long): Long = ((until[pkg] ?: 0L) - nowElapsedMs).coerceAtLeast(0)

    fun clear() {
        until = emptyMap()
        hiddenScreen = emptySet()
    }
}

/**
 * "Close when the screen is hidden": an app counts as hiding its screen once it
 * has been found hidden for [NEEDED_MS] without a break (and on [NEEDED] looks),
 * so a child who lands on a private tab has a few seconds to leave it.
 */
internal class HiddenStreak {
    private var pkg: String? = null
    private var looks = 0
    private var since = 0L

    fun reset() {
        pkg = null
        looks = 0
    }

    /** Takes one look at [app] at [nowMs]; true once it has stayed hidden long enough. */
    fun onLook(app: String, hidden: Boolean, nowMs: Long): Boolean {
        if (app != pkg) {
            pkg = app
            looks = 0
        }
        if (!hidden) {
            looks = 0
            return false
        }
        if (looks == 0) since = nowMs
        looks++
        return looks >= NEEDED && nowMs - since >= NEEDED_MS
    }

    companion object {
        const val NEEDED = 3
        const val NEEDED_MS = 3_000L

        /** The share of the screen's height, at each end, left out: the status and navigation bars are still drawn. */
        private const val BAR_SHARE = 0.1f
        private const val STRIDE = 4
        private const val DARKEST = 4
        private const val MOST_LIT_PER_THOUSAND = 2
        private const val THOUSAND = 1000
        private const val RED_SHIFT = 16
        private const val GREEN_SHIFT = 8
        private const val BYTE = 0xFF

        /** Android draws a hidden window as plain black: the screen between the system bars shows nothing at all. */
        fun blackedOut(bitmap: Bitmap): Boolean {
            val top = (bitmap.height * BAR_SHARE).toInt()
            val rows = bitmap.height - 2 * top
            if (rows <= 0 || bitmap.width <= 0) return false
            val pixels = IntArray(bitmap.width * rows)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, top, bitmap.width, rows)
            return blackedOut(pixels)
        }

        /** Nearly every sampled pixel is black (a dark page still has a toolbar, text or pictures). */
        fun blackedOut(argb: IntArray): Boolean {
            var seen = 0
            var lit = 0
            for (i in argb.indices step STRIDE) {
                val p = argb[i]
                seen++
                if (maxOf((p shr RED_SHIFT) and BYTE, (p shr GREEN_SHIFT) and BYTE, p and BYTE) > DARKEST) lit++
            }
            return seen > 0 && lit * THOUSAND <= seen * MOST_LIT_PER_THOUSAND
        }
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
