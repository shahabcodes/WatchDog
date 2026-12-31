package com.shahaabapps.watchdog.feature.alerts

import android.content.Context
import androidx.lifecycle.ViewModel
import com.shahaabapps.core.firebase.geofence.GeofenceRepository
import com.shahaabapps.core.firebase.message.MessageRepository
import com.shahaabapps.core.firebase.protection.PendingAppsRepository
import com.shahaabapps.core.firebase.protection.ProtectionRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.HomeMessage
import com.shahaabapps.core.model.HomeMessageKind
import com.shahaabapps.core.model.PendingApp
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.arrivalLine
import com.shahaabapps.watchdog.feature.home.DeviceGap
import com.shahaabapps.watchdog.feature.home.DeviceLive
import com.shahaabapps.watchdog.feature.home.HomeKid
import com.shahaabapps.watchdog.feature.home.HomeLive
import com.shahaabapps.watchdog.feature.home.gapTitle
import com.shahaabapps.watchdog.feature.home.gapWhose
import com.shahaabapps.watchdog.feature.home.gapsOf
import com.shahaabapps.watchdog.feature.home.isHomePlace
import com.shahaabapps.watchdog.feature.overview.protectionGaps
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.BellLog
import com.shahaabapps.watchdog.messaging.homeMessageText
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
    /** The ask, opened on its own page; null for anything else. */
    val requestId: String?,
    /** The page a tap opens. */
    val opens: ArrivalOpens = if (requestId != null) ArrivalOpens.ASK else ArrivalOpens.INBOX,
    /** The child asked for help: it shows over any page, marked, and stays longer. */
    val urgent: Boolean = false,
    /** What stands before the words. */
    val picture: ArrivalPicture = ArrivalPicture.FACE,
    /** The new app the arrival is about; null for anything else. */
    val app: ArrivedApp? = null,
)

/** A new app on a child's device: its name and its picture, null until the device has sent one. */
data class ArrivedApp(val packageName: String, val label: String, val icon: String?)

/**
 * What has just arrived (a call for help first, then asks, messages, closed apps that were tried,
 * new apps, places and protection notices, the newest leading each), and the asks still waiting for an answer.
 */
class ArrivalNews(val arrivals: List<Arrival>, val waitingAsks: Set<String>)

/** A saved place a device reached or left. */
private class PlaceEvent(val id: String, val entered: Boolean, val place: String, val home: Boolean, val atMillis: Long)

/**
 * An app put on a device that waits for the parent's decision. [closed]: it can't be opened until then;
 * false when it opens with screenshots, null when the parent's setting is not known.
 */
private class NewApp(val app: PendingApp, val icon: String?, val closed: Boolean?) {
    val id: String get() = app.packageName + "@" + app.installedAtMillis
}

/**
 * The protections that are off: on each device that has reported, whatever the parent wants of it
 * ([tracked], by device), and those that count as off for this family ([real], as Home shows them).
 */
private class Notices(val tracked: Map<String, List<String>>, val real: List<DeviceGap>)

/** What the devices sent besides asks: messages home, places and new apps, by device (null until read), and the protection notices. */
private class Sent(
    val messages: List<Pair<String, List<HomeMessage>?>>,
    val places: List<Pair<String, List<PlaceEvent>?>>,
    val apps: List<Pair<String, List<NewApp>?>>,
    val notices: Notices,
)

/**
 * Watches, while the app is open, the family's asks, closed-app alerts, messages home, arrivals
 * at saved places, new apps and protection notices, and tells which have just come in ([ArrivalWatch]
 * decides). Each collection starts over: what waits when it starts was there already, so coming
 * back to the app shows no banner for what came in while it was away.
 */
