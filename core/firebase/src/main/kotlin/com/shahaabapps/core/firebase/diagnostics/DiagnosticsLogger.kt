package com.shahaabapps.core.firebase.diagnostics

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.shahaabapps.core.common.Diag
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class DiagLevel { INFO, WARN, ERROR }

/**
 * App-wide diagnostics: breadcrumbs, non-fatal exceptions and crashes, for
 * debugging bugs that aren't crashes (e.g. an E2EE decrypt returning null).
 *
 * - Everything is forwarded to Crashlytics (log breadcrumbs + recordException).
 * - A capped in-memory ring is kept for the in-app "export / share" screen.
 * - Every event is also uploaded to `diagEvents` (write-only for apps, kept 30
 *   days) with the date/time, app, version and phone, so problems on a phone far
 *   away can be read back for debugging (tools/diagnostics/read-diagnostics.js).
 *   Capped per hour so a loop can't flood it.
 * - While the app is on screen, uploads wait and go together in one batch: when the
 *   app leaves the screen, every [FLUSH_MS], or at once for an error or crash. One
 *   write per event kept a Firestore write pending almost all the time, so
 *   Watch Dog showed "Syncing…" for its own logging. In the background (Shield's
 *   service) each event still goes at once.
 *
 * PRIVACY: metadata only — never log decrypted content, locations, app names, or
 * any E2E-encrypted payload. Tags/ids/flags/error types only.
 *
 * On by default; [enabled] can be flipped off from settings later.
 */
