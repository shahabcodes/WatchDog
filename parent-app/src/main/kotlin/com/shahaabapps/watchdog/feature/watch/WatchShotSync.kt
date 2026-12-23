package com.shahaabapps.watchdog.feature.watch

import android.content.Context
import android.os.SystemClock
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.watch.WatchShotList
import com.shahaabapps.core.firebase.watch.WatchShotRecord
import com.shahaabapps.core.firebase.watch.WatchShotRepository
import com.shahaabapps.core.firebase.watch.WatchShotStub
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Pulls a child's new watched-app screenshots down to this phone while [run] is
 * collected (the Activity tab or the screenshots screen is open). Shots are not
 * deleted from the server on download, so every parent gets them; they expire
 * there after WatchShotRepository.KEEP_DAYS.
 *
 * Straight from the server, every three seconds: a light list of what is new, then
 * each shot on its own, newest first, a few at once, each shown as soon as it's
 * saved. It used to listen through the phone's local database, which stored every
 * shot a second time and, to answer, at times read all of them first: for many
 * seconds nothing else in the app loaded and the parent's changes stayed unsent.
 */
class WatchShotSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: WatchShotRepository,
    private val authRepository: AuthRepository,
) {
    private val parentUid: String get() = authRepository.currentUserIdOrNull() ?: "unknown"

    /** Runs until cancelled; [onSaved] after each shot stored. */
    suspend fun run(childId: String, onSaved: () -> Unit) {
        val (newest, known) = withContext(Dispatchers.IO) {
            LocalWatchStore.prune(context, parentUid, childId)
            LocalWatchStore.newestMillis(context, parentUid, childId) to
                Collections.synchronizedSet(LocalWatchStore.knownMillis(context, parentUid, childId))
        }
        val job = Job(childId, newest, known, onSaved)
        val first = listWhenOnline(childId, newest)
        if (first == null) {
            // The server won't answer directly (no sign-in token yet, or refused).
            Diag.warn("watch", "shots: direct list unavailable, through the local database")
            job.throughLocalDatabase()
        } else {
            job.fromServer(first)
        }
    }

    /** The first list, waiting out a missing connection; null when the server won't answer this way. */
    private suspend fun listWhenOnline(childId: String, since: Long): List<WatchShotStub>? {
        while (true) {
            when (val answer = repository.listNewer(childId, since, LIST_MAX)) {
                is WatchShotList.Shots -> return answer.shots
                WatchShotList.Refused -> return null
                WatchShotList.Offline -> delay(LOOK_EVERY_MS)
            }
        }
    }

    private inner class Job(
        private val childId: String,
        private val newest: Long,
        private val known: MutableSet<Long>,
        private val onSaved: () -> Unit,
    ) {
        private val permits = Semaphore(PARALLEL)

        /** Shots that couldn't be opened, by time: tried a few times, not on every look. */
        private val failed = ConcurrentHashMap<Long, Int>()

        private suspend fun save(record: WatchShotRecord): Boolean {
            val shot = repository.open(childId, record) ?: return false
            withContext(Dispatchers.IO) {
                LocalWatchStore.save(context, parentUid, childId, shot.packageName, shot.capturedAtMillis, shot.image)
            }
            onSaved()
            return true
        }

        suspend fun fromServer(first: List<WatchShotStub>) {
            var since = newest
            var listed = first
            while (true) {
                val started = SystemClock.elapsedRealtime()
                val wanted = listed.filter { it.capturedAtMillis !in known && (failed[it.capturedAtMillis] ?: 0) < TRIES }
                coroutineScope {
                    wanted.map { stub ->
                        async {
                            permits.withPermit {
                                val saved = repository.fetchRecord(childId, stub.id)?.let { save(it) } == true
                                if (saved) known.add(stub.capturedAtMillis) else failed.merge(stub.capturedAtMillis, 1, Int::plus)
                            }
                        }
                    }.awaitAll()
                }
                if (wanted.isNotEmpty()) {
                    val took = SystemClock.elapsedRealtime() - started
                    Diag.info("timing", "shots from server listed=${listed.size} fetched=${wanted.size} in ${took}ms")
                }
                // Everything listed is here now: the next look only asks for what came after.
                if (listed.all { it.capturedAtMillis in known }) since = maxOf(since, listed.maxOfOrNull { it.capturedAtMillis } ?: since)
                delay(LOOK_EVERY_MS)
                listed = (repository.listNewer(childId, since, LIST_MAX) as? WatchShotList.Shots)?.shots.orEmpty()
            }
        }

        private suspend fun store(records: List<WatchShotRecord>) = coroutineScope {
            records.filter { it.capturedAtMillis !in known }.map { record ->
                async {
                    permits.withPermit {
                        // Claimed first, so the live page and the back-fill don't both open it.
                        if (!known.add(record.capturedAtMillis)) return@withPermit
                        if (!save(record)) known.remove(record.capturedAtMillis) // try again on the next update
                    }
                }
            }.awaitAll()
        }

        // What this phone doesn't have yet: newer than its newest shot.
        private fun List<WatchShotRecord>.fresh() = filter { it.capturedAtMillis > newest }

        // Older shots that arrived while this screen was closed, newest first. Only
        // when the newest page is all new, so there may be more behind it: each of
        // these pages makes the local database read every stored shot.
        private suspend fun backFill(from: Long) {
            var before = from
            do {
                val page = repository.fetchOlder(childId, before, PAGE)
                store(page.fresh())
                before = page.minOfOrNull { it.capturedAtMillis } ?: break
            } while (page.size >= PAGE && before > newest)
        }

        /** The way it was: the newest, live, through the phone's local database. */
        suspend fun throughLocalDatabase() = coroutineScope {
            var backFilled = false
            repository.observeNewest(childId, PAGE).collect { page ->
                // A full page of shots this phone hasn't seen: there may be more behind it.
                val oldest = page.minOfOrNull { it.capturedAtMillis } ?: 0L
                if (!backFilled && page.size >= PAGE && oldest > newest) {
                    backFilled = true
                    launch { backFill(oldest) }
                }
                store(page.fresh())
            }
        }
    }

    private companion object {
        const val PAGE = 30L
        const val PARALLEL = 4

        /** The most shots listed in one look (times only, so this is light). */
        const val LIST_MAX = 500

        /** How often the server is asked what is new while the screen is open. */
        const val LOOK_EVERY_MS = 3_000L

        /** How often one shot that can't be opened is fetched again before it's left. */
        const val TRIES = 3
    }
}
