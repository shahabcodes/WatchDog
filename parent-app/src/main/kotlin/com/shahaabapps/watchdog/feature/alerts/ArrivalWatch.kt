package com.shahaabapps.watchdog.feature.alerts

/**
 * Tells what is new since the app was opened, for the banner that shows an ask or an alert
 * as it arrives.
 *
 * What waits is read from several sources (each device's asks, each device's closed apps).
 * The first time a source is read, everything in it was there already: nothing of it is new.
 * After that, anything in it that was not seen before has just arrived, and is told once.
 */
class ArrivalWatch {
    /** The sources read at least once. */
    private val read = HashSet<String>()

    /** What was seen, by source. */
    private val seen = HashSet<Pair<String, String>>()

    /**
     * Takes what each source holds now ([waiting]: source to the ids in it; a source that has
     * not been read yet is left out) and returns what has just arrived, as source and id, in
     * the order given. An id that left and came back (an answer taken back) is not new.
     */
    fun arrived(waiting: Map<String, List<String>>): List<Pair<String, String>> {
        val fresh = ArrayList<Pair<String, String>>()
        waiting.forEach { (source, ids) ->
            val readBefore = !read.add(source)
            ids.forEach { id ->
                val item = source to id
                if (seen.add(item) && readBefore) fresh += item
            }
        }
        return fresh
    }
}

/**
 * Whether the banner for something that arrived may show over the page that is open: not on
 * the Inbox, where it is on the list already, and not for the ask ([askId]; null for an alert)
 * whose own page is open ([askOnScreen]).
 */
fun bannerShows(askId: String?, onInbox: Boolean, askOnScreen: String?): Boolean = when {
    onInbox -> false
    askId != null -> askId != askOnScreen
    else -> true
}

/** The page a tap on a banner opens. */
enum class ArrivalOpens {
    /** The ask's own page. */
    ASK,

    /** The Inbox, where a closed app that was tried and a message home are listed. */
    INBOX,

    /** The Map on the child: where they are now. */
    MAP,

    /** The page of the child's device, where a protection that is off is fixed. */
    CHILD,

    /** A new app's own page in the child's Apps, where the parent decides about it. */
    APP,
}

/** What a banner is drawn with. */
enum class ArrivalPicture {
    /** The child's face. */
    FACE,

    /** The new app's own picture. */
    APP,

    /** Okiddo's mark, for a protection of its own that went off. */
    OKIDDO,
}

/**
 * Whether the page a tap on a banner would open is the one already open: the Map on that device
 * ([mapOf]) for an arrival at a place, the device's own page ([childPage]) for a protection notice.
 * An ask and what the Inbox lists are told by [bannerShows].
 */
fun onItsPage(opens: ArrivalOpens, phoneId: String, childPage: String?, mapOf: String?): Boolean = when (opens) {
    ArrivalOpens.MAP -> phoneId == mapOf
    ArrivalOpens.CHILD -> phoneId == childPage
    ArrivalOpens.ASK, ArrivalOpens.INBOX, ArrivalOpens.APP -> false
}

/**
 * The same as [bannerShows] for every kind of arrival: nothing shows over the page it would open
 * ([itsPageOpen], see [onItsPage]), and a child asking for help ([urgent]) shows over any page.
 */
fun bannerShows(askId: String?, onInbox: Boolean, askOnScreen: String?, itsPageOpen: Boolean, urgent: Boolean): Boolean =
    urgent || (!itsPageOpen && bannerShows(askId, onInbox, askOnScreen))

/**
 * Whether something stamped [atMillis] happened about when the app came on screen ([sinceMillis])
 * or after it. A list that is read again after a failed read comes back whole: what is old in it
 * did not just arrive. The stamp is the child's clock, so a few minutes before still count.
 */
fun happenedLately(atMillis: Long, sinceMillis: Long, slackMs: Long = ARRIVAL_SLACK_MS): Boolean = atMillis >= sinceMillis - slackMs

/** How far a child's clock may be behind this phone's for what it sends to still count as just arrived. */
const val ARRIVAL_SLACK_MS = 10 * 60_000L

/**
 * Names each time something is there again after it was gone, for [ArrivalWatch], which tells a
 * thing once: a protection that is switched off, on, and off again is told again. The first
 * time it is "name#0", the next "name#1".
 */
class Returns {
    /** How often each thing has come back, by source and name. */
    private val times = HashMap<Pair<String, String>, Int>()

    /** What each source held when it was last read. */
    private val last = HashMap<String, Set<String>>()

    /** The ids of what [source] holds now ([present]), in the order given. */
    fun ids(source: String, present: List<String>): List<String> {
        val before = last[source].orEmpty()
        last[source] = present.toSet()
        return present.map { name ->
            val key = source to name
            val time = times[key]
            val now = if (name in before) time ?: 0 else (time ?: -1) + 1
            times[key] = now
            "$name#$now"
        }
    }
}
