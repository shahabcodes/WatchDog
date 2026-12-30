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
