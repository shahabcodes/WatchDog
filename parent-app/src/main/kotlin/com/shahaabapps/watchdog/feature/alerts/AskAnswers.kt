package com.shahaabapps.watchdog.feature.alerts

import android.content.Context
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.RequestNotices
import com.shahaabapps.watchdog.util.MINUTE_MS
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Answers to a child's asks, for every page that can give one (Home, the Inbox, a
 * child's own page). An answer given with Undo is held for [HOLD_MS] before it is
 * sent: the ask leaves every list at once ([held]), and [undo] takes the answer
 * back before the child ever hears of it. It outlives the page, so leaving the page
 * still sends it.
 */
@Singleton
class AskAnswers @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val requestRepository: RequestRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = HashMap<String, Job>()
    private val _held = MutableStateFlow<Set<String>>(emptySet())

    /** The asks answered a moment ago whose answer is not sent yet: hidden while their Undo is on screen. */
    val held: StateFlow<Set<String>> = _held.asStateFlow()

    /** Sends an answer now, then clears the ask from the notification shade and the widget. */
    suspend fun send(phone: String, request: TimeRequest, approved: Boolean, grantUntilMillis: Long): Boolean =
        send(phone, request.id, approved, grantUntilMillis, request.appPackage)

    /** The same for an ask known only by its id. */
    suspend fun send(phone: String, requestId: String, approved: Boolean, grantUntilMillis: Long, appPackage: String?): Boolean {
        val sent = requestRepository.respond(phone, requestId, approved, grantUntilMillis) is AppResult.Success
        if (sent) RequestNotices.answered(appContext, requestId, phone, appPackage)
        return sent
    }

    /**
     * Holds an answer to [request] for [HOLD_MS], then sends it: "Not now" with
     * [grantMinutes] 0, else a yes for that many minutes counted from the moment it
     * is sent. [onFailed] hears when it could not be sent; the ask is then back in the lists.
     */
    fun hold(phone: String, request: TimeRequest, grantMinutes: Int, onFailed: () -> Unit) {
        val id = request.id
        _held.value = _held.value + id
        jobs[id]?.cancel()
        jobs[id] = scope.launch {
            delay(HOLD_MS)
            jobs.remove(id)
            val approved = grantMinutes > 0
            val until = if (approved) System.currentTimeMillis() + grantMinutes * MINUTE_MS else 0L
            val sent = send(phone, request, approved, until)
            _held.value = _held.value - id
            if (!sent) onFailed()
        }
    }

    /** Takes back a held answer. False when it was already sent. */
    fun undo(requestId: String): Boolean {
        val job = jobs.remove(requestId) ?: return false
        job.cancel()
        _held.value = _held.value - requestId
        return true
    }

    /**
     * An answer given where the ask is read (Home, a child's page): held, and said
     * in a note that names the child, with Undo. [allow] gives what one tap gives in
     * the Inbox ([canAnswerInOneTap] says whether the ask has that), or [give] minutes
     * when the parent chose a length on the ask's own page.
     */
    fun answerWithNote(phone: String, request: TimeRequest, childName: String, allow: Boolean, give: Int? = null) {
        val who = childName.ifBlank { str(R.string.p_your_child) }
        val quick = AskText.quickApproveMinutes(request.kind, request.minutes)
        // A length is only ever given for an ask that one tap can answer: never for one that changes a rule for good.
        val minutes = if (allow && quick > 0) give?.coerceAtLeast(1) ?: quick else 0
        if (allow && minutes <= 0) return
        hold(phone, request, minutes) { OkToasts.show(str(R.string.p_that_didnt_go_through_try_again)) }
        val given = str(R.string.pz_x_given_to_x, AskText.duration(minutes), who)
        val said = if (allow) given else str(R.string.pz_x_sees_not_right_now, who)
        OkToasts.show(said, str(R.string.p_undo)) {
            // Taken back before the child heard of it, or said plainly that it was too late.
            OkToasts.show(str(if (undo(request.id)) R.string.pw_put_back else R.string.p_too_late_to_undo_that_answer_was))
        }
    }

    companion object {
        /** As long as a note with Undo stays up, and a moment more so its last tap still counts. */
        const val HOLD_MS = 10_500L

        /** Whether "Allow" answers [request] by itself: a length of time, with no rule to change for good. */
        fun canAnswerInOneTap(request: TimeRequest): Boolean = AskText.quickApproveMinutes(request.kind, request.minutes) > 0
    }
}