// Injected by Hilt: one parameter per repository a banner is told from.
@Suppress("LongParameterList")
@HiltViewModel
class ArrivalsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val requests: RequestRepository,
    private val messages: MessageRepository,
    private val places: GeofenceRepository,
    private val protection: ProtectionRepository,
    private val pending: PendingAppsRepository,
    private val rules: AppRulesRepository,
    private val answers: AskAnswers,
) : ViewModel() {

    /** The family as Home knows it, with what each device last reported about its own protection. */
    private val guards = MutableStateFlow<List<HomeKid>>(emptyList())

    /** Tells what the devices report now; a protection that goes off after this is a notice. */
    fun report(kids: List<HomeKid>) {
        guards.value = kids
    }

    /** [flow], with null until it has been read, and when it can't be. */
    private fun <T> read(flow: Flow<T>): Flow<T?> = flow.map<T, T?> { it }.onStart { emit(null) }.catch { emit(null) }

    /** The waiting asks of one device. */
    private fun asksOf(phone: String): Flow<Pair<String, List<TimeRequest>?>> =
        read(requests.observe(phone).map { list -> list.filter { it.status == RequestStatus.PENDING } }).map { phone to it }

    /** The messages home of one device. */
    private fun messagesOf(phone: String): Flow<Pair<String, List<HomeMessage>?>> = read(messages.observe(phone)).map { phone to it }

    /** The saved places one device reached or left lately, named from its saved places. */
    private fun placesOf(phone: String): Flow<Pair<String, List<PlaceEvent>?>> = read(
        combine(
            places.observeRecentEvents(phone, RECENT_PLACE_EVENTS),
            places.observeGeofences(phone).onStart { emit(emptyList()) },
        ) { events, saved ->
            val byId = saved.associateBy { it.id }
            events.map { e ->
                val at = byId[e.geofenceId]
                val place = at?.name?.ifBlank { null } ?: e.geofenceName.ifBlank { str(R.string.p_a_saved_place) }
                val home = isHomePlace(place, at?.icon.orEmpty())
                PlaceEvent(e.id, e.transition == GeofenceTransition.ENTER, place, home, e.timestampMillis)
            }
        },
    ).map { phone to it }

    /** The new apps on one device that wait for a decision, with their pictures and what the parent chose for new apps. */
    private fun newAppsOf(phone: String): Flow<Pair<String, List<NewApp>?>> = read(
        combine(
            pending.observe(phone),
            read(rules.observeInstalledApps(phone)),
            read(protection.observe(phone)),
        ) { apps, installed, settings ->
            val closed = settings?.takeIf { it.blockNewApps }?.newAppsBlocked
            apps.map { app -> NewApp(app, installed?.firstOrNull { it.packageName == app.packageName }?.icon, closed) }
        },
    ).map { phone to it }

    /** The protections that are off on the family's devices, from what they report and what the parent wants on each. */
    private fun noticesOf(phones: List<String>): Flow<Notices> {
        val wanted = combine(phones.map { phone -> read(protection.observe(phone).map { it.uninstallBlocked }).map { phone to it } }) {
            it.toMap()
        }
        return combine(guards, wanted) { kids, want ->
            Notices(
                // Followed whatever the parent wants, so that changing the setting here is not news from the device.
                tracked = kids.flatMap { kid ->
                    kid.permissions.filterKeys { it in phones }.map { (phone, perms) ->
                        phone to protectionGaps(perms, uninstallWanted = true).map { it.name }
                    }
                }.toMap(),
                real = kids.flatMap { kid ->
                    gapsOf(kid, HomeLive(devices = kid.phones.map { DeviceLive(it.id, it.label, uninstallWanted = want[it.id]) }))
                },
            )
        }
    }

    /** What arrives for [family], for as long as it is collected. */
    fun news(family: List<HistoryKid>): Flow<ArrivalNews> {
        val phones = family.flatMap { it.phones }.distinct()
        if (phones.isEmpty()) return emptyFlow()
        val asks = combine(phones.map(::asksOf)) { it.toList() }
        // Closed apps arrive as pushes, kept on this phone: the log says when one was added.
        val tried = BellLog.changes.map { BellLog.attempts(appContext, phones, 0L) }
        val sent = combine(
            combine(phones.map(::messagesOf)) { it.toList() },
            combine(phones.map(::placesOf)) { it.toList() },
            combine(phones.map(::newAppsOf)) { it.toList() },
            noticesOf(phones),
        ) { messages, places, apps, notices -> Sent(messages, places, apps, notices) }
        return flow {
            val teller = Teller(family, phones, System.currentTimeMillis())
            emitAll(
                combine(asks, tried, sent, answers.held) { waiting, attempts, others, held ->
                    teller.news(waiting, attempts, others, held)
                },
            )
        }
    }

    /** Tells what is new in one collection of [news], which began at [sinceMillis]. */
    private class Teller(family: List<HistoryKid>, private val phones: List<String>, private val sinceMillis: Long) {
        private val watch = ArrivalWatch()
        private val returns = Returns()
        private val kidOf = family.flatMap { kid -> kid.phones.map { it to kid } }.toMap()

        fun news(
            waiting: List<Pair<String, List<TimeRequest>?>>,
            attempts: List<BellLog.Attempt>,
            sent: Sent,
            held: Set<String>,
        ): ArrivalNews {
            val sources = HashMap<String, List<String>>()
            waiting.forEach { (phone, list) -> if (list != null) sources[ASKS + phone] = list.map { it.id } }
            phones.forEach { phone -> sources[TRIED + phone] = attempts.filter { it.childId == phone }.map(::idOf) }
            sent.messages.forEach { (phone, list) -> if (list != null) sources[MESSAGES + phone] = list.map { it.id } }
            sent.places.forEach { (phone, list) -> if (list != null) sources[PLACES + phone] = list.map { it.id } }
            sent.apps.forEach { (phone, list) -> if (list != null) sources[NEW_APPS + phone] = list.map { it.id } }
            // A protection that is off again after it was fixed has a new id.
            val notices = sent.notices.tracked.mapValues { (phone, gaps) -> gaps.zip(returns.ids(NOTICES + phone, gaps)).toMap() }
            notices.forEach { (phone, ids) -> sources[NOTICES + phone] = ids.values.toList() }
            val fresh = watch.arrived(sources).toSet()
            val newAsks = waiting
                .flatMap { (phone, list) -> list.orEmpty().filter { (ASKS + phone to it.id) in fresh }.map { phone to it } }
                .sortedByDescending { it.second.createdAtMillis }
                .map { (phone, ask) -> arrivalOf(kidOf[phone], phone, ask) }
            val newTries = attempts
                .filter { (TRIED + it.childId to idOf(it)) in fresh }
                .sortedByDescending { it.atMillis }
                .map { arrivalOf(kidOf[it.childId], it) }
            val newMessages = sent.messages
                .flatMap { (phone, list) -> list.orEmpty().filter { (MESSAGES + phone to it.id) in fresh }.map { phone to it } }
                .filter { happenedLately(it.second.createdAtMillis, sinceMillis) }
                .sortedByDescending { it.second.createdAtMillis }
                .map { (phone, message) -> arrivalOf(kidOf[phone], phone, message) }
            val newPlaces = sent.places
                .flatMap { (phone, list) -> list.orEmpty().filter { (PLACES + phone to it.id) in fresh }.map { phone to it } }
                .filter { happenedLately(it.second.atMillis, sinceMillis) }
                .sortedByDescending { it.second.atMillis }
                .map { (phone, event) -> arrivalOf(kidOf[phone], phone, event) }
            val newNotices = sent.notices.real
                .filter { gap -> notices[gap.phoneId]?.get(gap.gap.name)?.let { (NOTICES + gap.phoneId to it) in fresh } == true }
                .map { gap -> arrivalOf(kidOf[gap.phoneId], gap, notices[gap.phoneId]?.get(gap.gap.name).orEmpty()) }
            // An ask answered a moment ago, with its Undo still up, is not waiting.
            val still = waiting.flatMap { it.second.orEmpty() }.map { it.id }.filter { it !in held }.toSet()
            val (help, said) = newMessages.partition { it.urgent }
            val others = said + newTries + newAppsIn(sent, fresh) + newPlaces + newNotices
            return ArrivalNews(help + newAsks.filter { it.requestId in still } + others, still)
        }

        /** The new apps among what is [fresh]. */
        private fun newAppsIn(sent: Sent, fresh: Set<Pair<String, String>>): List<Arrival> = sent.apps
            .flatMap { (phone, list) -> list.orEmpty().filter { (NEW_APPS + phone to it.id) in fresh }.map { phone to it } }
            .filter { happenedLately(it.second.app.installedAtMillis, sinceMillis) }
            .sortedByDescending { it.second.app.installedAtMillis }
            .map { (phone, new) -> arrivalOf(kidOf[phone], phone, new) }
    }

    private companion object {
        /** A device's asks, closed apps, messages home, places, new apps and protection notices, as [ArrivalWatch] sources. */
        const val ASKS = "asks:"
        const val TRIED = "tried:"
        const val MESSAGES = "messages:"
        const val PLACES = "places:"
        const val NEW_APPS = "newapps:"
        const val NOTICES = "notices:"

        /** How many of a device's latest place alerts are watched: as many as Home reads. */
        const val RECENT_PLACE_EVENTS = 8L

        fun idOf(attempt: BellLog.Attempt): String = attempt.appPackage + "@" + attempt.atMillis

        fun nameOf(kid: HistoryKid?): String = kid?.name?.ifBlank { null } ?: str(R.string.p_your_child)

        /** "Leo is asking", and the ask itself under it: "Asks for 15 more minutes on YouTube". */
        fun arrivalOf(kid: HistoryKid?, phone: String, ask: TimeRequest): Arrival {
            val name = nameOf(kid)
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
        fun arrivalOf(kid: HistoryKid?, attempt: BellLog.Attempt): Arrival {
            val name = nameOf(kid)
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

        /** "Leo sent a message" with the message under it, opening the Inbox; "Leo needs help", opening the Map. */
        fun arrivalOf(kid: HistoryKid?, phone: String, message: HomeMessage): Arrival {
            val name = nameOf(kid)
            val help = message.kind == HomeMessageKind.HELP
            return Arrival(
                id = MESSAGES + phone + "/" + message.id,
                childKey = kid?.key ?: phone,
                name = name,
                title = str(if (help) R.string.msg_needs_help else R.string.msg_sent_a_message, name),
                line = if (help) helpLine(phone, message.createdAtMillis) else homeMessageText(message.kind),
                phoneId = phone,
                requestId = null,
                opens = if (help) ArrivalOpens.MAP else ArrivalOpens.INBOX,
                urgent = help,
            )
        }

        /**
         * Under "Leo needs help": where they are ("At School", "Near Al Sadd St"), when Home has just
         * read it; else "Tap to see the map". Either way a tap opens the Map on them.
         */
        fun helpLine(phone: String, sentMillis: Long): String {
            val seen = LastPlaces.at(phone, sentMillis.takeIf { it > 0L } ?: System.currentTimeMillis())
            return when {
                seen == null -> str(R.string.qd_tap_to_see_the_map)
                seen.saved -> str(R.string.p_at_x, seen.name)
                else -> str(R.string.p_near_x, seen.name)
            }
        }

        /** "Leo installed Discord", and what it is until the parent decides under it, opening that app's own page. */
        fun arrivalOf(kid: HistoryKid?, phone: String, new: NewApp): Arrival {
            val name = nameOf(kid)
            val label = new.app.label.ifBlank { new.app.packageName }
            return Arrival(
                id = NEW_APPS + phone + "/" + new.id,
                childKey = kid?.key ?: phone,
                name = name,
                title = str(R.string.pu_x_installed_x, name, label),
                line = when (new.closed) {
                    true -> str(R.string.px_closed_until_you_decide)
                    false -> str(R.string.qm_screenshots_until_you_decide)
                    null -> str(R.string.p_tap_to_review_it)
                },
                phoneId = phone,
                requestId = null,
                opens = ArrivalOpens.APP,
                picture = ArrivalPicture.APP,
                app = ArrivedApp(new.app.packageName, label, new.icon),
            )
        }

        /** "Leo got home", "Leo arrived at School" or "Leo left School", with when under it, opening the Map. */
        fun arrivalOf(kid: HistoryKid?, phone: String, event: PlaceEvent): Arrival {
            val name = nameOf(kid)
            return Arrival(
                id = PLACES + phone + "/" + event.id,
                childKey = kid?.key ?: phone,
                name = name,
                title = arrivalLine(name, event.entered, event.place, "", event.home),
                line = timeLabel(event.atMillis),
                phoneId = phone,
                requestId = null,
                opens = ArrivalOpens.MAP,
            )
        }

        /** "USB debugging is on", and whose device under it, opening that device's page, where it is fixed. */
        fun arrivalOf(kid: HistoryKid?, gap: DeviceGap, id: String): Arrival = Arrival(
            id = NOTICES + gap.phoneId + "/" + id,
            childKey = kid?.key ?: gap.phoneId,
            name = nameOf(kid),
            title = gapTitle(gap.gap),
            line = gapWhose(gap),
            phoneId = gap.phoneId,
            requestId = null,
            opens = ArrivalOpens.CHILD,
            picture = ArrivalPicture.OKIDDO,
        )
    }
}
