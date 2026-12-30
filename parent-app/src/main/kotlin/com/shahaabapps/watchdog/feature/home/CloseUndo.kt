package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.focus.FocusRepository
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Undo after "Close apps": what each device had saved is read just before it is replaced, and Undo
 * writes exactly that back, the earlier closed-until or none. Nothing is put back that was not read.
 */

/** A device's closed-until as it stood just before Close apps wrote over it; 0 when its apps were not closed. */
internal data class ClosedWas(val phoneId: String, val untilMillis: Long)

/** How long the read of what is saved may take. Without an answer no Undo is offered; the close itself is not held up for longer. */
private const val READ_MS = 1_500L

/** The closed-until that counts at [nowMillis]: one that has already passed closes nothing, so it is none. */
internal fun closedUntilAt(untilMillis: Long, nowMillis: Long): Long = if (untilMillis > nowMillis) untilMillis else 0L

/**
 * What Undo has to write back after [written] was saved over [was]: each device whose closed-until was something
 * else. Empty when nothing was read ([was] is null) or nothing changed, and then no Undo is offered.
 */
internal fun closeUndo(was: List<ClosedWas>?, written: Long): List<ClosedWas> = was.orEmpty().filter { it.untilMillis != written }

/**
 * What each of [phones] has saved as closed-until right now. Null when any of them did not answer in time or
 * can't be opened on this phone: a guess is never written back.
 */
internal suspend fun closedBefore(focusRepository: FocusRepository, phones: List<String>): List<ClosedWas>? = coroutineScope {
    val now = System.currentTimeMillis()
    val read = phones.map { phone ->
        async {
            val saved = withTimeoutOrNull(READ_MS) {
                focusRepository.observeSaved(phone).catch { emit(null) }.firstOrNull()
            }
            saved?.let { ClosedWas(phone, closedUntilAt(it.closedUntilMillis, now)) }
        }
    }.awaitAll()
    read.filterNotNull().takeIf { it.size == phones.size }
}

/** Undo itself: writes [was] back, device by device, and says "Put back" or that it did not go through. */
internal suspend fun putClosedBack(focusRepository: FocusRepository, was: List<ClosedWas>) {
    val results = was.map { focusRepository.setClosed(it.phoneId, it.untilMillis) }
    val back = results.all { it is AppResult.Success }
    OkToasts.show(str(if (back) R.string.pw_put_back else R.string.p_that_didnt_go_through_try_again))
}

/**
 * Says [text] at the foot of the page, with "Undo" when [undo] can take it back. Returns the note's id when it
 * offers Undo, so whoever does the undoing can take the note down once it no longer can.
 */
internal fun tellClosed(text: String, undo: (() -> Unit)?): Long? {
    OkToasts.show(text, undo?.let { str(R.string.p_undo) }, undo)
    return if (undo != null) OkToasts.now.value?.id else null
}
