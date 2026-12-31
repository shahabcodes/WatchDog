package com.shahaabapps.watchdog.feature.guide

/**
 * Chapters whose text mentions every word of [query]. The subtitle is the first
 * matching step's title, or the tagline when the match is elsewhere.
 */
internal fun searchGuide(
    query: String,
    chapters: List<GuideChapter> = AppGuideContent.chapters,
): List<Pair<GuideChapter, String>> {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()
    return chapters.mapNotNull { ch ->
        val haystack = buildString {
            append(ch.title).append(' ').append(ch.tagline).append(' ').append(ch.whereToFind).append(' ')
            ch.steps.forEach { append(it.title).append(' ').append(it.body).append(' ') }
            append(ch.tip.orEmpty())
        }.lowercase()
        if (words.all { it in haystack }) {
            val step = ch.steps.firstOrNull { s -> words.any { it in s.title.lowercase() || it in s.body.lowercase() } }
            ch to (step?.let { GuideWords.fill("Step {1} · {2}", ch.steps.indexOf(it) + 1, it.title) } ?: ch.tagline)
        } else {
            null
        }
    }
}

/**
 * Splits [text] on its double quotes: the parts that were inside quotes (the
 * on-screen labels) come back flagged true, without the quote marks.
 */
internal fun quotedLabelParts(text: String): List<Pair<String, Boolean>> =
    text.split('"').mapIndexed { i, part -> part to (i % 2 == 1) }

/** The "→"-separated [path] of a chapter's "Where to find it", trimmed, without empty parts. */
internal fun whereToFindParts(path: String): List<String> =
    path.split("→").map { it.trim() }.filter { it.isNotEmpty() }

/** How many minutes [chapter] takes to read, at least one. */
internal fun readingMinutes(chapter: GuideChapter): Int {
    val words = (chapter.steps.flatMap { listOf(it.title, it.body) } + listOfNotNull(chapter.tip))
        .sumOf { text -> text.split(' ').count { it.isNotBlank() } }
    return ((words + WORDS_A_MINUTE - 1) / WORDS_A_MINUTE).coerceAtLeast(1)
}

/** An easy reading pace. */
private const val WORDS_A_MINUTE = 200
