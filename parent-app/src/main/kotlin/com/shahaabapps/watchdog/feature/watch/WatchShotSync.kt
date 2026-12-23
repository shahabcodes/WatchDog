package com.shahaabapps.watchdog.feature.watch

import android.content.Context
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.watch.WatchShotRecord
import com.shahaabapps.core.firebase.watch.WatchShotRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Collections
import javax.inject.Inject

/**
 * Pulls a child's new watched-app screenshots down to this phone while [run] is
 * collected (the Activity tab or the screenshots screen is open). Shots are not
 * deleted from the server on download, so every parent gets them; they expire
 * there after WatchShotRepository.KEEP_DAYS.
 *
 * The screen used to open empty and fill late: it fetched the oldest 500 shots
 * (images inline) first, decrypted them one by one, re-decrypted shots already on
 * the phone on every update, and showed nothing until the whole batch was done.
 * Now the newest come first in small pages, shots already here are skipped before
 * decrypting, a few are opened at once, and each one shows as soon as it's saved.
 */
class WatchShotSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: WatchShotRepository,
    private val authRepository: AuthRepository,
) {
    private val parentUid: String get() = authRepository.currentUserIdOrNull() ?: "unknown"

    /** Runs until cancelled; [onSaved] after each shot stored. */
    suspend fun run(childId: String, onSaved: () -> Unit) = coroutineScope {
        val (since, known) = withContext(Dispatchers.IO) {
            LocalWatchStore.prune(context, parentUid, childId)
            LocalWatchStore.newestMillis(context, parentUid, childId) to
                Collections.synchronizedSet(LocalWatchStore.knownMillis(context, parentUid, childId))
        }
        val permits = Semaphore(PARALLEL)

        suspend fun store(records: List<WatchShotRecord>) = coroutineScope {
            records.filter { it.capturedAtMillis !in known }.map { record ->
                async {
                    permits.withPermit {
                        // Claimed first, so the live page and the back-fill don't both open it.
                        if (!known.add(record.capturedAtMillis)) return@withPermit
                        val shot = repository.open(childId, record)
                        if (shot == null) {
                            known.remove(record.capturedAtMillis) // try again on the next update
                            return@withPermit
                        }
                        withContext(Dispatchers.IO) {
                            LocalWatchStore.save(context, parentUid, childId, shot.packageName, shot.capturedAtMillis, shot.image)
                        }
                        onSaved()
                    }
                }
            }.awaitAll()
        }

        // What this phone doesn't have yet: newer than its newest shot.
        fun List<WatchShotRecord>.fresh() = filter { it.capturedAtMillis > since }

        // Older shots that arrived while this screen was closed, newest first. Only
        // when the newest page is all new, so there may be more behind it: each of
        // these pages makes the local database read every stored shot.
        suspend fun backFill(from: Long) {
            var before = from
            do {
                val page = repository.fetchOlder(childId, before, PAGE)
                store(page.fresh())
                before = page.minOfOrNull { it.capturedAtMillis } ?: break
            } while (page.size >= PAGE && before > since)
        }

        // The newest, live.
        var backFilled = false
        repository.observeNewest(childId, PAGE).collect { page ->
            // A full page of shots this phone hasn't seen: there may be more behind it.
            val oldest = page.minOfOrNull { it.capturedAtMillis } ?: 0L
            if (!backFilled && page.size >= PAGE && oldest > since) {
                backFilled = true
                launch { backFill(oldest) }
            }
            store(page.fresh())
        }
    }

    private companion object {
        const val PAGE = 30L
        const val PARALLEL = 4
    }
}