@Singleton
class DiagnosticsLogger @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
) : Diag.Sink {

    override fun log(level: Diag.Level, tag: String, message: String, t: Throwable?) =
        log(DiagLevel.valueOf(level.name), tag, message, t)

    @Volatile private var started = false

    /**
     * Called once from Application.onCreate: becomes the app-wide [Diag] sink and
     * records the app start, sign-in changes, screens, and foreground/background.
     */
    fun start(app: Application) {
        if (started) return
        started = true
        Diag.sink = this
        info("app", "start ${context.packageName} $appVersion on ${Build.MANUFACTURER} ${Build.MODEL} sdk ${Build.VERSION.SDK_INT}")
        var lastUid: String? = uid()
        auth.addAuthStateListener { a ->
            val now = a.currentUser?.uid
            if (now != lastUid) {
                val anon = a.currentUser?.isAnonymous == true
                info("auth", if (now == null) "signed out (was ${lastUid ?: "-"})" else "signed in uid=$now${if (anon) " (child)" else ""}")
                lastUid = now
                if (now != null) flushSignedOut()
            }
        }
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var resumed = 0
            override fun onActivityResumed(a: Activity) {
                if (resumed++ == 0) {
                    foreground = true
                    info("app", "foreground")
                }
                info("screen", a.javaClass.simpleName)
            }
            override fun onActivityPaused(a: Activity) {
                if (--resumed == 0) {
                    foreground = false
                    info("app", "background") // not on screen any more: sends the batch
                }
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
            override fun onActivityStarted(a: Activity) = Unit
            override fun onActivityStopped(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
        // Crashes: record before the default handler kills the process.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                val summary = "${e.javaClass.simpleName}: ${e.message.orEmpty().take(MAX_CRASH_MESSAGE_CHARS)}"
                log(DiagLevel.ERROR, "crash", "$summary at ${e.stackTrace.firstOrNull()}", e)
            }
            previous?.uncaughtException(thread, e)
        }
    }

    /** Same tag+message within this window is counted, not uploaded again. */
    private val lastSeen = HashMap<String, Long>()

    /** An activity is on screen: uploads are batched (see the class doc). */
    @Volatile private var foreground = false
    private val batch = ArrayDeque<Pair<Event, Throwable?>>()
    private var flushTimer: Job? = null
    private fun uid(): String? = auth.currentUser?.uid
    data class Event(val atMillis: Long, val level: DiagLevel, val tag: String, val message: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val ring = ArrayDeque<Event>()
    private fun prefs() = context.getSharedPreferences("diagnostics", Context.MODE_PRIVATE)

    /** On by default; persisted so a user who turns it off stays off. */
    @Volatile var enabled: Boolean = runCatching { prefs().getBoolean("enabled", true) }.getOrDefault(true)
        private set

    fun setEnabled(value: Boolean) {
        enabled = value
        runCatching { prefs().edit().putBoolean("enabled", value).apply() }
    }

    private val installId: String by lazy {
        prefs().getString("installId", null) ?: UUID.randomUUID().toString().also {
            prefs().edit().putString("installId", it).apply()
        }
    }

    fun info(tag: String, message: String) = log(DiagLevel.INFO, tag, message, null)
    fun warn(tag: String, message: String) = log(DiagLevel.WARN, tag, message, null)
    fun error(tag: String, message: String, t: Throwable? = null) = log(DiagLevel.ERROR, tag, message, t)

    fun log(level: DiagLevel, tag: String, message: String, t: Throwable? = null) {
        if (!enabled) return
        val event = Event(System.currentTimeMillis(), level, tag, message)
        val repeat = synchronized(lock) {
            val key = "$level|$tag|$message"
            val prev = lastSeen[key]
            lastSeen[key] = event.atMillis
            if (lastSeen.size > MAX_REPEAT_KEYS) lastSeen.clear()
            prev != null && event.atMillis - prev < REPEAT_WINDOW_MS
        }
        synchronized(lock) {
            ring.addLast(event)
            while (ring.size > RING_CAP) ring.removeFirst()
        }
        val crashlytics = runCatching { FirebaseCrashlytics.getInstance() }.getOrNull()
        crashlytics?.log("[$level] $tag: $message")
        if (t != null) crashlytics?.recordException(t)
        else if (level == DiagLevel.ERROR) crashlytics?.recordException(DiagnosticException("$tag: $message"))
        if (!repeat) mirror(event, t)
    }

    /** A plain-text dump of recent events for the in-app export / share. */
    fun recentText(): String = synchronized(lock) {
        buildString {
            appendLine("Watch Dog diagnostics")
            appendLine("install: $installId  uid: ${uid() ?: "-"}")
            appendLine("events: ${ring.size}")
            appendLine("----")
            ring.forEach { appendLine("${it.atMillis} [${it.level}] ${it.tag}: ${it.message}") }
        }
    }

    fun recent(): List<Event> = synchronized(lock) { ring.toList() }

    private val appVersion: String by lazy {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }

    private var windowStart = 0L
    private var windowCount = 0

    /**
     * Events from while no one is signed in (the server only takes events from a
     * signed-in app): kept here and uploaded after the next sign-in, marked.
     */
    private val signedOutQueue = ArrayDeque<Pair<Event, Throwable?>>()

    private fun flushSignedOut() {
        val queued = synchronized(lock) { signedOutQueue.toList().also { signedOutQueue.clear() } }
        queued.forEach { (e, t) -> mirror(e.copy(message = "[while signed out] ${e.message}"), t) }
    }

    /**
     * Uploads one event (at most [UPLOADS_PER_HOUR] per hour from this install):
     * batched while the app is on screen, at once otherwise or for an error.
     */
    private fun mirror(event: Event, t: Throwable?) {
        if (uid() == null) {
            synchronized(lock) {
                signedOutQueue.addLast(event to t)
                while (signedOutQueue.size > SIGNED_OUT_CAP) signedOutQueue.removeFirst()
            }
            return
        }
        synchronized(lock) {
            if (event.atMillis - windowStart > UPLOAD_WINDOW_MS) { windowStart = event.atMillis; windowCount = 0 }
            if (windowCount >= UPLOADS_PER_HOUR) return
            windowCount++
            batch.addLast(event to t)
        }
        val now = !foreground || event.level == DiagLevel.ERROR || synchronized(lock) { batch.size >= BATCH_MAX }
        if (now) flush() else scheduleFlush()
    }

    private fun scheduleFlush() = synchronized(lock) {
        if (flushTimer?.isActive == true) return@synchronized
        flushTimer = scope.launch {
            delay(FLUSH_MS)
            flush()
        }
    }

    /** Sends every waiting event in one write (one batch commit). */
    private fun flush() {
        val events = synchronized(lock) {
            flushTimer?.cancel()
            flushTimer = null
            batch.toList().also { batch.clear() }
        }
        if (events.isEmpty()) return
        val uid = uid()
        if (uid == null) {
            synchronized(lock) {
                events.forEach { signedOutQueue.addLast(it) }
                while (signedOutQueue.size > SIGNED_OUT_CAP) signedOutQueue.removeFirst()
            }
            return
        }
        scope.launch {
            runCatching {
                val write = firestore.batch()
                events.forEach { (event, t) ->
                    write.set(firestore.collection(COLLECTION).document(), eventFields(event, t, uid))
                }
                write.commit()
            }
        }
    }

    private fun eventFields(event: Event, t: Throwable?, uid: String): Map<String, Any> =
        mapOf(
            "at" to FieldValue.serverTimestamp(),
            "atMillis" to event.atMillis,
            "expireAt" to Timestamp(Date(event.atMillis + KEEP_MS)),
            "level" to event.level.name,
            "tag" to event.tag.take(MAX_TAG_CHARS),
            "message" to event.message.take(MAX_MESSAGE_CHARS),
            "exception" to (t?.let { "${it.javaClass.simpleName}: ${it.message.orEmpty()}" } ?: "").take(MAX_EXCEPTION_CHARS),
            "uid" to uid,
            "install" to installId,
            "app" to context.packageName,
            "version" to appVersion,
            "model" to (Build.MODEL ?: "").take(MAX_MODEL_CHARS),
            "sdk" to Build.VERSION.SDK_INT,
        )

    private companion object {
        const val RING_CAP = 300
        const val COLLECTION = "diagEvents"
        const val UPLOADS_PER_HOUR = 300
        const val REPEAT_WINDOW_MS = 60_000L
        const val SIGNED_OUT_CAP = 100
        const val KEEP_MS = 30L * 24 * 60 * 60 * 1000
        const val UPLOAD_WINDOW_MS = 60L * 60 * 1000
        const val MAX_REPEAT_KEYS = 500

        /** While on screen, waiting events go at least this often... */
        const val FLUSH_MS = 5L * 60 * 1000
        /** ...or once this many are waiting (well under a batch's 500 writes). */
        const val BATCH_MAX = 50

        // Field lengths (characters) kept in a crash line and an uploaded event.
        const val MAX_CRASH_MESSAGE_CHARS = 200
        const val MAX_TAG_CHARS = 40
        const val MAX_MESSAGE_CHARS = 500
        const val MAX_EXCEPTION_CHARS = 300
        const val MAX_MODEL_CHARS = 60
    }
}

/** Marker exception for logging a non-fatal diagnostic without a real throwable. */
class DiagnosticException(message: String) : Exception(message)
