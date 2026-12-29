package com.shahaabapps.watchdog.feature.guide

import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.tour.TourStep
import com.shahaabapps.watchdog.R
import org.json.JSONObject

/**
 * The guide and the tour in Arabic. Their text is written once, in English, in
 * the chapter files (where a test checks every quoted label against the app);
 * `res/raw/guide_ar.json` holds the Arabic for each English text. A text with
 * no Arabic yet shows in English rather than not at all.
 */
object GuideWords {
    private val arabic: Map<String, String> by lazy {
        if (AppText.locale().language != AppText.ARABIC) return@lazy emptyMap()
        runCatching {
            val json = JSONObject(AppText.rawText(R.raw.guide_ar).orEmpty())
            json.keys().asSequence().associateWith { json.getString(it) }
        }.getOrDefault(emptyMap())
    }

    /** [text] in the app's language. */
    fun of(text: String): String = arabic[text] ?: text

    /** [text] in the app's language, with `{1}`, `{2}` replaced by [args] in order. */
    fun fill(text: String, vararg args: Any): String =
        args.foldIndexed(of(text)) { i, out, arg -> out.replace("{${i + 1}}", arg.toString()) }

    fun of(step: GuideStep): GuideStep = GuideStep(of(step.title), of(step.body))

    fun of(chapter: GuideChapter): GuideChapter = chapter.copy(
        title = of(chapter.title),
        tagline = of(chapter.tagline),
        // A path of labels: each part on its own, so one label is translated once.
        whereToFind = chapter.whereToFind.split(PATH_ARROW).joinToString(PATH_ARROW) { of(it.trim()) },
        steps = chapter.steps.map(::of),
        tip = chapter.tip?.let(::of),
    )

    fun of(step: TourStep): TourStep = step.copy(title = of(step.title), text = of(step.text))

    /** The arrow between the parts of a "where to find it" path. */
    const val PATH_ARROW = " \u2192 "
}
