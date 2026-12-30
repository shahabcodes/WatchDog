package com.shahaabapps.watchdog.feature.alerts

import android.content.Context
import androidx.lifecycle.ViewModel
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.BellLog
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

/** Something that arrived while the app is open: the banner's words, and where a tap on it leads. */
data class Arrival(
    /** Tells one arrival from the next. */
    val id: String,
    /** Seeds the child's face and colour. */
    val childKey: String,
    val name: String,
    val title: String,
    val line: String,
    /** The device it came from. */
    val phoneId: String,
    /** The ask, opened on its own page; null for an alert, which opens the Inbox. */
    val requestId: String?,
)

/** What has just arrived (asks first, the newest leading), and the asks still waiting for an answer. */
class ArrivalNews(val arrivals: List<Arrival>, val waitingAsks: Set<String>)

/**
 * Watches the family's asks and closed-app alerts while the app is open, and tells which have
 * just come in ([ArrivalWatch] decides). Each collection starts over: what waits when it starts
 * was there already, so coming back to the app shows no banner for what came in while it was away.
 */
@HiltViewModel
class ArrivalsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val requests: RequestRepository,
    private val answers: AskAnswers,
) : ViewModel() {

    /** The waiting asks of one device; null until they have been read, and when they can't be. */
    private fun asksOf(phone: String): Flow<Pair<String, List<TimeRequest>?>> = requests.observe(phone)
        .map<List<TimeRequest>, List<TimeRequest>?> { list -> list.filter { it.status == RequestStatus.PENDING } }
        .onStart { emit(null) }
        .catch { emit(null) }
        .map { phone to it }

    /** What arrives for [family], for as long as it is collected. */
    fun news(family: List<HistoryKid>): Flow<ArrivalNews> {
        val phones = family.flatMap { it.phones }.distinct()
        if (phones.isEmpty()) return emptyFlow()
        val kidOf = family.flatMap { kid -> kid.phones.map { it to kid } }.toMap()
        val asks = combine(phones.map(::asksOf)) { it.toList() }
        // Closed apps arrive as pushes, kept on this phone: the log says when one was added.
        val tried = BellLog.changes.map { BellLog.attempts(appContext, phones, 0L) }
        return flow {
            val watch = ArrivalWatch()
            emitAll(
                combine(asks, tried, answers.held) { waiting, attempts, held ->
                    val sources = HashMap<String, List<String>>()
                    waiting.forEach { (phone, list) -> if (list != null) sources[ASKS + phone] = list.map { it.id } }
                    phones.forEach { phone -> sources[TRIED + phone] = attempts.filter { it.childId == phone }.map(::idOf) }
                    val fresh = watch.arrived(sources).toSet()
                    val newAsks = waiting
                        .flatMap { (phone, list) -> list.orEmpty().filter { (ASKS + phone to it.id) in fresh }.map { phone to it } }
                        .sortedByDescending { it.second.createdAtMillis }
                        .map { (phone, ask) -> arrivalOf(kidOf[phone], phone, ask) }
                    val newTries = attempts
                        .filter { (TRIED + it.childId to idOf(it)) in fresh }
                        .sortedByDescending { it.atMillis }
                        .map { arrivalOf(kidOf[it.childId], it) }
                    // An ask answered a moment ago, with its Undo still up, is not waiting.
                    val still = waiting.flatMap { it.second.orEmpty() }.map { it.id }.filter { it !in held }.toSet()
                    ArrivalNews(newAsks.filter { it.requestId in still } + newTries, still)
                },
            )
        }
    }

    /** "Leo is asking", and the ask itself under it: "Asks for 15 more minutes on YouTube". */
    private fun arrivalOf(kid: HistoryKid?, phone: String, ask: TimeRequest): Arrival {
        val name = kid?.name?.ifBlank { null } ?: str(R.string.p_your_child)
        return Arrival(
            id = ASKS + phone + "/" + ask.id,
            childKey = kid?.key ?: phone,
            name = name,
            title = str(R.string.qa_x_is_asking, name),
            line = AskText.asks(ask.kind, ask.appLabel, ask.minutes).replaceFirstChar { it.titlecase(AppText.locale()) },
            phoneId = phone,
            requestId = ask.id,
        )
    }

    /** "Leo tried Chrome", and why it is closed under it. */
    private fun arrivalOf(kid: HistoryKid?, attempt: BellLog.Attempt): Arrival {
        val name = kid?.name?.ifBlank { null } ?: str(R.string.p_your_child)
        return Arrival(
            id = TRIED + attempt.childId + "/" + idOf(attempt),
            childKey = kid?.key ?: attempt.childId,
            name = name,
            title = triedLine(name, attempt.label, attempt.reason, attempt.count),
            line = attempt.reason,
            phoneId = attempt.childId,
            requestId = null,
        )
    }

    private fun idOf(attempt: BellLog.Attempt): String = attempt.appPackage + "@" + attempt.atMillis

    private companion object {
        /** A device's asks, and its closed apps, as [ArrivalWatch] sources. */
        const val ASKS = "asks:"
        const val TRIED = "tried:"
    }
}
