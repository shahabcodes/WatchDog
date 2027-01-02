package com.shahaabapps.watchdog.feature.deskshots

import android.content.Context
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.deskshots.DeskShotRecord
import com.shahaabapps.core.firebase.deskshots.DeskShotRepository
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
 * Pulls a child's new desktop screenshots down to this phone while [run] is
 * collected (the gallery screen is open). Shots are not deleted from the server on
 * download, so every parent gets them; they expire there after
 * DeskShotRepository.KEEP_DAYS.
 *
 * The newest page arrives live; each shot is decrypted and saved on its own, newest
 * first, a few at once, each shown as soon as it's stored. When the newest page is
 * all new there may be older shots behind it (the screen was closed while they
 * arrived), so those are back-filled page by page.
 */
class DeskShotSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DeskShotRepository,
    private val authRepository: AuthRepository,
) {
    private val parentUid: String get() = authRepository.currentUserIdOrNull() ?: "unknown"

    /** Runs until cancelled; [onSaved] after each shot stored. */
    suspend fun run(childId: String, onSaved: () -> Unit) {
        val (newest, known) = withContext(Dispatchers.IO) {
            LocalDeskShotStore.prune(context, parentUid, childId)
            LocalDeskShotStore.newestMillis(context, parentUid, childId) to
                Collections.synchronizedSet(LocalDeskShotStore.knownMillis(context, parentUid, childId))
        }
        Job(childId, newest, known, onSaved).live()
    }

    private inner class Job(
        private val childId: String,
        private val newest: Long,
        private val known: MutableSet<Long>,
        private val onSaved: () -> Unit,
    ) {
        private val permits = Semaphore(PARALLEL)

        private suspend fun save(record: DeskShotRecord): Boolean {
            val shot = repository.open(childId, record) ?: return false
            withContext(Dispatchers.IO) {
                LocalDeskShotStore.save(context, parentUid, childId, shot.capturedAtMillis, shot.image)
            }
            onSaved()
            return true
        }

        private suspend fun store(records: List<DeskShotRecord>) = coroutineScope {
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
        private fun List<DeskShotRecord>.fresh() = filter { it.capturedAtMillis > newest }

        // Older shots that arrived while the gallery was closed, newest first.
        private suspend fun backFill(from: Long) {
            var before = from
            do {
                val page = repository.fetchOlder(childId, before, PAGE)
                store(page.fresh())
                before = page.minOfOrNull { it.capturedAtMillis } ?: break
            } while (page.size >= PAGE && before > newest)
        }

        suspend fun live() = coroutineScope {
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
    }
}
